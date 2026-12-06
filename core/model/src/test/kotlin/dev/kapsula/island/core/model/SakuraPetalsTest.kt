package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SakuraPetalsTest {
    @Test fun `decorative density is bounded by surface and mode`() {
        assertEquals(12, SakuraPetals.backgroundCount(SceneMotion.ECO))
        assertEquals(20, SakuraPetals.backgroundCount(SceneMotion.FULL))
        assertEquals(4, SakuraPetals.surfaceCount(30f, SceneMotion.FULL))
        assertEquals(6, SakuraPetals.surfaceCount(70f, SceneMotion.ECO))
        assertEquals(8, SakuraPetals.surfaceCount(140f, SceneMotion.ECO))
        assertEquals(10, SakuraPetals.surfaceCount(140f, SceneMotion.FULL))
    }

    @Test fun `clock modes and motion stay bounded`() {
        assertEquals(0L, SakuraPetals.interval(SceneMotion.STATIC))
        assertEquals(83L, SakuraPetals.interval(SceneMotion.ECO))
        assertEquals(42L, SakuraPetals.interval(SceneMotion.FULL))
        for (t in 0L..48000L step 83L) {
            for (i in 0..19) {
                val p = SakuraPetals.phase(t, i)
                assertTrue(p in 0f..1f)
                assertTrue(SakuraPetals.x(i, p) in 0f..1f)
                assertTrue(SakuraPetals.fade(p) in 0f..1f)
            }
        }
    }
}
