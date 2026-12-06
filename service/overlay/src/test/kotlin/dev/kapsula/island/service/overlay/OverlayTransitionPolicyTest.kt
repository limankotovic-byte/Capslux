package dev.kapsula.island.service.overlay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OverlayTransitionPolicyTest {
    @Test
    fun `label swap is bounded and settles at the original duration`() {
        val motion = LabelSwapMotion()
        assertFalse(motion.isActive)
        assertFalse(motion.start("", "20", 100L))
        assertFalse(motion.start("20", "20", 100L))
        assertTrue(motion.start("20", "21", 100L))
        assertEquals("20", motion.previousLabel)
        assertEquals(0f, motion.fraction(100L))
        assertEquals(0.5f, motion.fraction(185L))
        assertEquals(1f, motion.fraction(270L))
        assertEquals(1f, motion.fraction(400L))
        motion.clear()
        assertNull(motion.previousLabel)
        assertFalse(motion.isActive)
    }

    @Test
    fun `label replacement restarts the transition`() {
        val motion = LabelSwapMotion()
        motion.start("20", "21", 100L)
        motion.start("21", "22", 140L)
        assertEquals("21", motion.previousLabel)
        assertEquals(0f, motion.fraction(140L))
    }

    @Test
    fun `halo sleeps when no deadline remains`() {
        val never = Long.MAX_VALUE
        assertEquals(never, HaloWakePolicy.nextWake(100L, never, never, 50L, 100L, false))
    }

    @Test
    fun `halo wakes for earliest future boundary`() {
        assertEquals(150L, HaloWakePolicy.nextWake(100L, 600L, 500L, 150L, 300L, false))
        assertEquals(120L, HaloWakePolicy.nextWake(100L, 600L, 120L, 150L, 300L, false))
    }

    @Test
    fun `multi activity retains one second refresh`() {
        val never = Long.MAX_VALUE
        assertEquals(1_100L, HaloWakePolicy.nextWake(100L, never, never, never, never, true))
        assertEquals(500L, HaloWakePolicy.nextWake(100L, 500L, never, never, never, true))
    }
}
