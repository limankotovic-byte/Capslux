package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompanionMotionTest {
    @Test
    fun `liquid drop stays visible long enough to read the pinch and landing`() {
        val duration = CompanionMotion.durationMs(CompanionSeparation.DROP, speedPercent = 100, appearing = true)
        assertEquals(680L, duration)
        assertTrue(duration > CompanionMotion.durationMs(CompanionSeparation.SLIDE, 100, true))
        val opening = CompanionMotion.frame(0f, CompanionSeparation.DROP)
        val pull = CompanionMotion.frame(0.38f, CompanionSeparation.DROP)
        val pinchOff = CompanionMotion.frame(0.80f, CompanionSeparation.DROP)
        val landing = CompanionMotion.frame(0.90f, CompanionSeparation.DROP)
        val complete = CompanionMotion.frame(1f, CompanionSeparation.DROP)
        assertEquals(0f, opening.travel)
        assertEquals(0f, opening.contentAlpha)
        assertTrue(pull.neckAlpha > 0.85f)
        assertTrue(pull.contentAlpha < 0.1f)
        assertEquals(0f, pinchOff.neckAlpha)
        assertTrue(landing.travel > 1f)
        assertEquals(1f, complete.travel)
        assertEquals(1f, complete.scaleX)
        assertEquals(1f, complete.scaleY)
        assertEquals(1f, complete.contentAlpha)
        assertEquals(0f, complete.neckAlpha)
    }

    @Test
    fun `liquid bud starts inside its parent and ends at the configured gap`() {
        val initial = CompanionMotion.frame(0f, CompanionSeparation.DROP)
        val final = CompanionMotion.frame(1f, CompanionSeparation.DROP)
        for (width in listOf(28f, 60f, 100f)) {
            for (gap in listOf(0f, 8f, 30f)) {
                val near = CompanionMotion.liquidNearOffset(32f, width, gap, initial.travel)
                assertTrue(near + width * initial.scaleX < 0f)
                assertEquals(gap, CompanionMotion.liquidNearOffset(32f, width, gap, final.travel), 0.001f)
            }
        }
        assertEquals(0f, CompanionMotion.frame(0.68f, CompanionSeparation.DROP).contentAlpha)
        assertTrue(CompanionMotion.liquidNearOffset(32f, 60f, 30f, 0.78f) < 3f)
    }

    @Test
    fun `other modes do not invent a liquid neck and speed remains bounded`() {
        for (mode in listOf(CompanionSeparation.SLIDE, CompanionSeparation.POP)) {
            assertEquals(0f, CompanionMotion.frame(0.40f, mode).neckAlpha)
        }
        assertEquals(1f, CompanionMotion.frame(0.50f, CompanionSeparation.SLIDE).scaleX)
        assertTrue(CompanionMotion.durationMs(CompanionSeparation.DROP, 200, true) >= 420L)
        assertTrue(CompanionMotion.durationMs(CompanionSeparation.DROP, 50, true) <= 1_300L)
    }

    @Test
    fun `pop grows in place and slide moves at full size without a neck`() {
        val pop = CompanionMotion.frame(0.15f, CompanionSeparation.POP)
        val popBounce = CompanionMotion.frame(0.90f, CompanionSeparation.POP)
        val slide = CompanionMotion.frame(0.15f, CompanionSeparation.SLIDE)
        assertEquals(1f, pop.travel)
        assertTrue(pop.scaleX < 0.5f)
        assertTrue(popBounce.scaleX > 1f)
        assertEquals(1f, slide.scaleX)
        assertTrue(slide.travel < 0.1f)
        assertEquals(0f, slide.neckAlpha)
        assertEquals(CompanionShape.SHARP, CompanionShape.SHARP_BEARD.visibleShape)
    }

    @Test
    fun `exchange fuses before changing content and separates afterward`() {
        assertEquals(0f, CompanionMotion.exchangeFusion(0f))
        assertEquals(1f, CompanionMotion.exchangeFusion(0.40f))
        assertEquals(1f, CompanionMotion.exchangeFusion(0.60f))
        assertEquals(0f, CompanionMotion.exchangeFusion(1f))
        for (i in 0..100) {
            val p = i / 100f
            assertEquals(CompanionMotion.exchangeFusion(p), CompanionMotion.exchangeFusion(1f - p), 0.0001f)
        }
    }

    @Test
    fun `invalid fraction and reverse samples never create nonfinite geometry`() {
        for (fraction in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -2f, 2f)) {
            val frame = CompanionMotion.frame(fraction, CompanionSeparation.DROP)
            assertTrue(frame.travel.isFinite())
            assertTrue(frame.scaleX.isFinite())
            assertTrue(frame.scaleY.isFinite())
            assertTrue(frame.neckAlpha in 0f..1f)
            assertTrue(frame.contentAlpha in 0f..1f)
        }
        val stages = (0..100).map { CompanionMotion.frame(it / 100f, CompanionSeparation.DROP) }
        assertTrue(stages.any { it.neckAlpha > 0.5f })
        assertEquals(0f, stages.last().neckAlpha)
    }

    @Test
    fun `content exchange is synchronized and gently swells without abrupt center jump`() {
        assertEquals(0f, CompanionMotion.exchangeMix(0f))
        assertEquals(0f, CompanionMotion.exchangeMix(0.20f))
        assertEquals(0.5f, CompanionMotion.exchangeMix(0.5f), 0.0001f)
        assertEquals(1f, CompanionMotion.exchangeMix(0.80f))
        assertEquals(1f, CompanionMotion.exchangeMix(1f))
        assertTrue(CompanionMotion.exchangePulse(0.5f) > 0.99f)
        assertEquals(0f, CompanionMotion.exchangePulse(0f))
        assertTrue(CompanionMotion.exchangePulse(1f) < 0.0001f)
        val mix = (0..100).map { CompanionMotion.exchangeMix(it / 100f) }
        assertFalse(mix.zipWithNext().any { (a, z) -> z < a })
    }
}
