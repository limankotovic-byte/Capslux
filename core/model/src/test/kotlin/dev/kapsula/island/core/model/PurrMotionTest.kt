package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PurrMotionTest {
    @Test
    fun `ordered poses never repeat in adjacent rows and preserve the calico position`() {
        val poses = (-100..100).map { PurrMotion.catVariant(it) }
        assertEquals((0..5).toSet(), poses.toSet())
        assertTrue(poses.zipWithNext().all { (first, second) -> first != second })
        assertEquals((0..2).toSet(), poses.map { PurrMotion.perchSlot(it) }.toSet())
        assertEquals(2, PurrMotion.perchSlot(1))
        assertEquals(1, PurrMotion.perchSlot(4))
    }

    @Test
    fun `button paw stamps advance from left to right and loop`() {
        assertEquals(270L, PurrMotion.buttonAge(270L, 0, 0))
        assertEquals(135L, PurrMotion.buttonAge(270L, 1, 0))
        assertEquals(0L, PurrMotion.buttonAge(270L, 2, 0))
        assertEquals(270L, PurrMotion.buttonAge(270L + PurrMotion.BUTTON_CYCLE_MS, 0, 0))
        assertEquals(0f, PurrMotion.buttonOpacity(1050L))
        assertEquals(1f, PurrMotion.buttonOpacity(95L))
    }

    @Test
    fun `prints appear in sequence and fade smoothly before the next loop`() {
        assertEquals(0f, PurrMotion.opacity(0L))
        assertEquals(1f, PurrMotion.opacity(150L))
        assertEquals(0f, PurrMotion.opacity(PurrMotion.LIFE_MS))
        assertTrue(PurrMotion.opacity(800L) > PurrMotion.opacity(1400L))
        assertEquals(PurrMotion.STEP_MS, PurrMotion.age(680L, 1, 0))
        for (i in 0..8) {
            assertEquals(PurrMotion.age(700L, i, 42), PurrMotion.age(700L + PurrMotion.CYCLE_MS, i, 42))
        }
        assertTrue(PurrMotion.count(SceneMotion.ECO, true) < PurrMotion.count(SceneMotion.FULL, true))
    }
}
