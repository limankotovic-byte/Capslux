package dev.kapsula.island.service.overlay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CardResizeMotionTest {
    @Test
    fun `spring is finite and settles exactly with a small overshoot`() {
        assertEquals(0f, CardResizeMotion.fraction(0))
        assertEquals(1f, CardResizeMotion.fraction(CardResizeMotion.DURATION_MS))
        val samples = (0L..CardResizeMotion.DURATION_MS).map(CardResizeMotion::fraction)
        assertTrue(samples.all { it in 0f..1.12f })
        assertTrue(samples.any { it > 1f })
    }
}
