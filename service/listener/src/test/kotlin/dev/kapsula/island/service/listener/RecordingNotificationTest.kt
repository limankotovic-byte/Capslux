package dev.kapsula.island.service.listener

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RecordingNotificationTest {
    @Test
    fun `recording notifications are transient edges and not ordinary screenshots`() {
        assertEquals(
            RecordingNotice.ACTIVE,
            recordingNotification("com.oplus.screenrecorder", "record", "Запись экрана", true, true),
        )
        assertEquals(
            RecordingNotice.ACTIVE,
            recordingNotification("com.android.systemui", "screen_record", "", true, false),
        )
        assertEquals(
            RecordingNotice.FINISHED,
            recordingNotification(
                "com.samsung.android.app.smartcapture", "screen_record", "Запись экрана сохранена", false, false,
            ),
        )
        assertEquals(
            RecordingNotice.NONE,
            recordingNotification(
                "com.samsung.android.app.smartcapture", "screenshots", "Screenshot saved", false, false,
            ),
        )
        assertEquals(
            RecordingNotice.NONE,
            recordingNotification("other.app", "screen_record", "Screen recording", true, true),
        )
    }
}
