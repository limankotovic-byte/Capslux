package dev.kapsula.island.service.accessibility

import android.os.SystemClock
import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.common.event.SymphonyNoticeStore
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloOwnerPriority
import dev.kapsula.island.core.model.HaloTask
import dev.kapsula.island.core.model.HaloUnknownProgress
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.IslandState
import dev.kapsula.island.core.model.TransferDirection
import dev.kapsula.island.core.render.IslandContent
import dev.kapsula.island.core.render.IslandGlyph
import dev.kapsula.island.service.media.MediaArtwork
import dev.kapsula.island.service.media.NotificationArtwork
import dev.kapsula.island.service.overlay.OverlayEngine
import dev.kapsula.island.service.sources.ScreenshotArtwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Связка «событие → остров» (04 §4.4): показывает капсулу с содержимым алерта,
 * скрывает её по истечении длительности показа и не мешает раскрытой карточке.
 * После сворачивания остров остаётся видимым ещё [LINGER_AFTER_COLLAPSE_MS].
 */
@Suppress("TooManyFunctions") // Координирует общий таймер и жизненный цикл двух капсул.
class IslandEventController(
    private val engine: OverlayEngine,
    private val scope: CoroutineScope,
    private val cardController: IslandCardController? = null,
    private val isEnabled: () -> Boolean,
    private val haloConfig: () -> HaloConfig = { HaloConfig() },
    private val haloTransfer: (HaloTask) -> IslandEvent,
    private val noticeContent: (Boolean) -> IslandContent? = { null },
) {
    private var hideJob: Job? = null
    private var groupJob: Job? = null
    private var firstPeekAt = 0L
    private var currentKind: IslandKind? = null
    private var companionKind: IslandKind? = null
    private var currentTransfer: IslandEvent? = null
    private var currentOngoing: IslandEvent? = null
    private var openedHaloId: String? = null
    private var displayedDownload: IslandEvent? = null
    private var lastRecordingAlertAt: Long? = null

    fun bind() {
        engine.onSettled = { state -> onSettled(state) }
        engine.onCompanionPromoted = ::promoteCompanion
        scope.launch {
            IslandEventBus.events.collect(::onEvent)
        }
        scope.launch {
            SymphonyNoticeStore.state.collect {
                if (!isEnabled()) return@collect
                if (currentKind == SymphonyNoticeStore.GROUP_KIND || currentKind == SymphonyNoticeStore.HISTORY_KIND) {
                    noticeContent(currentKind == SymphonyNoticeStore.HISTORY_KIND)?.let { content ->
                        engine.refreshContent(decorate(content))
                    }
                }
                if (companionKind == SymphonyNoticeStore.GROUP_KIND) {
                    noticeContent(false)?.let(engine::refreshCompanion)
                }
            }
        }
        scope.launch {
            IslandEventBus.ongoing.collect(::onOngoing)
        }
        scope.launch {
            IslandEventBus.transfer.combine(HaloEventStore.snapshot) { _, _ -> Unit }.collect { refreshTransfers() }
        }
        scope.launch {
            IslandEventBus.clears.collect { kind ->
                when (kind) {
                    currentKind -> hideNow()
                    companionKind -> {
                        engine.clearCompanion()
                        companionKind = null
                    }
                }
            }
        }
    }

    fun refreshTransfers() {
        val event = resolveTransfer()
        if (currentTransfer == event) return
        currentTransfer = event
        if (event == null) {
            if (currentKind == FileTransfer.KIND || companionKind == FileTransfer.KIND) finishTransfer()
        } else if (isEnabled()) {
            val content = event.toContent()
            when {
                engine.state == IslandState.HIDDEN -> restoreTransfer()
                currentKind == event.kind -> engine.refreshContent(decorate(content))
                companionKind == event.kind -> engine.refreshCompanion(content)
                engine.state == IslandState.EXPANDED || currentKind != null -> {
                    if (engine.showCompanion(content)) companionKind = event.kind
                }
                else -> showTransfer(content)
            }
        }
    }

    private fun finishTransfer() {
        if (companionKind == FileTransfer.KIND) {
            engine.clearCompanion()
            companionKind = null
        }
        if (currentKind == FileTransfer.KIND) {
            currentKind = null
            if (engine.state == IslandState.EXPANDED) engine.collapse()
            scheduleHide(TRANSFER_END_LINGER_MS)
        }
    }

    /** Music stays compact without Halo, but yields to higher-priority live events. */
    fun restoreMusic() {
        if (haloConfig().enabled) {
            val collapsedMedia = currentKind == AlertCatalog.MEDIA.kind && engine.state == IslandState.COLLAPSED
            if (collapsedMedia && hideJob?.isActive != true) scheduleHide(STICKY_DISPLAY_MS)
        } else if (isEnabled() && currentKind == null && engine.state == IslandState.HIDDEN) {
            val event = HaloEventStore.flow.value.music?.islandEvent?.takeIf { it.playing } ?: return
            currentKind = event.kind
            hideJob?.cancel()
            engine.show(decorate(event.toContent(), fresh = true))
        }
    }

    private fun pinnedMusic(): Boolean =
        !haloConfig().enabled && currentKind == AlertCatalog.MEDIA.kind &&
            HaloEventStore.flow.value.music?.islandEvent?.playing == true

    fun restoreTransfer() {
        if (engine.state == IslandState.HIDDEN && isEnabled()) {
            if (currentKind == FileTransfer.KIND) currentKind = null
            if (currentKind != null) return
            val event = resolveTransfer() ?: return
            if (!engine.haloOwnsTransfer(event.transfer?.notificationKey)) showTransfer(event.toContent())
        }
    }

    /**
     * Тап по кольцу Halo: показываем карточку передачи заново и раскрываем её. Работает,
     * когда остров уже свернулся и пилюлю заменило кольцо (ТЗ §2.1.4).
     */
    fun openHaloTransfer(task: HaloTask) {
        if (!isEnabled()) return
        val latest = HaloEventStore.snapshot.value.byId(task.id) ?: return
        openedHaloId = latest.id
        HaloEventStore.select(latest.id)
        val event = eventFor(latest)
        currentTransfer = event
        showTransfer(event.toContent())
        engine.expand()
    }

    fun openHaloEvent(event: IslandEvent) {
        if (!isEnabled() || engine.state != IslandState.HIDDEN) return
        presentEvent(event, event.toContent())
        engine.expand()
    }

    private fun resolveTransfer(): IslandEvent? {
        val config = haloConfig()
        val legacy = IslandEventBus.transfer.value
        return if (config.enabled) {
            openedTransfer(config) ?: usualTransfer(config, legacy)
        } else {
            openedHaloId = null
            legacy
        }
    }

    private fun openedTransfer(config: HaloConfig): IslandEvent? {
        val task = HaloEventStore.snapshot.value.byId(openedHaloId)?.takeIf(config::showsRingFor)
        if (task == null) openedHaloId = null
        return task?.let(::eventFor)
    }

    private fun usualTransfer(config: HaloConfig, legacy: IslandEvent?): IslandEvent? {
        val legacyTask = HaloEventStore.snapshot.value.byId(legacy?.transfer?.notificationKey)
        if (legacy != null && !(legacyTask != null && hidesUnknown(config, legacyTask))) {
            return if (legacyTask == null) legacy else eventFor(legacyTask)
        }
        return HaloEventStore.focused(
            policy = config.focusPolicy,
            allows = { config.allows(it.sourcePackage, it.kind) && !hidesUnknown(config, it) },
            priorityOf = { config.priorityOf(it.sourcePackage) },
        )?.let(::eventFor)
    }

    private fun hidesUnknown(config: HaloConfig, task: HaloTask): Boolean =
        config.unknownProgress == HaloUnknownProgress.HIDDEN && task.progress == null &&
            config.allows(task.sourcePackage, task.kind)

    private fun eventFor(task: HaloTask): IslandEvent {
        val fallback = haloTransfer(task)
        val legacy = IslandEventBus.transfer.value?.takeIf { it.transfer?.notificationKey == task.id }
        return legacy?.copy(progress = task.progress, value = fallback.value) ?: fallback
    }

    private fun showTransfer(content: IslandContent) {
        hideJob?.cancel()
        currentKind = FileTransfer.KIND
        engine.clearCompanion()
        companionKind = null
        engine.show(decorate(content, fresh = true))
    }

    /** The listener owns a live event until its real notification disappears. */
    private fun onOngoing(event: IslandEvent?) {
        currentOngoing = event
        if (!isEnabled()) return
        if (event == null) {
            clearOngoing()
        } else {
            val content = event.toContent()
            if (isIncomingCall(event)) {
                showIncomingCall(event, content)
            } else {
                updateOngoingCard(event, content)
            }
        }
    }

    private fun clearOngoing() {
        if (isOngoingKind(companionKind)) {
            engine.clearCompanion()
            companionKind = null
        }
        if (isOngoingKind(currentKind)) {
            currentKind = null
            hideJob?.cancel()
            if (engine.state == IslandState.EXPANDED) {
                engine.collapse()
            } else {
                engine.dismiss()
            }
            restoreTransfer()
        }
    }

    private fun isIncomingCall(event: IslandEvent): Boolean =
        event.kind == IslandKind("ongoing_call") &&
            engine.state != IslandState.EXPANDED

    private fun showIncomingCall(event: IslandEvent, content: IslandContent) {
        hideJob?.cancel()
        engine.clearCompanion()
        companionKind = null
        currentKind = event.kind
        engine.show(decorate(content, fresh = true))
    }

    private fun updateOngoingCard(event: IslandEvent, content: IslandContent) {
        when {
            isOngoingKind(currentKind) -> {
                hideJob?.cancel()
                val changedKind = currentKind != event.kind
                currentKind = event.kind
                val decorated = decorate(content, fresh = changedKind)
                if (changedKind || engine.state == IslandState.HIDDEN) engine.show(decorated)
                else engine.refreshContent(decorated)
            }
            isOngoingKind(companionKind) -> {
                companionKind = event.kind
                engine.refreshCompanion(content)
            }
            currentKind == null && engine.state == IslandState.HIDDEN -> restoreOngoing()
            else -> {
                if (engine.showCompanion(content)) companionKind = event.kind
            }
        }
    }

    private fun restoreOngoing() {
        val event = currentOngoing ?: return
        if (!isEnabled() || currentKind != null || engine.state != IslandState.HIDDEN) return
        currentKind = event.kind
        hideJob?.cancel()
        engine.show(decorate(event.toContent(), fresh = true))
    }

    private fun onEvent(event: IslandEvent) {
        if (!isEnabled()) return
        when (event.kind) {
            AlertCatalog.SCREEN_RECORDING.kind -> presentRecordingAlert(event)
            FileTransfer.STORE_INSTALLED_KIND, FileTransfer.DOWNLOADED_KIND ->
                if (!criticalActive()) presentStoreCompletion(event)
            SymphonyNoticeStore.GROUP_KIND -> presentGroupEvent(event)
            else -> updateEventCard(event)
        }
    }

    private fun presentRecordingAlert(event: IslandEvent) {
        val now = SystemClock.elapsedRealtime()
        if (lastRecordingAlertAt?.let { now - it < RECORDING_ALERT_MS } == true) return
        lastRecordingAlertAt = now
        val compact = event.copy(value = "", subtitle = "", durationMs = RECORDING_ALERT_MS, sticky = false)
        presentEvent(compact, compact.toContent())
    }

    private fun presentGroupEvent(event: IslandEvent) {
        val wait = (firstPeekAt + GROUP_PEEK_DELAY_MS - SystemClock.uptimeMillis()).coerceAtLeast(0L)
        if (wait <= 0L) {
            presentNoticeGroup(event)
        } else if (groupJob?.isActive != true) {
            groupJob = scope.launch {
                delay(wait)
                if (isEnabled()) presentNoticeGroup(event)
            }
        }
    }

    private fun updateEventCard(event: IslandEvent) {
        val sameCard = currentKind == event.kind
        val startingMusic = event.kind == AlertCatalog.MEDIA.kind && event.playing && !haloConfig().enabled
        if (startingMusic && engine.state == IslandState.HIDDEN) {
            restoreMusic()
            return
        }
        if (sameCard && event.kind == AlertCatalog.MEDIA.kind && !event.playing) {
            scheduleHide(displayDurationMs(event.sticky, event.durationMs))
        }
        when {
            sameCard && (event.updateOnly || engine.state == IslandState.EXPANDED) ->
                engine.refreshContent(decorate(event.toContent()))
            event.updateOnly -> if (companionKind == event.kind) engine.refreshCompanion(event.toContent())
            else -> presentEvent(event, event.toContent())
        }
    }

    /** One updating capsule for a burst, not one animation per notification. */
    private fun presentNoticeGroup(event: IslandEvent) {
        val content = if (criticalActive()) null else noticeContent(false)
        if (content != null && !refreshNoticeGroup(content, event)) showNoticeGroup(event, content)
    }

    /** Updates an existing group/companion card in place; true when the event was consumed. */
    private fun refreshNoticeGroup(content: IslandContent, event: IslandEvent): Boolean = when {
        currentKind == SymphonyNoticeStore.GROUP_KIND -> {
            engine.refreshContent(decorate(content))
            true
        }
        currentKind == SymphonyNoticeStore.HISTORY_KIND -> true
        companionKind == SymphonyNoticeStore.GROUP_KIND -> {
            engine.refreshCompanion(content)
            true
        }
        engine.state == IslandState.EXPANDED -> {
            if (engine.showCompanion(content)) companionKind = event.kind
            true
        }
        else -> false
    }

    private fun showNoticeGroup(event: IslandEvent, content: IslandContent) {
        val previous = currentKind
        hideJob?.cancel()
        engine.clearCompanion()
        companionKind = null
        currentKind = event.kind
        engine.show(decorate(content, fresh = true))
        val live = when {
            previous == FileTransfer.KIND ->
                currentTransfer?.takeUnless { engine.haloOwnsTransfer(it.transfer?.notificationKey) }
            isOngoingKind(previous) -> currentOngoing
            else -> null
        }
        live?.let { if (engine.showCompanion(it.toContent())) companionKind = it.kind }
        scheduleHide(displayDurationMs(false, event.durationMs))
    }

    /** Remove any potentially private overlay immediately when the device locks. */
    fun hidePrivateNotices() {
        groupJob?.cancel()
        val privateKinds = setOf(SymphonyNoticeStore.GROUP_KIND, SymphonyNoticeStore.HISTORY_KIND,
            IslandKind("message_telegram"), IslandKind("notification"),
            FileTransfer.STORE_INSTALLED_KIND, FileTransfer.DOWNLOADED_KIND)
        if (currentKind in privateKinds || companionKind in privateKinds) reset()
    }

    fun openNoticeHistory(history: Boolean = true) {
        val busy = !isEnabled() || criticalActive()
        if (busy || engine.state == IslandState.EXPANDED) return
        val content = noticeContent(history) ?: return
        hideJob?.cancel()
        engine.clearCompanion()
        companionKind = null
        currentKind = content.kind
        engine.show(decorate(content, fresh = true))
        engine.expand()
    }

    private fun criticalActive(): Boolean =
        HaloEventStore.flow.value.activeCalls.isNotEmpty() ||
            currentKind == AlertCatalog.ALARM_RINGING.kind ||
            currentKind == IslandKind("ongoing_call")

    private fun presentStoreCompletion(event: IslandEvent) {
        val matching = matchingTransferCard(event)
        val replaces = replacesDisplayedDownload(event)
        val unrelated = !matching && !replaces
        val expandedUnrelated = engine.state == IslandState.EXPANDED && unrelated
        val busyWithOtherCard = currentKind != null && currentKind != event.kind && unrelated
        if (expandedUnrelated) {
            if (engine.showCompanion(event.toContent())) companionKind = event.kind
        } else if (busyWithOtherCard) {
            presentEvent(event, event.toContent())
        } else {
            showStoreCompletionCard(event)
        }
    }

    /** Карточка завершения относится к показанному переносу: тот же ключ или та же задача магазина. */
    private fun matchingTransferCard(event: IslandEvent): Boolean {
        if (currentKind != FileTransfer.KIND) return false
        val current = currentTransfer?.transfer
        val incoming = event.transfer
        val sameNotification = incoming?.notificationKey != null &&
            current?.notificationKey == incoming.notificationKey
        val sameStoreCard = current?.storeName == incoming?.storeName &&
            currentTransfer?.title?.equals(event.title, ignoreCase = true) == true
        return sameNotification || sameStoreCard
    }

    private fun replacesDisplayedDownload(event: IslandEvent): Boolean =
        currentKind == FileTransfer.DOWNLOADED_KIND && event.kind == FileTransfer.STORE_INSTALLED_KIND &&
            displayedDownload?.transfer?.storeName == event.transfer?.storeName &&
            displayedDownload?.title?.equals(event.title, ignoreCase = true) == true

    private fun showStoreCompletionCard(event: IslandEvent) {
        hideJob?.cancel()
        currentKind = event.kind
        displayedDownload = event.takeIf { it.kind == FileTransfer.DOWNLOADED_KIND }
        if (engine.state == IslandState.EXPANDED) {
            engine.refreshContent(decorate(event.toContent(), fresh = true))
        } else {
            engine.show(decorate(event.toContent(), fresh = true))
            if (engine.state == IslandState.COLLAPSED) engine.expand()
        }
        if (engine.state != IslandState.EXPANDED) scheduleHide(displayDurationMs(false, event.durationMs))
    }

    private fun presentEvent(event: IslandEvent, base: IslandContent) {
        val critical = event.kind == AlertCatalog.ALARM_RINGING.kind || event.kind == IslandKind("ongoing_call")
        if (!critical && criticalActive()) return
        if (!presentPrimaryEvent(event, base, critical)) presentCompanionOrNew(event, base)
    }

    /**
     * Первичные ветки показа сохраняют строгий порядок побочных эффектов визуального
     * диспетчера; поэтому здесь оставлены последовательные guard-выходы, а тело
     * разнесено по небольшим функциям.
     */
    @Suppress("ReturnCount")
    private fun presentPrimaryEvent(event: IslandEvent, base: IslandContent, critical: Boolean): Boolean {
        if (critical && showCriticalPrimary(event, base)) return true
        // A live task must not permanently block transient notifications.
        // Show the new event as primary, moving the live one to the second
        // capsule when available; restore it when the transient ends.
        val hasLivePrimary = isOngoingKind(currentKind) || (pinnedMusic() && event.kind != AlertCatalog.MEDIA.kind)
        if (hasLivePrimary && engine.state == IslandState.COLLAPSED) {
            showTransientOverLive(event, base)
            return true
        }
        // Раскрытую карточку новые события не подменяют (04 §4.4): пользователь
        // в ней работает, а смена содержимого сбивает настройку. Например,
        // «Без звука» поднимает режим «Не беспокоить», и его карточка выбивала
        // ползунки из-под пальца. Такое событие уходит во вторую капсулу.
        if (isSurfaceBusy()) return presentAsCompanion(event, base)
        val primary = currentKind
        val halo = haloConfig()
        if (isHaloMinimalBusy(halo, primary, event.kind)) return true
        if (isHaloPeek(halo, event.kind)) {
            showHaloPeek(event, base, primary)
            return true
        }
        return false
    }

    private fun showCriticalPrimary(event: IslandEvent, base: IslandContent): Boolean {
        if (engine.state == IslandState.EXPANDED) return false
        hideJob?.cancel()
        engine.clearCompanion()
        companionKind = null
        currentKind = event.kind
        engine.show(decorate(base, fresh = true))
        scheduleHide(displayDurationMs(event.sticky, event.durationMs))
        return true
    }

    private fun showTransientOverLive(event: IslandEvent, base: IslandContent) {
        val previousLive = if (pinnedMusic()) HaloEventStore.flow.value.music?.islandEvent else currentOngoing
        currentKind = event.kind
        companionKind = null
        engine.show(decorate(base, fresh = true))
        previousLive?.let { live ->
            if (engine.showCompanion(live.toContent())) companionKind = live.kind
        }
        scheduleHide(displayDurationMs(event.sticky, event.durationMs))
    }

    private fun isSurfaceBusy(): Boolean =
        engine.state == IslandState.EXPANDED

    private fun presentAsCompanion(event: IslandEvent, base: IslandContent): Boolean {
        if (engine.showCompanion(base)) companionKind = event.kind
        return true
    }

    private fun isHaloMinimalBusy(halo: HaloConfig, primary: IslandKind?, kind: IslandKind): Boolean =
        halo.enabled && halo.ownerPriority == HaloOwnerPriority.MINIMAL && primary != null && primary != kind

    private fun isHaloPeek(halo: HaloConfig, kind: IslandKind): Boolean =
        halo.enabled && (kind.id == "message_telegram" || kind.id == "notification")

    private fun showHaloPeek(event: IslandEvent, base: IslandContent, primary: IslandKind?) {
        firstPeekAt = SystemClock.uptimeMillis()
        currentKind = event.kind
        engine.clearCompanion()
        companionKind = null
        engine.show(decorate(base, fresh = true))
        val live = if (primary == FileTransfer.KIND) currentTransfer?.takeUnless {
            engine.haloOwnsTransfer(it.transfer?.notificationKey)
        } else null
        live?.let { if (engine.showCompanion(it.toContent())) companionKind = it.kind }
        scheduleHide(displayDurationMs(false, event.durationMs))
    }

    private fun presentCompanionOrNew(event: IslandEvent, base: IslandContent) {
        val primary = currentKind
        if (primary != null && primary != event.kind && engine.showCompanion(base)) {
            companionKind = event.kind
        } else {
            val content = decorate(base, fresh = primary != event.kind)
            currentKind = event.kind
            engine.show(content)
            hideJob?.cancel()
            // Долгие события (музыка) тоже уходят сами: остров не должен висеть вечно.
            scheduleHide(displayDurationMs(event.sticky, event.durationMs))
        }
    }

    private fun decorate(content: IslandContent, fresh: Boolean = false): IslandContent {
        val kind = content.kind ?: return content
        return cardController?.decorate(kind, content, fresh) ?: content
    }

    private fun promoteCompanion(content: IslandContent): IslandContent {
        companionKind = currentKind
        currentKind = content.kind
        if (isOngoingKind(currentKind)) hideJob?.cancel()
        else if (engine.state == IslandState.COLLAPSED && currentKind != FileTransfer.KIND) {
            scheduleHide(LINGER_AFTER_COLLAPSE_MS)
        }
        return decorate(content, fresh = true)
    }

    private fun onSettled(state: IslandState) {
        if (state == IslandState.EXPANDED && currentKind == FileTransfer.KIND) {
            currentTransfer?.transfer?.notificationKey?.let(HaloEventStore::select)
        }
        if (state != IslandState.COLLAPSED) {
            // В раскрытой карточке таймер не тикает: остров ждёт действия пользователя.
            hideJob?.cancel()
            if (state == IslandState.HIDDEN) {
                restoreTransfer()
                restoreOngoing()
                restoreMusic()
            }
        } else {
            val pinnedTransfer = currentKind == FileTransfer.KIND && currentTransfer != null
            val pinnedOngoing = isOngoingKind(currentKind) && currentOngoing != null
            val pinned = pinnedTransfer || pinnedOngoing || pinnedMusic()
            if (!pinned && hideJob?.isActive != true) {
                scheduleHide(LINGER_AFTER_COLLAPSE_MS)
            }
        }
    }

    private fun scheduleHide(delayMs: Long) {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(delayMs)
            val pinnedOngoing = isOngoingKind(currentKind) && currentOngoing != null
            if (engine.state != IslandState.EXPANDED && !pinnedOngoing && !pinnedMusic()) {
                currentKind = null
                companionKind = null
                engine.dismiss()
                restoreTransfer()
                restoreOngoing()
                restoreMusic()
            }
        }
    }

    private fun hideNow() {
        hideJob?.cancel()
        currentKind = null
        companionKind = null
        openedHaloId = null
        engine.clearCompanion()
        // Раскрытую карточку не выдёргиваем: остров уйдёт после сворачивания (04 §4.4).
        if (engine.state == IslandState.EXPANDED) return
        engine.dismiss()
        restoreTransfer()
    }

    fun reset() {
        groupJob?.cancel()
        firstPeekAt = 0L
        hideJob?.cancel()
        currentKind = null
        companionKind = null
        displayedDownload = null
        engine.clearCompanion()
        engine.hide()
    }

    private companion object {
        fun isOngoingKind(kind: IslandKind?): Boolean = kind?.id?.startsWith("ongoing_") == true
        const val LINGER_AFTER_COLLAPSE_MS = 4_000L
        /** Хватает на импульс завершения и уход кольца (ТЗ §2.1.7). */
        const val TRANSFER_END_LINGER_MS = 1_600L
        const val RECORDING_ALERT_MS = 3_000L
        /** Пауза между одиночными превью и сводной капсулой серии уведомлений. */
        const val GROUP_PEEK_DELAY_MS = 1_400L
    }
}

