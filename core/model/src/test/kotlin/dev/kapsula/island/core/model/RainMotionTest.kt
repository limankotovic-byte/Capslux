package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RainMotionTest {
    @Test fun `storm is faint infrequent and disabled in static and eco`() {
        var peak = 0f
        var lit = 0
        for (t in 0L until 29000L step 10L) {
            assertEquals(0f, RainMotion.stormGlow(t, SceneMotion.STATIC))
            assertEquals(0f, RainMotion.stormGlow(t, SceneMotion.ECO))
            val glow = RainMotion.stormGlow(t, SceneMotion.FULL)
            assertTrue(glow in 0f..0.13f)
            if (glow > 0f) lit++
            peak = maxOf(peak, glow)
        }
        assertTrue(peak > .10f)
        assertTrue(lit < 180)
    }

    @Test fun `drop stays attached then accelerates with continuous travel`() {
        var previous = 0f
        for (i in 0..1000) {
            val p = i / 1000f
            val next = RainMotion.travel(p)
            assertTrue(next >= previous - .00001f)
            assertTrue(next - previous < .01f)
            assertTrue(RainMotion.trail(p) in 0f..1f)
            previous = next
        }
    }

    @Test fun `motion stays bounded and static does not animate`() {
        assertEquals(0, RainMotion.count(SceneMotion.STATIC, 600f, true))
        assertEquals(1, RainMotion.count(SceneMotion.FULL, 30f))
        for (i in 0..10) {
            for (t in 0L..80000L step 97L) {
                val p = RainMotion.phase(t, i)
                assertTrue(RainMotion.travel(p) in 0f..1f)
                assertTrue(RainMotion.opacity(p) in 0f..1f)
                assertTrue(RainMotion.stretch(p) in 1f..1.45f)
            }
        }
        assertEquals(.275f, RainMotion.travel(.6f))
    }
}
