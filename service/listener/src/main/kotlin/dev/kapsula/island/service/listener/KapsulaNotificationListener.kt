package dev.kapsula.island.service.listener

import android.app.KeyguardManager
import android.app.Notification
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.common.event.SymphonyNoticeStore
import dev.kapsula.island.core.common.event.VpnCardStore
import dev.kapsula.island.core.data.SettingsRepository
import dev.kapsula.island.core.data.di.kapsulaDataStore
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.HaloNoticeKind
import dev.kapsula.island.core.model.HaloEventKind
import dev.kapsula.island.core.model.HaloOwnerPriority
import dev.kapsula.island.core.model.NotificationCard
import dev.kapsula.island.core.model.NotificationCommand
import dev.kapsula.island.core.model.OngoingClassifier
import dev.kapsula.island.core.model.OngoingClock
import dev.kapsula.island.core.model.OngoingClockMode
import dev.kapsula.island.core.model.OngoingClockText
import dev.kapsula.island.core.model.OngoingEventsConfig
import dev.kapsula.island.core.model.OngoingKind
import dev.kapsula.island.core.platform.AlertTitles
import dev.kapsula.island.service.media.MediaSource
import dev.kapsula.island.service.media.NotificationArtwork
import dev.kapsula.island.service.sources.AlertPublisher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Прослушиватель уведомлений (06 §3.3): даёт доступ к медиа-сессиям, ловит будильник
 * (категория ALARM) и показывает превью новых уведомлений на острове.
 *
 * Содержимое уведомлений нигде не сохраняется и никуда не отправляется (06 §3.3).
 */
@Suppress("TooManyFunctions") // Android service callbacks and notification-source orchestration live together.
class KapsulaNotificationListener : NotificationListenerService() {

    private var scope: CoroutineScope? = null

