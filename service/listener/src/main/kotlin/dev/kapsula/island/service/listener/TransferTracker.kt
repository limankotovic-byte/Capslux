package dev.kapsula.island.service.listener

import android.app.Notification
import android.os.Bundle
import dev.kapsula.island.core.model.TransferDirection
import java.util.Locale

/**
 * Чтение структурированного прогресса из extras уведомления (ТЗ §6.1).
 * Общий помощник для пилюли и для задач Halo, чтобы поля читались одинаково.
 */
internal fun Bundle.readTransferProgress(): TransferProgress? =
    TransferProgress(
        getInt(Notification.EXTRA_PROGRESS),
        getInt(Notification.EXTRA_PROGRESS_MAX),
        getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE),
    ).takeIf { it.maximum > 0 || it.indeterminate }

/** Шкала уведомления: байты, проценты или неопределённый прогресс. */
internal data class TransferProgress(
    val progress: Int,
    val maximum: Int,
    val indeterminate: Boolean,
) {
    val fraction: Float?
        get() = if (indeterminate || maximum <= 0) null else progress.coerceIn(0, maximum).toFloat() / maximum

    /** Максимум в байтах сообщают только системные загрузки; шкала 100 — это проценты. */
    val scaleBytes: Long?
        get() = maximum.toLong().takeIf { !indeterminate && maximum >= MIN_BYTE_TOTAL }

    private companion object {
        const val MIN_BYTE_TOTAL = 10_000
    }
}

/** Значения размера из текста уведомления: «12,4 МБ из 48,0 МБ». */
internal data class TransferSizes(
    val done: Long,
    val total: Long,
) {
    val fraction: Float get() = (done.toFloat() / total).coerceIn(0f, 1f)
}

internal fun transferDirection(packageName: String, channel: String): TransferDirection? {
    val id = channel.lowercase(Locale.ROOT)
    return if (packageName == KDE_PACKAGE || packageName.startsWith("$KDE_PACKAGE.")) {
        kdeDirection(id)
    } else {
        when {
            StoreCatalog.find(packageName) != null -> TransferDirection.DOWN
            packageName in BLUETOOTH_PACKAGES -> TransferDirection.BLUETOOTH
            packageName in DOWNLOAD_PACKAGES || "download" in id -> TransferDirection.DOWN
            "upload" in id || "outgoing_transfer" in id -> TransferDirection.UP
            "filetransfer" in id || "file_transfer" in id -> TransferDirection.BLUETOOTH
            else -> null
        }
    }
}

/** Каналы KDE Connect сами называют направление передачи файла. */
private fun kdeDirection(id: String): TransferDirection? = when (id) {
    "filetransfer_upload" -> TransferDirection.UP
    "filetransfer", "filetransfer_download" -> TransferDirection.DOWN
    else -> null
}

/** Скорость считается только по реальным байтам: проценты в секунду пользователю ничего не говорят. */
internal class TransferRate {
    private var previous: Sample? = null

    fun observe(
        doneBytes: Long?,
        now: Long,
    ): Float? {
        val current = doneBytes ?: return null
        val last = previous
        previous = Sample(current, now)
        val elapsed = last?.let { now - it.time } ?: 0L
        val grew = last != null && current > last.bytes && elapsed >= MIN_SAMPLE_MS
        return if (grew) (current - last.bytes) * MILLIS_PER_SECOND / elapsed else null
    }

    private data class Sample(val bytes: Long, val time: Long)

    private companion object {
        const val MIN_SAMPLE_MS = 600L
        const val MILLIS_PER_SECOND = 1_000f
    }
}

private const val KDE_PACKAGE = "org.kde.kdeconnect_tp"
private val BLUETOOTH_PACKAGES = setOf("com.android.bluetooth", "com.android.bluetooth.services")
private val DOWNLOAD_PACKAGES = setOf("com.android.providers.downloads", "com.android.providers.downloads.ui")
