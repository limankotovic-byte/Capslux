package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AnimationConfigTest {
    @Test
    fun `retired styles resolve to spring and CRT phases are ordered`() {
        assertEquals(
            listOf(
                MotionStyle.SPRING,
                MotionStyle.ACCENT,
                MotionStyle.CRT,
                MotionStyle.APERTURE,
                MotionStyle.EVENT_HORIZON,
                MotionStyle.MAGIC_LAMP,
                MotionStyle.HEXAGON,
                MotionStyle.PHOENIX,
            ),
            MotionStyle.selectable,
        )
        assertEquals(MotionStyle.SPRING, MotionStyle.CASCADE.effective)
        assertEquals(MotionStyle.SPRING, MotionStyle.LIQUID_FLOW.effective)
        assertEquals(1f, CardMotionProfile.crtFrame(CardMotionProfile.CRT_FRAME_END))
        assertEquals(0f, CardMotionProfile.crtScreen(CardMotionProfile.CRT_LINE_END))
        assertEquals(1f, CardMotionProfile.crtScreen(CardMotionProfile.CRT_SCREEN_END))
        assertEquals(1f, CardMotionProfile.crtContent(1f))
        assertEquals(0f, CardMotionProfile.crtPill(1f))
        for (step in 0..100) {
            val progress = step / 100f
            val header = CardMotionProfile.layer(MotionStyle.SPRING, progress, 0)
            val body = CardMotionProfile.layer(MotionStyle.SPRING, progress, 1)
            val controls = CardMotionProfile.layer(MotionStyle.SPRING, progress, 2)
            org.junit.jupiter.api.Assertions
                .assertTrue(header >= body && body >= controls)
        }
        for (index in 0..2) {
            assertEquals(0f, CardMotionProfile.layer(MotionStyle.SPRING, 0f, index))
            assertEquals(1f, CardMotionProfile.layer(MotionStyle.SPRING, 1f, index))
        }
    }

    @Test
    fun `reset capsule motion preserves blur preference`() {
        val changed =
            AnimationConfig(
                style = MotionStyle.LIQUID_FLOW,
                speedPercent = 62,
                blur = true,
                vibration = true,
            )
        assertEquals(AnimationConfig(blur = true), changed.resetIslandMotion())
    }

    @Test
    fun `CRT has separate opening and closing timing`() {
        val config = AnimationConfig(style = MotionStyle.CRT)
        assertEquals(570L, config.expandDurationMs)
        assertEquals(470L, config.collapseDurationMs)
    }

    @Test
    fun `CRT fronts cover equal arc lengths and meet before screen reveal`() {
        assertEquals(0f, CardMotionProfile.crtHalfSweep(0f))
        assertEquals(0.5f, CardMotionProfile.crtHalfSweep(CardMotionProfile.CRT_FRAME_END))
        assertEquals(0.5f, CardMotionProfile.crtHalfSweep(1f))
        var previous = 0f
        for (step in 0..100) {
            val phase = step / 100f
            val half = CardMotionProfile.crtHalfSweep(phase)
            org.junit.jupiter.api.Assertions
                .assertTrue(half in previous..0.5f)
            if (phase < CardMotionProfile.CRT_FRAME_END) {
                assertEquals(0f, CardMotionProfile.crtLine(phase))
                assertEquals(0f, CardMotionProfile.crtScreen(phase))
            }
            previous = half
        }
        // Reversing phase travels the same two paths back to the origin.
        for (step in 100 downTo 0) {
            val half = CardMotionProfile.crtHalfSweep(step / 100f)
            org.junit.jupiter.api.Assertions
                .assertTrue(half in 0f..previous)
            previous = half
        }
    }

    @Test
    fun `скорость по умолчанию даёт базовую длительность`() {
        val config = AnimationConfig()

        assertEquals(MotionTokens.DURATION_SHORT_MS, config.expandDurationMs)
        assertEquals(MotionTokens.DURATION_SHORT_MS, config.collapseDurationMs)
    }

    @Test
    fun `скорость выше ста процентов ускоряет переход`() {
        val fast = AnimationConfig(speedPercent = 200)

        assertEquals(MotionTokens.DURATION_MIN_MS, fast.expandDurationMs)
    }

    @Test
    fun `скорость ниже ста процентов замедляет переход в пределах нормы`() {
        val slow = AnimationConfig(speedPercent = 50)

        assertEquals(MotionTokens.DURATION_MAX_MS, slow.expandDurationMs)
    }
}