private fun IslandEvent.toContent(): IslandContent =
    IslandContent(
        title = title,
        subtitle = subtitle,
        value = value,
        accentColorArgb = accentColorArgb,
        artwork = artworkUri?.let {
            MediaArtwork.bitmapFor(it) ?: ScreenshotArtwork.bitmapFor(it) ?: NotificationArtwork.bitmapFor(it)
        },
        progress = progress,
        mediaSeekable = mediaSeekable,
        mediaPositionMs = mediaPositionMs,
        mediaDurationMs = mediaDurationMs,
        mediaPlaybackSpeed = mediaPlaybackSpeed,
        mediaSnapshotUptimeMs = mediaSnapshotUptimeMs,
        lyricsLines = lyrics,
        lyricsIndex = lyricsIndex,
        glyph = when {
            kind == FileTransfer.STORE_INSTALLED_KIND || kind == FileTransfer.DOWNLOADED_KIND -> IslandGlyph.CHECK
            transfer?.direction == TransferDirection.UP -> IslandGlyph.UPLOAD
            transfer?.direction == TransferDirection.DOWN || transfer?.direction == TransferDirection.BLUETOOTH ->
                IslandGlyph.DOWNLOAD
            else -> kind.glyph()
        },
        playing = playing,
        kind = kind,
        active = active,
        transfer = transfer,
        notificationCard = notificationCard,
        clock = clock,
    )