    private var settings: KapsulaSettings = KapsulaSettings()
    private var publisher: AlertPublisher? = null
    private var mediaSource: MediaSource? = null
    private var lastPeekMs = 0L
    private val ongoingNotifications = LinkedHashMap<String, StatusBarNotification>()
    private val lastClockByKey = LinkedHashMap<String, OngoingClock>()
    private val clockRemovalJobs = mutableMapOf<String, Job>()
    private val clockRefreshJobs = mutableMapOf<String, Job>()
    private val transfers by lazy { TransferNotifications(this) }
    private val halo = HaloNotifications()
    private val storeInstalls by lazy { StoreInstallObserver(this) }
    private val recordingKeys = linkedSetOf<String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        storeInstalls.start()
        publisher = AlertPublisher({ settings }) { kind -> AlertTitles.title(this, kind) }
        scope?.cancel()
        val listenerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        listenerScope.launch {
            SettingsRepository(applicationContext.kapsulaDataStore).settings.collect { value ->
                settings = value
                refreshOngoing()
            }
        }
        listenerScope.launch {
            observeActionRequests(listenerScope)
        }
        val component = ComponentName(this, KapsulaNotificationListener::class.java)
        mediaSource = MediaSource(this, component).also { it.start() }
        runCatching {
            activeNotifications.orEmpty().filter { it.packageName != packageName }.forEach {
                if (handleRecording(it, initial = true)) return@forEach
                trackVpnNotification(it)
                storeInstalls.observe(it, storeChannelName(it))
                transfers.posted(it, storeChannelName(it), initial = true)
                trackHalo(it)
                updateOngoing(it)
            }
        }
    }

    /** Execute a provider action request from the island UI and refresh its clock state. */
    private suspend fun observeActionRequests(listenerScope: CoroutineScope) {
        IslandEventBus.notificationCommands.collect { request ->
            val snapshot = runCatching { activeNotifications.orEmpty() }.getOrNull() ?: return@collect
            val active = snapshot.firstOrNull { it.key == request.key }
            if (active != null) {
                val mode = clockModeFor(active)
                val available = NotificationActionExecutor.available(
                    active.notification, mode, this@KapsulaNotificationListener,
                )
                if (request.command in available) {
                    val sent = NotificationActionExecutor.execute(
                        this@KapsulaNotificationListener, active, request.command, mode,
                    )
                    if (!sent) {
                        Log.w(
                            "KapsulaListener",
                            "Provider action not sent: ${request.command} (${active.packageName})",
                        )
                    }
                } else {
                    Log.d("KapsulaListener", "Provider action changed: ${request.command} (${active.packageName})")
                }
                if (mode != null) {
                    clockRefreshJobs.remove(active.key)?.cancel()
                    clockRefreshJobs[active.key] = listenerScope.launch {
                        refreshClockAfterAction(active.key)
                        clockRefreshJobs.remove(active.key)
                    }
                }
            } else if (ongoingNotifications.containsKey(request.key)) {
                // Do not execute a stale key against a different timer.
                if (lastClockByKey.containsKey(request.key)) deferClockRemoval(request.key)
                else removeOngoingClock(request.key)
            }
        }
    }

    /** Clock providers can publish the changed state after the action returns. */
    private suspend fun refreshClockAfterAction(key: String) {
        for (wait in CLOCK_ACTION_REFRESH_DELAYS_MS) {
            kotlinx.coroutines.delay(wait)
            val active = runCatching { activeNotifications.orEmpty() }.getOrNull() ?: continue
            val current = active.firstOrNull { it.key == key }
            if (current != null) {
                updateOngoing(current)
            } else {
                // A provider can replace its notification key during a command.
                // Publish the replacement first so the visible card does not vanish.
                val old = ongoingNotifications[key]
                val mode = lastClockByKey[key]?.mode
                val replacements = active.filter {
                    old != null && it.packageName == old.packageName && clockModeFor(it) == mode && mode != null
                }
                deferClockRemoval(key)
                replacements.forEach(::updateOngoing)
                return
            }
        }
    }

    private fun removeOngoingClock(key: String) {
        clockRemovalJobs.remove(key)?.cancel()
        lastClockByKey.remove(key)
        if (ongoingNotifications.remove(key) != null) refreshOngoing()
    }

    /** OEM clocks can cancel and repost their live notification as one state change. */
    private fun deferClockRemoval(key: String) {
        if (clockRemovalJobs.containsKey(key)) return
        val listenerScope = scope ?: return removeOngoingClock(key)
        clockRemovalJobs[key] = listenerScope.launch {
            kotlinx.coroutines.delay(CLOCK_REPOST_GRACE_MS)
            clockRemovalJobs.remove(key)
            val snapshot = runCatching { activeNotifications.orEmpty() }.getOrNull()
            val current = snapshot?.firstOrNull { it.key == key }
            if (current != null) updateOngoing(current) else removeOngoingClock(key)
        }
    }

    /** Remove only keys explicitly reported gone, never another still-active timer. */
    private fun replaceRemovedClock(sbn: StatusBarNotification, mode: OngoingClockMode) {
        clockRemovalJobs.remove(sbn.key)?.cancel()
        val replaced = clockRemovalJobs.keys.filter { key ->
            ongoingNotifications[key]?.packageName == sbn.packageName && lastClockByKey[key]?.mode == mode
        }
        for (key in replaced) {
            clockRemovalJobs.remove(key)?.cancel()
            ongoingNotifications.remove(key)
            lastClockByKey.remove(key)
        }
    }

    override fun onListenerDisconnected() {
        mediaSource?.stop()
        mediaSource = null
        storeInstalls.stop()
        recordingKeys.clear()
        transfers.clear()
        halo.clear()
        SymphonyNoticeStore.clear()
        clockRemovalJobs.values.forEach { it.cancel() }
        clockRemovalJobs.clear()
        clockRefreshJobs.values.forEach { it.cancel() }
        clockRefreshJobs.clear()
        ongoingNotifications.clear()
        lastClockByKey.clear()
        IslandEventBus.setOngoing(null)
        NotificationArtwork.clear()
        VpnCardStore.clearNotifications()
        scope?.cancel()
        scope = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        if (handleRecording(posted)) return
        processPosted(posted)
    }

    private fun processPosted(posted: StatusBarNotification) {
        // Halo-задача обновляется всегда, даже если пилюля занята другим событием (ТЗ §8.1).
        if (posted.packageName != packageName) {
            storeInstalls.observe(posted, storeChannelName(posted))
            trackVpnNotification(posted)
            trackHalo(posted)
            updateOngoing(posted)
        }
        // A clock update is state, not a new chat-style peek or file transfer.
        if (posted.packageName != packageName && clockModeFor(posted) != null) return
        if (posted.packageName != packageName) {
            val channel = storeChannelName(posted)
            val accepted = transfers.posted(posted, channel)
            if (posted.packageName == "com.android.vending" &&
                applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                val n = posted.notification
                val p = n.extras?.readTransferProgress()
                Log.d("StoreFlow", "Play channel=${n.channelId}, category=${n.category}, " +
                    "summary=${isStoreSummary(posted)}, max=${p?.maximum}, progress=${p?.progress}, accepted=$accepted")
            }
            if (accepted) return
        }
        // Обновления в плеерах приходят сотнями: медиа обновляем всегда, превью — с троттлингом.
        mediaSource?.refresh()
        if (posted.packageName != packageName) {
            handleNotification(posted)
        }
    }

    override fun onDestroy() {
        storeInstalls.stop()
        super.onDestroy()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        sbn?.let {
            recordingKeys.remove(it.key)
            transfers.notificationRemoved(it, reason)
            NotificationArtwork.remove(it.key)
            VpnCardStore.onRemoved(it.key)
            if (lastClockByKey.containsKey(it.key) && ongoingNotifications.containsKey(it.key)) {
                deferClockRemoval(it.key)
            } else {
                lastClockByKey.remove(it.key)
                if (ongoingNotifications.remove(it.key) != null) refreshOngoing()
            }
            runCatching { halo.removed(it) }.onFailure { error -> logFailure("Halo removal", error) }
            HaloEventStore.setCall(it.key, false)
            HaloEventStore.clearNotice(it.key)
            SymphonyNoticeStore.remove(it.key)
        }
    }

    /** Consume OEM recording notifications even when the dedicated alert is disabled. */
    private fun handleRecording(sbn: StatusBarNotification, initial: Boolean = false): Boolean {
        val note = sbn.notification ?: return false
        val extras = note.extras
        val text = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT)
            .mapNotNull { extras?.getCharSequence(it)?.toString() }.joinToString(" ")
        val state = recordingNotification(
            sbn.packageName, note.channelId.orEmpty(), text,
            note.flags and Notification.FLAG_ONGOING_EVENT != 0,
            NotificationActionExecutor.available(note).contains(NotificationCommand.STOP),
        )
        val tracked = sbn.key in recordingKeys
        val consumed = state != RecordingNotice.NONE || tracked
        if (consumed) {
            // Never let recording become a pinned OTHER task, a download, or a generic message.
            removeOngoingClock(sbn.key)
            transfers.removed(sbn.key)
            HaloEventStore.clearNotice(sbn.key)
            SymphonyNoticeStore.remove(sbn.key)
            when (state) {
                RecordingNotice.ACTIVE -> {
                    val wasActive = recordingKeys.isNotEmpty()
                    recordingKeys.add(sbn.key)
                    if (!initial && !wasActive) publisher?.publish(kind = AlertCatalog.SCREEN_RECORDING.kind)
                }
                RecordingNotice.FINISHED, RecordingNotice.NONE -> recordingKeys.remove(sbn.key)
            }
        }
        return consumed
    }

    private fun trackVpnNotification(sbn: StatusBarNotification) {
        if (sbn.packageName != VpnCardStore.DNSNET && sbn.packageName != VpnCardStore.INCY) return
        val extras = sbn.notification?.extras ?: return
        VpnCardStore.onPosted(
            sbn.key,
            sbn.packageName,
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
        )
        // The VPN transport may have been reported before the foreground
        // notification. Refresh an already visible card without creating a
        // second event or stealing the user's currently expanded card.
        if (VpnCardStore.snapshot().transportConnected) {
            IslandEventBus.publish(
                IslandEvent(
                    kind = AlertCatalog.VPN_CONNECTED.kind,
                    title = if (sbn.packageName == VpnCardStore.INCY) "INCY" else "DNSNet",
                    updateOnly = true,
                ),
            )
        }
    }

    private fun storeChannelName(sbn: StatusBarNotification): String {
        if (StoreCatalog.find(sbn.packageName) == null) return ""
        return runCatching {
            val ranking = Ranking()
            if (currentRanking.getRanking(sbn.key, ranking)) ranking.channel?.name?.toString().orEmpty() else ""
        }.getOrDefault("")
    }

    private fun trackHalo(sbn: StatusBarNotification) {
        runCatching { halo.posted(sbn, storeChannelName(sbn)) }.onFailure { logFailure("Halo observation", it) }
        val notification = sbn.notification
        val ongoing = notification != null && notification.flags and Notification.FLAG_ONGOING_EVENT != 0
        val interrupting = ongoing || notification?.fullScreenIntent != null
        HaloEventStore.setCall(sbn.key, notification?.category == Notification.CATEGORY_CALL && interrupting)
    }

    private fun clockModeFor(sbn: StatusBarNotification): OngoingClockMode? {
        val notice = sbn.notification ?: return null
        val extras = notice.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = listOf(Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUB_TEXT)
            .mapNotNull { extras?.getCharSequence(it)?.toString() }.joinToString(" ")
        val mode = OngoingClassifier.clockMode(
            sbn.packageName, notice.category, title, text,
            isChronometer = extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) == true,
            countsDown = extras?.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN) == true,
            channelId = notice.channelId,
        ) ?: lastClockByKey[sbn.key]?.mode
        val countsDown = extras?.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN) == true
        return mode ?: clockModeFromControls(sbn, notice, title, text, countsDown)
    }

    /** Some OEMs post only a formatted duration and action icons while running. */
    private fun clockModeFromControls(
        sbn: StatusBarNotification,
        notice: Notification,
        title: String,
        text: String,
        countsDown: Boolean,
    ): OngoingClockMode? {
        if (!OngoingClassifier.isClockPackage(sbn.packageName) ||
            notice.category == Notification.CATEGORY_ALARM
        ) {
            return null
        }
        val controls = NotificationActionExecutor.available(notice, OngoingClockMode.STOPWATCH, this)
        return when {
            NotificationCommand.LAP in controls -> OngoingClockMode.STOPWATCH
            NotificationCommand.ADD_MINUTE in controls -> OngoingClockMode.COUNTDOWN
            OngoingClockText.parse("$title $text") != null &&
                controls.any { it == NotificationCommand.PAUSE || it == NotificationCommand.RESUME } ->
                if (countsDown) OngoingClockMode.COUNTDOWN else OngoingClockMode.STOPWATCH
            else -> null
        }
    }

    /** Collect actual ongoing notifications, not media or file transfers managed elsewhere. */
    private fun updateOngoing(sbn: StatusBarNotification) {
        val notice = sbn.notification ?: return
        val effectiveMode = clockModeFor(sbn)
        val ongoing = isLiveOngoing(sbn, notice, effectiveMode)
        val ignored = isIgnoredNotice(notice, effectiveMode)
        if (ongoing && !ignored) {
            retainOngoing(sbn, notice, effectiveMode)
        } else {
            ongoingNotifications.remove(sbn.key)
            lastClockByKey.remove(sbn.key)
        }
        refreshOngoing()
    }

    /** A recognized clock remains live even if the OEM omits FLAG_ONGOING_EVENT. */
    private fun isLiveOngoing(
        sbn: StatusBarNotification,
        notice: Notification,
        effectiveMode: OngoingClockMode?,
    ): Boolean {
        val extras = notice.extras
        val liveClock = effectiveMode != null &&
            extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) == true
        val clockControls = effectiveMode != null && hasClockControls(notice, effectiveMode)
        return notice.flags and Notification.FLAG_ONGOING_EVENT != 0 || liveClock || clockControls ||
            (effectiveMode != null && OngoingClassifier.isClockPackage(sbn.packageName))
    }

    private fun hasClockControls(notice: Notification, mode: OngoingClockMode): Boolean =
        NotificationActionExecutor.available(notice, mode, this).any {
            it == NotificationCommand.PAUSE || it == NotificationCommand.RESUME ||
                it == NotificationCommand.RESET || it == NotificationCommand.LAP ||
                it == NotificationCommand.STOP || it == NotificationCommand.CANCEL
        }

    private fun retainOngoing(
        sbn: StatusBarNotification,
        notice: Notification,
        effectiveMode: OngoingClockMode?,
    ) {
        if (effectiveMode != null) replaceRemovedClock(sbn, effectiveMode)
        ongoingNotifications[sbn.key] = sbn
        // Track all clocks, even when another live activity currently owns the card.
        if (effectiveMode != null) clockForNotification(sbn.key, notice, effectiveMode)
        // Bound retained active references; listener may run for weeks.
        if (ongoingNotifications.size > MAX_ONGOING) {
            val evictedKey = ongoingNotifications.keys.first()
            ongoingNotifications.remove(evictedKey)
            lastClockByKey.remove(evictedKey)
        }
    }

    /**
     * Прогресс без режима и медиа-сессии рисует другой слой: здесь остаются только живые задачи.
     */
    private fun isIgnoredNotice(notice: Notification, effectiveMode: OngoingClockMode?): Boolean =
        notice.flags and Notification.FLAG_GROUP_SUMMARY != 0 ||
            notice.category == Notification.CATEGORY_TRANSPORT ||
            (notice.category == PROGRESS_CATEGORY && effectiveMode == null) ||
            notice.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true ||
            (
                effectiveMode == null &&
                    notice.extras?.containsKey(Notification.EXTRA_PROGRESS_MAX) == true &&
                    ((notice.extras?.getInt(Notification.EXTRA_PROGRESS_MAX, NO_PROGRESS) ?: NO_PROGRESS) > NO_PROGRESS)
            )

    /** Priority: live call, navigation, timer, then opt-in miscellaneous tasks. */
    private fun refreshOngoing() {
        val config = settings.ongoing
        val active =
            ongoingNotifications.values.mapNotNull { sbn -> ongoingCandidate(sbn, config) }
        val selected = active.maxByOrNull { (kind, _) -> priorityOf(kind) }
        val locked = getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true
        IslandEventBus.setOngoing(selected?.let { (kind, sbn) -> ongoingEvent(kind, sbn, config, locked) })
    }

    /** A live task we are willing to show, or null when the user has it switched off. */
    private fun ongoingCandidate(
        sbn: StatusBarNotification,
        config: OngoingEventsConfig,
    ): Pair<OngoingKind, StatusBarNotification>? {
        val notification = sbn.notification
        val extras = notification?.extras
        val kind =
            OngoingClassifier.classify(
                sbn.packageName,
                notification?.category,
                extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                isChronometer = extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false) == true,
                countsDown = extras?.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false) == true,
            )
        val retained = if (kind == OngoingKind.OTHER && clockModeFor(sbn) != null) OngoingKind.TIMER else kind
        return if (config.allows(retained)) retained to sbn else null
    }

    private fun priorityOf(kind: OngoingKind): Int =
        when (kind) {
            OngoingKind.CALL -> PRIORITY_CALL
            OngoingKind.NAVIGATION -> PRIORITY_NAVIGATION
            OngoingKind.TIMER -> PRIORITY_TIMER
            OngoingKind.OTHER -> PRIORITY_OTHER
        }

    private fun ongoingEvent(
        kind: OngoingKind,
        sbn: StatusBarNotification,
        config: OngoingEventsConfig,
        locked: Boolean,
    ): IslandEvent {
        val notification = sbn.notification
        val label = appLabel(sbn.packageName)
        val title =
            notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val subtitle =
            notification.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val clock = clockFor(kind, sbn, notification)
        val actions = NotificationActionExecutor.available(notification, clock?.mode, this)
        return IslandEvent(
            kind = IslandKind("ongoing_${kind.name.lowercase()}"),
            title =
                when (clock?.mode) {
                    OngoingClockMode.COUNTDOWN -> getString(R.string.ongoing_countdown_title)
                    OngoingClockMode.STOPWATCH -> getString(R.string.ongoing_stopwatch_title)
                    null -> if (locked) label else title.ifBlank { label }.take(MAX_TITLE_LENGTH)
                },
            subtitle = if (locked) "" else if (clock != null) label else subtitle.take(MAX_SUBTITLE_LENGTH),
            accentColorArgb = config.accentColorArgb,
            value = clock?.displayAt(SystemClock.elapsedRealtime()).orEmpty(),
            clock = clock,
            notificationCard =
                if (locked) {
                    null
                } else {
                    NotificationCard(
                        key = sbn.key,
                        canOpen = dev.kapsula.island.core.model.NotificationCommand.OPEN in actions,
                        availableActions = actions,
                    )
                },
            sticky = true,
        )
    }

    /** Timers read the provider clock; other tasks never invent a duration. */
    private fun clockFor(
        kind: OngoingKind,
        sbn: StatusBarNotification,
        notification: Notification,
    ): OngoingClock? {
        if (kind != OngoingKind.TIMER) return null
        return clockModeFor(sbn)?.let { clockForNotification(sbn.key, notification, it) }
    }

    private fun clockForNotification(
        key: String,
        notification: Notification,
        mode: OngoingClockMode,
    ): OngoingClock {
        val updated = OngoingClockReader.read(
            notification, mode, NotificationActionExecutor.available(notification, mode, this),
        )
        val old = lastClockByKey[key]
        val snapshot = if (updated.sampleTimeMs == null && old?.mode == mode) {
            // Some OEM Clock apps remove chronometer metadata on Pause. Freeze
            // the actual previous reading rather than resetting to '--:--'.
            val now = SystemClock.elapsedRealtime()
            updated.copy(
                sampleTimeMs = old.timeAt(now),
                sampledAtElapsedRealtimeMs = now,
                running = false,
            )
        } else updated
        lastClockByKey[key] = snapshot
        return snapshot
    }

    private fun handleNotification(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        // A clock update and MediaSource playback state must not turn into a new alert/peek.
        val isStateUpdate = clockModeFor(sbn) != null ||
            notification.category == Notification.CATEGORY_TRANSPORT ||
            notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
        if (isStateUpdate) return
        if (isAlarm(sbn)) {
            publisher?.publish(kind = AlertCatalog.ALARM_RINGING.kind, value = notificationText(sbn))
        } else {
            publishPeek(sbn)
        }
    }

    private fun publishPeek(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val text = notificationText(sbn)
        val telegram = sbn.packageName.startsWith(TELEGRAM_PACKAGE) ||
            sbn.packageName == TELEGRAM_X_PACKAGE
        val skipped = notification.flags and SKIPPED_FLAGS != NO_PROGRESS || text.isEmpty()
        if (!skipped) {
            val now = SystemClock.uptimeMillis()
            if (allowPeek(sbn, text, now, telegram)) {
                lastPeekMs = now
                if (telegram) publishTelegramPeek(sbn, notification, text)
                else publishStandardPeek(sbn, text)
            }
        }
    }

    /** Decides whether a peek may be shown; Halo tracking may consume it silently. */
    private fun allowPeek(
        sbn: StatusBarNotification,
        text: String,
        now: Long,
        telegram: Boolean,
    ): Boolean {
        if (!isHaloTracked(sbn)) {
            return now - lastPeekMs >= peekThrottle(telegram)
        }
        val recorded = recordHaloNotice(sbn, text)
        val minimal = settings.halo.ownerPriority == HaloOwnerPriority.MINIMAL
        val burst = !minimal && recorded.isNew && recorded.burst
        if (burst) {
            lastPeekMs = now
            IslandEventBus.publish(IslandEvent(SymphonyNoticeStore.GROUP_KIND, "", durationMs = PEEK_DURATION_MS))
        }
        return !minimal && !burst && recorded.isNew
    }

    private fun isHaloTracked(sbn: StatusBarNotification): Boolean {
        val config = settings.halo
        return config.enabled && config.flow.enabled && config.flow.notificationAccent &&
            config.allows(sbn.packageName, HaloEventKind.MESSAGE)
    }

    private fun peekThrottle(telegram: Boolean): Long =
        if (telegram) TELEGRAM_PEEK_THROTTLE_MS else PEEK_THROTTLE_MS

    private fun recordHaloNotice(sbn: StatusBarNotification, text: String): SymphonyNoticeStore.Recorded {
        val elapsed = SystemClock.elapsedRealtime()
        val locked = getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true
        val recorded = SymphonyNoticeStore.record(sbn.key, sbn.packageName, elapsed,
            fingerprint = text.hashCode(), preview = text.takeUnless { locked },
            canOpen = !locked && sbn.notification.contentIntent != null)
        if (recorded.isNew) {
            val kind = noticeKind(sbn.notification)
            HaloEventStore.setNotice(sbn.packageName, elapsed, sbn.key, kind)
        }
        return recorded
    }

    private fun noticeKind(notification: Notification): HaloNoticeKind =
        if (notification.category == Notification.CATEGORY_CALL) {
            HaloNoticeKind.MISSED_CALL
        } else {
            HaloNoticeKind.MESSAGE
        }

    private fun publishStandardPeek(sbn: StatusBarNotification, text: String) {
        val locked = getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true
        IslandEventBus.publish(
            IslandEvent(
                kind = PEEK_KIND,
                title = appLabel(sbn.packageName),
                subtitle = if (locked) getString(R.string.telegram_notification_private) else text.take(MAX_PEEK_BODY),
                notificationCard = if (locked) null else NotificationCard(
                    key = sbn.key,
                    canOpen = sbn.notification.contentIntent != null,
                ),
                durationMs = PEEK_DURATION_MS,
            ),
        )
    }

    private fun publishTelegramPeek(sbn: StatusBarNotification, notification: Notification, text: String) {
        // Respect locked-device privacy regardless of the sender's notification
        // visibility setting. Message content is never persisted by this listener.
        val locked = getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true
        val extras = notification.extras
        val sender = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?.trim()?.take(MAX_TITLE_LENGTH).orEmpty()
        val chat = extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?.trim()?.take(MAX_TITLE_LENGTH)
        val message = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?.replace(Regex("[\\r\\n\\t]+"), " ")?.trim()?.take(MAX_PEEK_BODY).orEmpty()
        val available = NotificationActionExecutor.available(notification)
        IslandEventBus.publish(
            IslandEvent(
                kind = TELEGRAM_KIND,
                title = if (locked) getString(R.string.telegram_notification_title)
                    else sender.ifBlank { appLabel(sbn.packageName) },
                subtitle = if (locked) getString(R.string.telegram_notification_private)
                    else message.ifBlank { text.take(MAX_PEEK_BODY) },
                artworkUri = if (locked) null else notificationAvatar(sbn),
                notificationCard = if (locked) null else NotificationCard(
                    key = sbn.key,
                    canOpen = dev.kapsula.island.core.model.NotificationCommand.OPEN in available,
                    canMarkRead = dev.kapsula.island.core.model.NotificationCommand.MARK_READ in available,
                    conversationTitle = chat,
                    messageText = message,
                    availableActions = available,
                ),
                durationMs = TELEGRAM_PEEK_DURATION_MS,
            ),
        )
    }

    /** Use the notification's own large icon when Telegram exposes a contact avatar. */
    private fun notificationAvatar(sbn: StatusBarNotification): String? = runCatching {
        val icon = sbn.notification?.getLargeIcon() ?: return@runCatching null
        val drawable = icon.loadDrawable(this) ?: return@runCatching null
        val bitmap = Bitmap.createBitmap(AVATAR_SIZE_PX, AVATAR_SIZE_PX, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, AVATAR_SIZE_PX, AVATAR_SIZE_PX)
        drawable.draw(Canvas(bitmap))
        NotificationArtwork.put(sbn.key, bitmap)
    }.getOrNull()

    private fun isAlarm(sbn: StatusBarNotification): Boolean =
        sbn.notification?.category == Notification.CATEGORY_ALARM

    private fun notificationText(sbn: StatusBarNotification): String {
        val extras = sbn.notification?.extras ?: return ""
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        return listOf(title, text).filter(String::isNotBlank).joinToString(" · ")
    }

    private fun appLabel(packageName: String): String = runCatching {
        val info = packageManager.getApplicationInfo(packageName, 0)
        packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(packageName)

    companion object {
        private const val NO_PROGRESS = 0
        private const val MAX_ONGOING = 40
        private val CLOCK_ACTION_REFRESH_DELAYS_MS = longArrayOf(120L, 250L, 500L, 900L)
        private const val CLOCK_REPOST_GRACE_MS = 450L
        private const val PROGRESS_CATEGORY = "progress"
        private const val PRIORITY_CALL = 4
        private const val PRIORITY_NAVIGATION = 3
        private const val PRIORITY_TIMER = 2
        private const val PRIORITY_OTHER = 1
        private const val MAX_TITLE_LENGTH = 80
        private const val MAX_SUBTITLE_LENGTH = 140
        private const val PEEK_THROTTLE_MS = 1_500L
        private const val TELEGRAM_PEEK_THROTTLE_MS = 350L
        private const val TELEGRAM_PEEK_DURATION_MS = 6_500L
        private const val MAX_PEEK_BODY = 220
        private const val AVATAR_SIZE_PX = 96
        private const val TELEGRAM_PACKAGE = "org.telegram.messenger"
        private const val TELEGRAM_X_PACKAGE = "org.thunderdog.challegram"
        val TELEGRAM_KIND = IslandKind("message_telegram")
        private const val PEEK_DURATION_MS = 4_000L

        /** Служебные уведомления (сводки групп и «постоянные») в превью не показываем. */
        const val SKIPPED_FLAGS = Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT

        /** Превью уведомлений — ядро острова, всегда включено (05 §1). */
        val PEEK_KIND: IslandKind = IslandKind("notification")

        private fun logFailure(message: String, throwable: Throwable) {
            Log.w("KapsulaListener", "$message: ${throwable.javaClass.simpleName}")
        }
    }
}
