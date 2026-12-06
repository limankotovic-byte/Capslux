package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloFusionTest {
    @Test
    fun `seven approved effects without vortex and legacy remains default`() {
        assertEquals(7, HaloFusionEffect.entries.count { it != HaloFusionEffect.LEGACY })
        assertEquals(HaloFusionEffect.LEGACY, HaloEffect().fusionEffect)
        assertEquals(null, HaloConfig().fusionPalette)
        assertFalse(
            HaloEffect(fusionEffect = HaloFusionEffect.PRECISION, colorMotion = HaloColorMotion.STATIC).animates,
        )
        assertTrue(
            HaloEffect(fusionEffect = HaloFusionEffect.PRECISION, colorMotion = HaloColorMotion.CHROMATIC_FLOW)
                .animates,
        )
    }

    @Test
    fun `all handoff curves are bounded and settle exactly`() {
        for (style in HaloFusionTransition.entries) {
            assertEquals(0f, HaloFusionMath.handoff(0f, style))
            assertEquals(1f, HaloFusionMath.handoff(1f, style))
            assertEquals(0f, HaloFusionMath.handoff(Float.NaN, style))
            assertTrue((0..1000).all { HaloFusionMath.handoff(it / 1000f, style) in 0f..1f })
        }
    }

    @Test
    fun `activity indicators respect filters and cap count`() {
        val tasks =
            (1..6).map {
                HaloTask("task" + it, "app" + it, HaloEventKind.DOWNLOAD, HaloStatus.RUNNING, 0.68f)
            }
        val config = HaloConfig(multiActivity = true, apps = mapOf("app1" to HaloAppSettings("app1", enabled = false)))
        assertEquals(4, HaloFusionMath.activityColors(tasks, HaloFlowSnapshot(), config, 0L).size)
        assertEquals(emptyList<Int>(), HaloFusionMath.activityColors(tasks.take(2), HaloFlowSnapshot(), config, 0L))
        assertEquals(
            emptyList<Int>(),
            HaloFusionMath.activityColors(tasks, HaloFlowSnapshot(), config.copy(multiActivity = false), 0L),
        )
    }

    @Test
    fun `color phase is finite and independent of progress`() {
        for (motion in HaloColorMotion.entries) {
            assertTrue(HaloFusionMath.colorRotation(motion, Float.NaN).isFinite())
            assertEquals(0f, HaloFusionMath.colorRotation(motion, 0f), 0.001f)
            assertEquals(0f, HaloFusionMath.colorRotation(motion, 1f), 0.001f)
        }
        assertEquals(244.8f, HaloProgress.sweepDegrees(0.68f), 0.001f)
    }
}
