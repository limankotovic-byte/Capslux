package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CardMotionProfileTest {
    @Test
    fun `shared alpha preserves all selectable effects and retired aliases`() {
        for (style in MotionStyle.entries) {
            for (phase in listOf(MotionTokens.PHASE_SECOND_NARROW, MotionTokens.PHASE_SECOND_WIDE)) {
                for (step in -20..120) {
                    val progress = step / 100f
                    assertEquals(
                        previousAlpha(style, progress, phase),
                        CardMotionProfile.contentAlpha(style, progress, phase),
                    )
                }
            }
        }
    }

    private fun previousAlpha(
        style: MotionStyle,
        progress: Float,
        phase: Float,
    ): Float =
        when (style.effective) {
            MotionStyle.SPRING -> progress.coerceIn(0f, 1f)

            MotionStyle.CRT -> CardMotionProfile.crtContent(progress)

            MotionStyle.APERTURE, MotionStyle.EVENT_HORIZON, MotionStyle.MAGIC_LAMP,
            MotionStyle.HEXAGON, MotionStyle.PHOENIX,
            -> CinematicMotion.content(style, progress)

            else -> MotionTokens.phaseAlpha(progress, phase)
        }

    @Test
    fun `accent retains standard open and close timing at all supported speeds`() {
        for (speed in 50..200) {
            assertEquals(
                MotionTokens.durationForSpeed(MotionTokens.DURATION_STANDARD_MS, speed),
                CardMotionProfile.scaledDuration(MotionStyle.ACCENT, true, speed),
            )
            assertEquals(
                MotionTokens.durationForSpeed(MotionTokens.DURATION_SHORT_MS, speed),
                CardMotionProfile.scaledDuration(MotionStyle.ACCENT, false, speed),
            )
            assertEquals(MotionTokens.EASING_DECELERATE, CardMotionProfile.easing(MotionStyle.ACCENT, true))
            assertEquals(MotionTokens.EASING_STANDARD, CardMotionProfile.easing(MotionStyle.ACCENT, false))
        }
    }
}
