package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloOrbitHandoffTest {
    @Test
    fun `idle ring and occupied camera have exclusive endpoints`() {
        assertEquals(1f, HaloOrbitHandoff.visibleFraction(0f, 0f))
        assertEquals(0f, HaloOrbitHandoff.visibleFraction(1f, 0f))
        assertEquals(0f, HaloOrbitHandoff.visibleFraction(0f, 1f))
        assertEquals(0f, HaloOrbitHandoff.visibleFraction(0.4f, 0f))
    }

    @Test
    fun `reversal follows the same visual fraction and never jumps`() {
        val samples = (0..40).map { HaloOrbitHandoff.visibleFraction(it / 100f, 0f) }
        assertTrue(samples.zipWithNext().all { (a, b) -> a >= b })
        assertEquals(0.5f, HaloOrbitHandoff.visibleFraction(0.2f, 0f), 0.001f)
        assertEquals(samples[20], HaloOrbitHandoff.visibleFraction(0f, 0.2f))
        assertEquals(samples[20], HaloOrbitHandoff.visibleFraction(0.1f, 0.2f))
    }

    @Test
    fun `invalid or out of range geometry cannot expose a second contour`() {
        assertEquals(0f, HaloOrbitHandoff.visibleFraction(Float.NaN, 0f))
        assertEquals(0f, HaloOrbitHandoff.visibleFraction(0f, Float.POSITIVE_INFINITY))
        assertEquals(1f, HaloOrbitHandoff.visibleFraction(-1f, -1f))
    }
}
