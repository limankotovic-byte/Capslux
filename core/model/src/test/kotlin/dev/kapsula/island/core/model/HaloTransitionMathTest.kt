package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloTransitionMathTest {
    @Test
    fun `transition decoration has no idle or settled frame`() {
        assertEquals(0f, HaloTransitionMath.envelope(0f), 0.0001f)
        assertEquals(0f, HaloTransitionMath.envelope(1f), 0.0001f)
        assertEquals(1f, HaloTransitionMath.envelope(0.5f), 0.0001f)
    }

    @Test
    fun `particle positions are bounded and reversible`() {
        for (index in 0 until 12) {
            val samples = (0..100).map { HaloTransitionMath.particleTravel(it / 100f, index, 12) }
            assertEquals(0f, samples.first())
            assertEquals(1f, samples.last())
            assertTrue(samples.zipWithNext().all { (a, b) -> a <= b })
            assertTrue(samples.all { it in 0f..1f })
        }
    }
}