/** Resolve a glyph in two small category-specific maps to keep mappings auditable. */
private fun IslandKind.glyph(): IslandGlyph = systemEventGlyph() ?: activeEventGlyph()

private fun IslandKind.systemEventGlyph(): IslandGlyph? = SYSTEM_EVENT_GLYPHS[this]

private val SYSTEM_EVENT_GLYPHS: Map<IslandKind, IslandGlyph> =
    mapOf(
        AlertCatalog.WIFI_CONNECTED.kind to IslandGlyph.WIFI,
        AlertCatalog.WIFI_DISCONNECTED.kind to IslandGlyph.WIFI,
        AlertCatalog.CAMERA_ACTIVE.kind to IslandGlyph.CAMERA,
        AlertCatalog.CAMERA_INACTIVE.kind to IslandGlyph.CAMERA,
        AlertCatalog.NFC_ENABLED.kind to IslandGlyph.NFC,
        AlertCatalog.NFC_DISABLED.kind to IslandGlyph.NFC_OFF,
        AlertCatalog.LOCATION_ENABLED.kind to IslandGlyph.LOCATION,
        AlertCatalog.LOCATION_DISABLED.kind to IslandGlyph.LOCATION_OFF,
        AlertCatalog.MOBILE_DATA_ENABLED.kind to IslandGlyph.MOBILE_DATA,
        AlertCatalog.MOBILE_DATA_DISABLED.kind to IslandGlyph.MOBILE_DATA_OFF,
        AlertCatalog.CHARGING_STARTED.kind to IslandGlyph.BOLT,
        AlertCatalog.CHARGING_STOPPED.kind to IslandGlyph.BOLT,
        AlertCatalog.BATTERY_FULL.kind to IslandGlyph.BOLT,
        AlertCatalog.BATTERY_LOW.kind to IslandGlyph.BOLT,
        AlertCatalog.POWER_SAVE_CHANGED.kind to IslandGlyph.BOLT,
        AlertCatalog.AIRPLANE_ENABLED.kind to IslandGlyph.PLANE,
        AlertCatalog.AIRPLANE_DISABLED.kind to IslandGlyph.PLANE,
        AlertCatalog.BLUETOOTH_CONNECTED.kind to IslandGlyph.BLUETOOTH,
        AlertCatalog.BLUETOOTH_DISCONNECTED.kind to IslandGlyph.BLUETOOTH,
        AlertCatalog.DND_CHANGED.kind to IslandGlyph.MOON,
        AlertCatalog.SCREENSHOT_TAKEN.kind to IslandGlyph.CAMERA,
        AlertCatalog.SCREEN_RECORDING.kind to IslandGlyph.CAMERA,
    )

