package dev.kapsula.island.service.listener

import android.app.Notification
import android.content.Context
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.TransferDirection
import kotlin.math.roundToInt

/** Показывает один реальный активный перенос; оставшиеся переходят на остров по очереди. */
internal class TransferNotifications(private val context: Context) {
    private data class Tracked(val rate: TransferRate, val event: IslandEvent)

    private val active = linkedMapOf<String, Tracked>()
    private val downloads = StoreDownloadCards(context)
    private val artwork = StoreArtworkCache(context)

    fun posted(sbn: StatusBarNotification, channelName: String = "", initial: Boolean = false): Boolean {
        val before = active.keys.firstOrNull()
        val previous = active[sbn.key]?.event
        val rate = active[sbn.key]?.rate ?: TransferRate()
        val text = downloadStatusText(sbn)
        val store = StoreCatalog.find(sbn.packageName)
        val event = read(sbn, rate, channelName)
        val completed = previous?.takeIf { !initial && hasStoreCompletionEvidence(it, store, text) }
        return when {
            completed != null -> {
                removed(sbn.key)
                downloads.publish(completed, sbn.packageName)
                true
            }
            event == null -> consumeWithoutEvent(sbn, text, initial)
            else -> {
                publishEndedDownload(event, previous, text, initial, sbn.packageName)
                track(sbn, before, rate, event)
                true
            }
        }
    }

    fun notificationRemoved(sbn: StatusBarNotification, reason: Int) {
        val old = active[sbn.key]?.event
        val text = downloadStatusText(sbn)
        removed(sbn.key)
        val providerRemoval = old?.takeIf { it.isProviderSideRemoval(reason, text) }
        if (providerRemoval != null) {
            downloads.rememberRemoved(sbn.key, providerRemoval)
            if (hasCompletionEvidence(providerRemoval, sbn.packageName, text)) {
                downloads.publish(providerRemoval, sbn.packageName)
            }
        }
    }

    fun removed(key: String) {
        val wasVisible = active.keys.firstOrNull() == key
        active.remove(key)
        if (wasVisible) IslandEventBus.setTransfer(active.values.firstOrNull()?.event)
    }

    fun clear() {
        active.clear()
        downloads.clear()
        artwork.clear()
        IslandEventBus.setTransfer(null)
    }

    private fun read(
        sbn: StatusBarNotification,
        rate: TransferRate,
        channelName: String,
    ): IslandEvent? =
        sbn.notification?.let { notification ->
            transferDirection(sbn.packageName, notification.channelId.orEmpty())?.let { direction ->
                val extras = notification.extras
                val store = StoreCatalog.find(sbn.packageName)
                val progress = if (store != null) {
                    storeNotificationProgress(sbn, channelName)
                } else {
                    extras?.readTransferProgress()
                }
                val visible = if (store != null) !isStoreSummary(sbn) else isVisibleTransfer(notification)
                if (extras == null || progress == null || !visible) {
                    null
                } else {
                    event(sbn, notification, direction, progress, rate)
                }
            }
        }

