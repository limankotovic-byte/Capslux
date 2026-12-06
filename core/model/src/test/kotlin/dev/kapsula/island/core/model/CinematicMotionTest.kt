package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CinematicMotionTest {
    private val styles =
        listOf(MotionStyle.APERTURE, MotionStyle.EVENT_HORIZON, MotionStyle.MAGIC_LAMP, MotionStyle.HEXAGON)

    @Test
    fun `all effects have bounded reversible progress and exact settled endpoints`() {
        for (style in styles) {
            assertTrue(CardMotionProfile.isCinematic(style))
            assertEquals(0f, CinematicMotion.reveal(style, 0f))
            assertEquals(1f, CinematicMotion.reveal(style, 1f))
            assertEquals(0f, CinematicMotion.content(style, 0f))
            assertEquals(1f, CinematicMotion.content(style, 1f))
            var oldReveal = 0f
            var oldContent = 0f
            for (i in 0..1000) {
                val phase = i / 1000f
                val reveal = CinematicMotion.reveal(style, phase)
                val content = CinematicMotion.content(style, phase)
                assertTrue(reveal in oldReveal..1f)
                assertTrue(content in oldContent..1f)
                assertTrue(CinematicMotion.accent(phase) in 0f..1f)
                oldReveal = reveal
                oldContent = content
            }
        }
        assertEquals(1f, CinematicMotion.compact(0f))
        assertEquals(0f, CinematicMotion.compact(1f))
        assertEquals(0f, CinematicMotion.accent(0f))
        assertEquals(0f, CinematicMotion.accent(1f))
    }

    @Test
    fun `hexagons near lens arrive before far cells and finish before normal card`() {
        for (i in 0..1000) {
            val phase = i / 1000f
            assertTrue(CinematicMotion.hexCell(phase, 0f) >= CinematicMotion.hexCell(phase, 1f))
        }
        assertEquals(1f, CinematicMotion.hexCell(CinematicMotion.SETTLED, 1f))
    }

    @Test
    fun `lamp neck is delayed but every section settles to full width`() {
        for (i in 0..1000) {
            val p = i / 1000f
            assertTrue(CinematicMotion.lampWing(p, 0f) <= CinematicMotion.lampWing(p, 1f))
        }
        assertTrue(CinematicMotion.lampWing(0.5f, 0f) < 0.03f)
        assertTrue(CinematicMotion.lampWing(0.5f, 1f) > 0.70f)
        for (i in 0..24) {
            assertEquals(0f, CinematicMotion.lampWing(0f, i / 24f))
            assertEquals(1f, CinematicMotion.lampWing(1f, i / 24f))
        }
    }

    @org.junit.jupiter.api.Test
    fun `phoenix shares the reversible cinematic phase`() {
        val style = MotionStyle.PHOENIX
        org.junit.jupiter.api.Assertions
            .assertTrue(CardMotionProfile.isCinematic(style))
        org.junit.jupiter.api.Assertions
            .assertEquals(760L, CardMotionProfile.duration(style, true))
        org.junit.jupiter.api.Assertions
            .assertEquals(850L, CardMotionProfile.duration(style, false))
        assertEquals(0f, CinematicMotion.reveal(style, CinematicMotion.PHOENIX_FRONT_START))
        assertEquals(1f, CinematicMotion.reveal(style, CinematicMotion.PHOENIX_FRONT_END))
        var previous = 0f
        for (i in 0..100) {
            val reveal = CinematicMotion.reveal(style, i / 100f)
            org.junit.jupiter.api.Assertions
                .assertTrue(reveal in previous..1f)
            previous = reveal
        }
        org.junit.jupiter.api.Assertions
            .assertEquals(1f, previous)
        org.junit.jupiter.api.Assertions
            .assertEquals(1f, CinematicMotion.content(style, 1f))
    }
}