private fun IslandKind.activeEventGlyph(): IslandGlyph =
    when (this) {
        AlertCatalog.VOLUME_CHANGED.kind, AlertCatalog.RINGER_CHANGED.kind -> IslandGlyph.VOLUME
        IslandKind("message_telegram"), IslandKind("notification") -> IslandGlyph.MESSAGE
        IslandKind("ongoing_navigation") -> IslandGlyph.LOCATION
        IslandKind("ongoing_call") -> IslandGlyph.BELL
        IslandKind("ongoing_timer"), AlertCatalog.ALARM_RINGING.kind -> IslandGlyph.ALARM
        IslandKind("ongoing_other") -> IslandGlyph.DOT
        AlertCatalog.MEDIA.kind -> IslandGlyph.MUSIC
        else -> IslandGlyph.DOT
    }

/**
 * Сколько событие держится на экране: своя длительность, иначе 3 с, а долгое
 * (музыка, таймер) — не дольше 4 с. Так остров не висит вечно.
 */
internal fun displayDurationMs(
    sticky: Boolean,
    requestedMs: Long?,
): Long {
    if (sticky) return STICKY_DISPLAY_MS
    return requestedMs ?: DEFAULT_DISPLAY_MS
}

internal const val STICKY_DISPLAY_MS = 4_000L
internal const val DEFAULT_DISPLAY_MS = 3_000L
