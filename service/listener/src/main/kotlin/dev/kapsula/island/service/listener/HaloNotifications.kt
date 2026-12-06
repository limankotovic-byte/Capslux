package dev.kapsula.island.service.listener

import android.app.Notification
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.model.HaloEventKind
import dev.kapsula.island.core.model.HaloSignal
import dev.kapsula.island.core.model.HaloSource
import dev.kapsula.island.core.model.TransferDirection
import dev.kapsula.island.core.model.TransferDirection.DOWN

/**
 * Мост «уведомление → задача Halo» (ТЗ §6, §7). Переиспользует тот же разбор
 * каналов и полей, что и пилюля ([transferDirection], [readTransferProgress]),
 * а поверх добавляет тип события, этап и уровень доверия к проценту.
 *
 * Ничего не сохраняет и не отправляет наружу: в памяти живёт только текущее
 * наблюдение, как и у остального конвейера уведомлений.
 */
internal class HaloNotifications {
    fun posted(sbn: StatusBarNotification, channelName: String = "") {
        val signal = signalOf(sbn, channelName = channelName)
        if (signal != null) {
            HaloEventStore.update(signal)
        } else if (HaloEventStore.snapshot.value.byId(sbn.key) != null) {
            HaloEventStore.remove(removalSignal(sbn))
        }
    }

    /**
     * Уведомление исчезло: закрываем задачу по явному тексту, иначе как неизвестный
     * конец (ТЗ §2.3). Возвращает итоговую задачу — для короткого эффекта завершения.
     */
    fun removed(sbn: StatusBarNotification) = HaloEventStore.remove(signalOf(sbn, removed = true) ?: removalSignal(sbn))

    fun clear() {
        HaloEventStore.clear()
    }

    private fun signalOf(
        sbn: StatusBarNotification,
        removed: Boolean = false,
        channelName: String = "",
    ): HaloSignal? {
        val notification = sbn.notification
        val direction = transferDirection(sbn.packageName, notification?.channelId.orEmpty())
        val extras = notification?.extras
        val title = clean(extras?.getCharSequence(Notification.EXTRA_TITLE))
        val text = clean(extras?.getCharSequence(Notification.EXTRA_TEXT))
        val subText = clean(extras?.getCharSequence(Notification.EXTRA_SUB_TEXT))
        val store = StoreCatalog.find(sbn.packageName)
        val actual = extras?.readTransferProgress()
        val structured = if (store != null) storeNotificationProgress(sbn, channelName) else actual
        val storeUnresolved = store != null && structured == null
        if (notification == null || direction == null || storeUnresolved) return null
        val textPercent = fallbackProgress(structured, text, subText)
        return HaloSignal(
            key = sbn.key,
            packageName = sbn.packageName,
            kind = kindOf(direction),
            title = title,
            text = text,
            subText = subText,
            progress = structured?.fraction ?: textPercent,
            indeterminate = structured?.indeterminate == true && textPercent == null,
            ongoing = notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
            groupSummary = if (store != null) {
                isStoreSummary(sbn)
            } else {
                notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
            },
            source = sourceOf(actual, if (actual == null) structured?.fraction ?: textPercent else textPercent),
            nowMillis = SystemClock.elapsedRealtime(),
            removed = removed,
            direction = direction,
        )
    }

    private fun fallbackProgress(progress: TransferProgress?, text: String, subText: String): Float? {
        if (progress?.fraction != null) return null
        return parseSizes(text, subText)?.fraction ?: parsePercent(text, subText).takeIf { progress == null }
    }

    /** Уведомление уже недоступно: закрываем задачу без выдумывания результата. */
    private fun removalSignal(sbn: StatusBarNotification) =
        HaloSignal(
            key = sbn.key,
            packageName = sbn.packageName,
            kind = kindOf(transferDirection(sbn.packageName, sbn.notification?.channelId.orEmpty())),
            nowMillis = SystemClock.elapsedRealtime(),
            removed = true,
        )

    private fun kindOf(direction: TransferDirection?): HaloEventKind =
        if (direction == DOWN) HaloEventKind.DOWNLOAD else HaloEventKind.TRANSFER

    /**
     * Доверие к значению: структурированные поля — высшее, разобранный из текста
     * процент — ограниченное, отсутствие данных — неизвестно (ТЗ §6.4).
     */
    private fun sourceOf(
        structured: TransferProgress?,
        textPercent: Float?,
    ): HaloSource =
        when {
            structured?.fraction != null -> HaloSource.STRUCTURED_NOTIFICATION
            textPercent != null -> HaloSource.SAFE_TEXT_FALLBACK
            structured != null -> HaloSource.STRUCTURED_NOTIFICATION
            else -> HaloSource.UNKNOWN
        }

    private fun clean(text: CharSequence?): String =
        text?.toString().orEmpty().take(TEXT_LIMIT).replace(LineBreaks, " ").trim()

    private companion object {
        const val TEXT_LIMIT = 180
        val LineBreaks = Regex("\\s*\\n\\s*")
    }
}
