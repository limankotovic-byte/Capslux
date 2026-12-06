package dev.kapsula.island.service.listener

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.service.notification.StatusBarNotification
import dev.kapsula.island.service.media.NotificationArtwork
import java.util.Locale
import kotlin.math.roundToInt

internal data class StoreSource(val title: String, val accent: Long, val packages: Set<String>)

internal object StoreCatalog {
    private val sources = listOf(
        StoreSource("Google Play", 0xFF34A853L, setOf("com.android.vending")),
        StoreSource("Komi Store", 0xFF56CDEFL, setOf("zed.rainxch.githubstore")),
        StoreSource("F-Droid", 0xFF52A8E8L, setOf("org.fdroid.fdroid", "org.fdroid.basic")),
        StoreSource("Aurora Store", 0xFF9575CDL, setOf("com.aurora.store")),
        StoreSource("AppGallery", 0xFFF04C63L, setOf("com.huawei.appmarket")),
        StoreSource("RuStore", 0xFF3478F6L, setOf("ru.vk.store")),
        StoreSource("GetApps", 0xFFFF963EL, setOf("com.xiaomi.mipicks", "com.xiaomi.market")),
        StoreSource("Galaxy Store", 0xFFE76AAFL, setOf("com.sec.android.app.samsungapps")),
        StoreSource("APKPure", 0xFF36C890L, setOf("com.apkpure.aegon")),
        StoreSource("Aptoide", 0xFFFF873FL, setOf("cm.aptoide.pt")),
        StoreSource("Obtainium", 0xFF61B4C8L, setOf("dev.imranr.obtainium")),
        StoreSource("Droid-ify", 0xFF56B8A9L, setOf("com.looker.droidify")),
        StoreSource("Neo Store", 0xFF8E9CF3L, setOf("com.machiav3lli.fdroid")),
        StoreSource("App Market", 0xFF51B6A2L, setOf("com.heytap.market", "com.oppo.market")),
        StoreSource("V-Appstore", 0xFF538BF8L, setOf("com.vivo.appstore")),
    )

    fun find(pkg: String?): StoreSource? = sources.firstOrNull { pkg != null && pkg in it.packages }
}

private const val PLAY_PACKAGE = "com.android.vending"
private const val KOMI_PACKAGE = "zed.rainxch.githubstore"
private const val KOMI_SUMMARY_ID = 1006
private const val PROGRESS_SCALE = 1000
private const val ICON_SIZE = 96

/** Формулировки, после которых активная загрузка уже не открывается. */
private val NEGATIVE_WORDS = listOf(
    "failed", "cancelled", "canceled", "installed", "complete",
    "ошибка", "отменено", "установлено", "завершено",
)

/** Слова активного процесса в тексте уведомления. */
private val ACTIVE_WORDS = listOf(
    "downloading", "installing", "скачивается", "скачивание", "загрузка",
    "установка", "устанавливается", "завантаження", "встановлення",
)

/** Имена каналов, которые сами говорят о процессе. */
private val ACTIVE_CHANNELS = setOf(
    "download", "downloads", "downloading", "installing", "download_progress", "app_downloads",
    "скачивается", "скачивание", "загрузка", "загрузки", "установка", "завантаження", "встановлення",
)

private val COMPLETE_MARKERS = listOf("complete", "failed")
private val REMAINING_WORDS = Regex("""(?i)(?:осталось|залишилось|remaining|left|time remaining)""")
private val DIGITS = Regex("""\d""")

/** Терминальные формулировки завершения и провала. */
private val TERMINAL_WORDS = listOf(
    "download complete", "downloaded successfully", "download failed", "download cancelled",
    "download canceled", "installation failed", "successfully installed", "загрузка завершена",
    "скачивание завершено", "скачано успешно", "загрузка отменена", "ошибка загрузки",
    "установка завершена", "не удалось установить",
)

