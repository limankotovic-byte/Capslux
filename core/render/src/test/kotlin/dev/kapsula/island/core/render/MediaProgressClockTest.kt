package dev.kapsula.island.core.render

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MediaProgressClockTest {
    @Test
    fun `progress advances at actual speed and is bounded by duration`() {
        assertEquals(31_500L, MediaProgressClock.positionMs(30_000L, 180_000L, 1f, 1_500L))
        assertEquals(33_000L, MediaProgressClock.positionMs(30_000L, 180_000L, 2f, 1_500L))
        assertEquals(180_000L, MediaProgressClock.positionMs(179_500L, 180_000L, 1f, 2_000L))
        assertEquals(0L, MediaProgressClock.positionMs(-50L, 180_000L, 1f, 0L))
    }

    @Test
    fun `paused invalid and negative clocks never fabricate playback`() {
        assertEquals(30_000L, MediaProgressClock.positionMs(30_000L, 180_000L, 0f, 10_000L))
        assertEquals(30_000L, MediaProgressClock.positionMs(30_000L, 180_000L, Float.NaN, 10_000L))
        assertEquals(30_000L, MediaProgressClock.positionMs(30_000L, 180_000L, -1f, 10_000L))
        assertEquals(30_000L, MediaProgressClock.positionMs(30_000L, 180_000L, 1f, -10_000L))
        assertEquals(0L, MediaProgressClock.positionMs(30_000L, 0L, 1f, 10_000L))
    }
}