    private fun event(
        sbn: StatusBarNotification,
        notification: Notification,
        direction: TransferDirection,
        progress: TransferProgress,
        rate: TransferRate,
    ): IslandEvent {
        val extras = checkNotNull(notification.extras)
        val sourceTitle = cleanTransferText(extras.getCharSequence(Notification.EXTRA_TITLE))
        val sourceText = cleanTransferText(extras.getCharSequence(Notification.EXTRA_TEXT))
        val subLine = cleanTransferText(extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        val store = StoreCatalog.find(sbn.packageName)
        val sizes = transferSizes(progress, store, sourceText, subLine, sourceTitle)
        val fraction = progress.fraction ?: sizes?.fraction
        val reported = speedPattern.find("$sourceText $subLine $sourceTitle")?.value
        val measured = rate.observe(sizes?.done, SystemClock.elapsedRealtime())
        val speed = reported ?: measured?.let { formatSpeed(context, it) }
        val kde = sbn.packageName.startsWith(KDE_PACKAGE)
        val amount = sizes?.let {
            context.getString(
                R.string.transfer_amount,
                formatSize(context, it.done),
                formatSize(context, it.total),
            )
        }
        val source = store?.title
            ?: context.getString(if (kde) R.string.transfer_source_kde else R.string.transfer_source_app)
        val detail = listOfNotNull(source, amount, speed).joinToString(" · ")
        val percent = fraction?.let { (it * PERCENT_MAX).roundToInt() }
        return IslandEvent(
            kind = FileTransfer.KIND,
            title = transferTitle(context, store, direction, kde, sourceTitle),
            subtitle = transferSubtitle(context, store, kde, sourceTitle, sourceText),
            accentColorArgb = store?.accent,
            artworkUri = store?.let { artwork.icon(sbn.packageName) },
            value = percent?.let { context.getString(R.string.transfer_percent, it) }.orEmpty(),
            progress = fraction,
            transfer = FileTransfer(
                direction = direction,
                detail = detail,
                notificationKey = sbn.key,
                actions = NotificationActionExecutor.available(notification),
                storeName = store?.title,
                sourcePackage = sbn.packageName,
                fileName = sourceTitle.takeIf { it.isNotBlank() },
                downloadAtEnd = hasDownloadEnded(extras, sizes, sourceText),
            ),
        )
    }

    /** Провайдеры иногда публикуют завершение под новым ключом уведомления. */
    private fun consumeWithoutEvent(sbn: StatusBarNotification, text: String, initial: Boolean): Boolean {
        val match = lateCompletion(sbn, text, initial)
        if (match == null) removed(sbn.key) else match.transfer?.notificationKey?.let(::removed)
        match?.let { downloads.publish(it, sbn.packageName) }
        return match != null
    }

    private fun lateCompletion(sbn: StatusBarNotification, text: String, initial: Boolean): IslandEvent? {
        val title = cleanTransferText(sbn.notification?.extras?.getCharSequence(Notification.EXTRA_TITLE))
        if (initial || !isExplicitDownloadSuccess(text) || title.isBlank()) return null
        val candidates = (active.values.map { it.event } + downloads.recentEvents())
            .distinctBy { it.transfer?.notificationKey }
        return candidates.singleOrNull { it.matchesLateCompletion(sbn.packageName, title) }
    }

    private fun publishEndedDownload(
        event: IslandEvent,
        previous: IslandEvent?,
        text: String,
        initial: Boolean,
        pkg: String,
    ) {
        val ended = !initial && event.transfer?.downloadAtEnd == true &&
            previous?.transfer?.downloadAtEnd != true && !isInstallingStatus(text)
        if (ended) downloads.publish(event, pkg)
    }

    private fun track(sbn: StatusBarNotification, before: String?, rate: TransferRate, event: IslandEvent) {
        if (active.size >= TRACK_LIMIT && sbn.key !in active) return
        val previous = active.put(sbn.key, Tracked(rate, event))
        if ((before == null || before == sbn.key) && previous?.event != event) {
            IslandEventBus.setTransfer(event)
        }
    }

    private companion object {
        const val TRACK_LIMIT = 12
        const val PERCENT_MAX = 100
        const val KDE_PACKAGE = "org.kde.kdeconnect_tp"

        /** Скорость, которую отправитель написал сам; пересчёт из процентов не подставляется. */
        val speedPattern = Regex(
            """(?i)\d+(?:[.,]\d+)?\s*(?:[KMGT]i?B|[КМГТ]Б)\s*""" +
                """(?:/\s*(?:s|sec|сек|с)|ps|в секунду)\b""",
        )
    }
}

private fun isVisibleTransfer(notification: Notification): Boolean =
    notification.flags and Notification.FLAG_GROUP_SUMMARY == 0

private fun IslandEvent.matchesLateCompletion(pkg: String, title: String): Boolean =
    transfer?.direction == TransferDirection.DOWN && transfer?.sourcePackage == pkg &&
        transfer?.fileName?.equals(title, ignoreCase = true) == true

/** Только снятие самим провайдером после установки: не свайп, не пауза и не отмена. */
private fun IslandEvent.isProviderSideRemoval(reason: Int, text: String): Boolean =
    transfer?.direction == TransferDirection.DOWN &&
        reason == NotificationListenerService.REASON_APP_CANCEL && !isDownloadFailure(text)

private fun hasCompletionEvidence(event: IslandEvent, pkg: String, text: String): Boolean =
    event.transfer?.downloadAtEnd == true || isExplicitDownloadSuccess(text) ||
        (StoreCatalog.find(pkg) != null && isInstallingStatus(text))

private fun hasStoreCompletionEvidence(event: IslandEvent, store: StoreSource?, text: String): Boolean =
    event.transfer?.direction == TransferDirection.DOWN &&
        (isExplicitDownloadSuccess(text) || (store != null && isInstallingStatus(text)))
