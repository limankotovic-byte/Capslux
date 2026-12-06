package dev.kapsula.island.service.listener

import java.util.Locale

internal enum class RecordingNotice { NONE, ACTIVE, FINISHED }

/** Recognize only known OEM recorder/SystemUI notifications; never scan the screen. */
internal fun recordingNotification(pkg: String, channel: String, text: String,
    ongoing: Boolean, stopAction: Boolean): RecordingNotice {
    val dedicated = pkg in setOf("com.coloros.screenrecorder", "com.oplus.screenrecorder",
        "com.realme.screenrecorder", "com.heytap.screenrecorder", "com.miui.screenrecorder")
    val shared = pkg in setOf("com.android.systemui", "com.samsung.android.app.smartcapture",
        "com.samsung.android.app.screenrecorder")
    if (!dedicated && !shared) return RecordingNotice.NONE
    val value = text.lowercase(Locale.ROOT)
    val id = channel.lowercase(Locale.ROOT).replace("_", "").replace("-", "").replace(" ", "")
    val recording = listOf("screen recording", "recording screen", "recording your screen",
        "запись экрана", "записывается экран", "запис екрана", "записується екран").any { it in value }
    val recordChannel = "screenrecord" in id
    val stopSignal = dedicated && stopAction
    val activeSignal = recording || recordChannel || stopSignal
    return when {
        !dedicated && !recording && !recordChannel -> RecordingNotice.NONE
        FINISHED_MARKERS.any { it in value } -> RecordingNotice.FINISHED
        ongoing && activeSignal -> RecordingNotice.ACTIVE
        else -> RecordingNotice.NONE
    }
}

private val FINISHED_MARKERS = listOf("saved", "completed", "finished", "сохранена", "сохранено",
    "завершена", "завершено", "збережено", "failed", "ошибка", "cancelled", "отменена")
