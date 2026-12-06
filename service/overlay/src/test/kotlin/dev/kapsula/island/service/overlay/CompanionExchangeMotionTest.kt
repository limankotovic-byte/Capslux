package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.CompanionMotion
import dev.kapsula.island.core.render.IslandContent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompanionExchangeMotionTest {
    @Test
    fun `exchange retains both old surfaces until cleared`() {
        val motion = CompanionExchangeMotion()
        val main = IslandContent(title = "main")
        val companion = IslandContent(title = "companion")
        motion.start(main, companion, 100L, 100)
        assertEquals(main, motion.previousMain)
        assertEquals(companion, motion.previousCompanion)
        assertTrue(motion.isAnimating)
        assertEquals(0f, motion.fraction)

        val duration = CompanionMotion.exchangeDurationMs(100).coerceAtLeast(120L)
        assertFalse(motion.tick(100L + duration))
        assertEquals(1f, motion.fraction)
        assertEquals(companion, motion.previousCompanion)
        motion.clear()
        assertNull(motion.previousMain)
        assertNull(motion.previousCompanion)
        assertEquals(0f, motion.fraction)
    }

    @Test
    fun `restarting exchange replaces old surfaces and resets progress`() {
        val motion = CompanionExchangeMotion()
        val first = IslandContent(title = "first")
        val second = IslandContent(title = "second")
        motion.start(first, second, 100L, 100)
        motion.tick(150L)
        motion.start(second, first, 160L, 100)
        assertEquals(second, motion.previousMain)
        assertEquals(first, motion.previousCompanion)
        assertEquals(0f, motion.fraction)
    }
}
