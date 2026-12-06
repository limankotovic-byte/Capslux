package dev.kapsula.island.service.overlay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PillRevealTest {
    @Test
    fun `первый кадр у камеры а полная ширина видна в конце`() {
        val motion = PillReveal()
        motion.move(visible = true, now = 100L, speedPercent = 100)

        assertEquals(0f, motion.fraction)
        assertTrue(motion.tick(180L))
        assertTrue(motion.fraction > 0f && motion.fraction < 1f)
        assertFalse(motion.tick(400L))
        assertEquals(1f, motion.fraction)
    }

    @Test
    fun `companion liquid mode uses the exact preview duration instead of old 300ms spring`() {
        val motion = PillReveal()
        motion.move(
            visible = true,
            now = 0L,
            speedPercent = 100,
            durationMs = 760L,
            linear = true,
        )
        assertTrue(motion.tick(300L))
        assertEquals(300f / 760f, motion.fraction, 0.001f)
        assertTrue(motion.tick(700L))
        assertFalse(motion.tick(760L))
        assertEquals(1f, motion.fraction)
    }

    @Test
    fun `reversing liquid drop half-way preserves position and takes proportional time`() {
        val motion = PillReveal()
        motion.move(visible = true, now = 0L, speedPercent = 100, durationMs = 760L, linear = true)
        motion.tick(380L)
        assertEquals(0.5f, motion.fraction, 0.001f)
        motion.move(visible = false, now = 380L, speedPercent = 100, durationMs = 610L, linear = true)
        assertEquals(0.5f, motion.fraction, 0.001f)
        assertTrue(motion.tick(500L))
        assertTrue(motion.fraction in 0f..0.5f)
        assertFalse(motion.tick(685L))
        assertEquals(0f, motion.fraction)
    }

    @Test
    fun `другое событие во время ухода продолжает движение без скачка`() {
        val motion = PillReveal()
        motion.move(visible = true, now = 0L, speedPercent = 100)
        motion.tick(300L)
        motion.move(visible = false, now = 310L, speedPercent = 100)
        motion.tick(430L)
        val widthAtReversal = motion.fraction
        motion.move(visible = true, now = 430L, speedPercent = 100)

        assertEquals(widthAtReversal, motion.fraction)
        motion.tick(470L)
        assertTrue(motion.fraction > widthAtReversal)
    }
}
