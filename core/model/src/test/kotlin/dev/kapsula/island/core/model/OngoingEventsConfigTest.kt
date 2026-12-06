package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OngoingEventsConfigTest {
    @Test
    fun `OEM clock channel identifies running stopwatch without title`() {
        assertEquals(
            OngoingClockMode.STOPWATCH,
            OngoingClassifier.clockMode(
                "com.coloros.alarmclock",
                "service",
                "00:12",
                "",
                channelId = "stopwatch_notification",
            ),
        )
        assertEquals(
            OngoingClockMode.COUNTDOWN,
            OngoingClassifier.clockMode(
                "com.oplus.alarmclock",
                "service",
                "03:21",
                "",
                channelId = "timer_notification",
            ),
        )
        assertEquals(
            null,
            OngoingClassifier.clockMode(
                "unrelated.app",
                "service",
                "00:12",
                "",
                channelId = "stopwatch_notification",
            ),
        )
    }

    @Test
    fun `OEM chronometer without a localized title retains the clock mode`() {
        assertEquals(
            OngoingClockMode.STOPWATCH,
            OngoingClassifier.clockMode("com.coloros.alarmclock", null, "", "", isChronometer = true),
        )
        assertEquals(
            OngoingClockMode.COUNTDOWN,
            OngoingClassifier.clockMode("com.oplus.alarmclock", null, "", "", isChronometer = true, countsDown = true),
        )
        assertEquals(null, OngoingClassifier.clockMode("com.coloros.alarmclock", "alarm", "", "", isChronometer = true))
        assertEquals(null, OngoingClassifier.clockMode("unknown", null, "", "", isChronometer = true))
    }

    @Test
    fun `live notifications are opt-in by type and unrelated services remain off`() {
        val config = OngoingEventsConfig()
        assertTrue(config.allows(OngoingKind.NAVIGATION))
        assertTrue(config.allows(OngoingKind.CALL))
        assertTrue(config.allows(OngoingKind.TIMER))
        assertFalse(config.allows(OngoingKind.OTHER))
        assertFalse(config.copy(enabled = false).allows(OngoingKind.CALL))
        assertTrue(config.copy(other = true).allows(OngoingKind.OTHER))
    }

    @Test
    fun `known navigator packages are classified without reading notification contents`() {
        assertEquals(OngoingKind.NAVIGATION, OngoingClassifier.classify("com.google.android.apps.maps", null))
        assertEquals(OngoingKind.NAVIGATION, OngoingClassifier.classify("com.waze", "service"))
        assertEquals(OngoingKind.CALL, OngoingClassifier.classify("any", "call"))
        assertEquals(OngoingKind.TIMER, OngoingClassifier.classify("any", "stopwatch"))
        assertEquals(OngoingKind.OTHER, OngoingClassifier.classify("any", "service"))
    }

    @Test
    fun `default companion separation is drop and is independent of live events`() {
        assertEquals(CompanionSeparation.DROP, CompanionConfig().separation)
        assertEquals(OngoingEventsConfig(), KapsulaSettings().ongoing)
    }
}
