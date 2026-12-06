package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

class WinterMotionTest {
    @Test fun `snow falls and grows within bounded ranges`() {
        for (t in 0L..80000L step 83L) {
            for (i in 0..27) {
                val p = WinterMotion.phase(t, i)
                assertTrue(p in 0f..1f)
                assertTrue(WinterMotion.x(i, p) in 0f..1f)
                assertTrue(WinterMotion.alpha(p) in 0f..1f)
                assertTrue(WinterMotion.bank(t, -1L, i, true) in .24f..1f)
            }
        }
        assertEquals(.86f, WinterMotion.bank(0L, -1L, 0, false))
        assertTrue(WinterMotion.bank(1000L, 1000L, 0, true) < WinterMotion.bank(24000L, 1000L, 0, true))
        assertNotNull(WinterMotion.shed(1100L, 1000L, 0))
        assertNull(WinterMotion.shed(3000L, 1000L, 0))
        assertNull(WinterMotion.flight(20000L))
        assertTrue(WinterMotion.flakes(SceneMotion.FULL, 30f) <= 3)
    }

    @Test fun `banks ease continuously and touch snow does not repeat`() {
        val cycle = WinterMotion.BANK_CYCLE_MS
        val before = WinterMotion.bank(cycle - 1L, -1L, 0, true)
        val after = WinterMotion.bank(cycle, -1L, 0, true)
        assertTrue(kotlin.math.abs(before - after) < .01f)
        val touch = 18000L
        val natural = WinterMotion.bank(touch + 330L, -1L, 0, true)
        val displaced = WinterMotion.bank(touch + 330L, touch, 0, true)
        assertTrue(displaced < natural)
        assertEquals(natural, WinterMotion.bank(touch + 330L, touch, 0, true, 0f))
        assertNull(WinterMotion.shed(touch + cycle, touch, 0))
        assertNotNull(WinterMotion.shed(cycle + 100L, -1L, 0))
        for (i in 0..33) {
            for (time in 0L..15000L step 83L) {
                assertTrue(WinterMotion.flutter(time, i) in .5f..1.001f)
                assertTrue(WinterMotion.spin(time, i).isFinite())
            }
        }
    }

    @Test
    fun `successive touches do not reset bank mass or restart the burst`() {
        val state = WinterBankMotion()
        assertTrue(state.advance(1000L, 1000L, 1f) > 0f)
        state.advance(1080L, 1000L, 1f)
        val mass = state.remaining
        assertTrue(mass < 1f)
        assertEquals(0f, state.advance(1080L, 1080L, 1f))
        assertEquals(mass, state.remaining)
        assertEquals(1000L, state.lastBurst)
        for (time in 1100L..2000L step 25L) {
            val before = state.remaining
            state.advance(time, time, 1f)
            assertTrue(abs(before - state.remaining) < .10f)
            assertTrue(state.remaining in .25f..1f)
        }
        val depleted = state.remaining
        for (time in 2025L..16000L step 25L) state.advance(time, 2000L, 1f)
        assertTrue(state.remaining > depleted)
    }
}