/** Fallback only on evidence of an active download/install, never a store advertisement. */
internal fun storeProgress(channel: String, text: String, channelName: String = ""): TransferProgress? {
    val status = text.lowercase(Locale.ROOT)
    val terminal = NEGATIVE_WORDS.any { it in status }
    val active = ACTIVE_WORDS.any { it in status }
    val channelActive = listOf(channel, channelName).any { raw ->
        val name = raw.lowercase(Locale.ROOT)
        name in ACTIVE_CHANNELS || ("download" in name && COMPLETE_MARKERS.none { it in name })
    }
    val remaining = REMAINING_WORDS.containsMatchIn(status) && DIGITS.containsMatchIn(status)
    val candidate = !terminal && (active || channelActive || remaining)
    val fraction = if (candidate) parsePercent(text) ?: parseSizes(text)?.fraction else null
    return when {
        !candidate -> null
        fraction != null -> TransferProgress((fraction * PROGRESS_SCALE).roundToInt(), PROGRESS_SCALE, false)
        else -> TransferProgress(0, 0, true)
    }
}

/** Komi foreground service publishes an aggregate duplicate, not an individual task. */
internal fun isStoreSummary(sbn: StatusBarNotification): Boolean {
    val extras = sbn.notification.extras
    val aggregate = sbn.packageName == KOMI_PACKAGE && sbn.id == KOMI_SUMMARY_ID
    // Some Play builds expose the actual progress as a grouped notification;
    // it is kept only with real progress and a title.
    val playProgress = sbn.packageName == PLAY_PACKAGE && extras?.readTransferProgress() != null &&
        !extras.getCharSequence(Notification.EXTRA_TITLE).isNullOrBlank()
    val summary = sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
    return aggregate || (summary && !playProgress)
}

internal fun storeNotificationProgress(sbn: StatusBarNotification, channelName: String): TransferProgress? {
    val note = sbn.notification
    val extras = note.extras
    val text = listOf(Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUB_TEXT)
        .mapNotNull { extras?.getCharSequence(it)?.toString() }.distinct().joinToString(" ")
    val ongoingProgress = note.category == Notification.CATEGORY_PROGRESS &&
        note.flags and Notification.FLAG_ONGOING_EVENT != 0
    return when {
        extras == null || isStoreSummary(sbn) || isStoreTerminal(text) -> null
        else -> extras.readTransferProgress()
            ?: storeProgress(note.channelId.orEmpty(), text, channelName)
            ?: if (ongoingProgress) TransferProgress(0, 0, true) else null
    }
}

internal fun isStoreTerminal(text: String): Boolean {
    val status = text.lowercase(Locale.ROOT)
    return TERMINAL_WORDS.any { it in status }
}

internal fun downloadStatusText(sbn: StatusBarNotification): String {
    val extras = sbn.notification.extras ?: return ""
    val fields = listOf(
        Notification.EXTRA_TITLE,
        Notification.EXTRA_TEXT,
        Notification.EXTRA_BIG_TEXT,
        Notification.EXTRA_SUB_TEXT,
    )
    return fields.mapNotNull { extras.getCharSequence(it)?.toString() }.distinct().joinToString(" ")
}

internal fun isInstallingStatus(text: String): Boolean {
    val value = text.lowercase(Locale.ROOT)
    return listOf("installing", "устанавливается", "установка приложения", "встановлення").any { it in value } &&
        !isDownloadFailure(value)
}

internal fun isDownloadFailure(text: String): Boolean {
    val value = text.lowercase(Locale.ROOT)
    return listOf("failed", "cancelled", "canceled", "paused", "ошибка", "отменено", "приостановлено", "на паузе")
        .any { it in value }
}

internal fun downloadEndEvidence(progress: TransferProgress?, sizes: TransferSizes?): Boolean =
    if (progress != null && !progress.indeterminate && progress.maximum > 0) {
        progress.progress == progress.maximum
    } else sizes != null && sizes.done == sizes.total && sizes.total > 0L

internal fun isExplicitDownloadSuccess(text: String): Boolean {
    val status = text.lowercase(Locale.ROOT)
    return listOf("download complete", "downloaded successfully", "загрузка завершена",
        "скачивание завершено", "скачано успешно").any { it in status } &&
        listOf("failed", "error", "cancel", "ошиб", "отмен").none { it in status }
}

internal fun packageArtwork(context: Context, pkg: String, key: String): String? = runCatching {
    val drawable = context.packageManager.getApplicationIcon(pkg)
    val bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, ICON_SIZE, ICON_SIZE)
    drawable.draw(Canvas(bitmap))
    NotificationArtwork.put(key, bitmap)
}.getOrNull()
