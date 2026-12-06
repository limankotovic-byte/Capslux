package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OngoingClockTest {
    @Test
    fun `stopwatch advances from monotonic provider snapshot`() {
        val clock = OngoingClock(OngoingClockMode.STOPWATCH, 30_000L, 80_000L, running = true)
        assertEquals("00:30", clock.displayAt(80_000L))
        assertEquals("01:20", clock.displayAt(130_000L))
        assertNull(clock.remainingFraction(130_000L))
    }

    @Test
    fun `countdown decreases and stops at zero, never negative`() {
        val clock = OngoingClock(OngoingClockMode.COUNTDOWN, 521_000L, 12_000L, running = true)
        assertEquals("08:41", clock.displayAt(12_000L))
        assertEquals("08:40", clock.displayAt(13_000L))
        assertEquals("00:00", clock.displayAt(900_000L))
        assertNull(clock.remainingFraction(13_000L))
    }

    @Test
    fun `paused clock remains fixed and unknown time stays unavailable`() {
        val paused = OngoingClock(OngoingClockMode.STOPWATCH, 10_000L, 5_000L, running = false)
        assertEquals("00:10", paused.displayAt(105_000L))
        val unknown = OngoingClock(OngoingClockMode.COUNTDOWN, null, 5_000L, running = false)
        assertEquals("--:--", unknown.displayAt(999_000L))
    }

    @Test
    fun `total duration is only calculated if provider publishes an actual total`() {
        val clock =
            OngoingClock(
                OngoingClockMode.COUNTDOWN,
                30_000L,
                0L,
                running = true,
                totalDurationMs = 60_000L,
            )
        assertEquals(0.5f, clock.remainingFraction(0L))
        assertEquals(0f, clock.remainingFraction(65_000L))
    }

    @Test
    fun `source display can contain localized times but not an invented duration`() {
        assertEquals(521_000L, OngoingClockText.parse("Таймер: 08:41"))
        assertEquals(3_723_000L, OngoingClockText.parse("01:02:03"))
        assertNull(OngoingClockText.parse("Timer paused"))
        assertNull(OngoingClockText.parse("00:79"))
    }

    @Test
    fun `OEM clocks and explicit countdown are detected without classifying navigation or random notifications`() {
        assertEquals(
            OngoingClockMode.COUNTDOWN,
            OngoingClassifier.clockMode("com.coloros.alarmclock", "alarm", "Таймер", "08:41"),
        )
        assertEquals(
            OngoingClockMode.STOPWATCH,
            OngoingClassifier.clockMode("com.google.android.deskclock", null, "Секундомер", "12:30"),
        )
        assertEquals(
            OngoingClockMode.COUNTDOWN,
            OngoingClassifier.clockMode("org.example", "alarm", "", "", true, true),
        )
        assertNull(OngoingClassifier.clockMode("org.example", null, "8:41", "Some unrelated alert"))
        assertEquals(
            OngoingKind.TIMER,
            OngoingClassifier.classify("com.coloros.alarmclock", "alarm", "Таймер", "08:41"),
        )
        assertEquals(OngoingKind.OTHER, OngoingClassifier.classify("org.example", null, "08:41"))
        assertEquals(OngoingKind.NAVIGATION, OngoingClassifier.classify("com.google.android.apps.maps", "navigation"))
    }
}
