package dev.kapsula.island.core.ui.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@Suppress("MagicNumber")
class MagneticNavigationTest {
    @Test
    fun `tab centers and midpoint remain fixed`() {
        for (index in 0..3) {
            assertEquals(index.toFloat(), magneticTabPosition(index.toFloat()), .0001f)
        }
        assertEquals(.5f, magneticTabPosition(.5f), .0001f)
    }

    @Test
    fun `drag is attracted to nearer tab without discontinuities`() {
        assertTrue(magneticTabPosition(.25f) < .25f)
        assertTrue(magneticTabPosition(.75f) > .75f)
        var previous = magneticTabPosition(0f)
        for (step in 1..300) {
            val current = magneticTabPosition(step / 100f)
            assertTrue(current > previous)
            assertTrue(current - previous < .02f)
            previous = current
        }
    }
}
