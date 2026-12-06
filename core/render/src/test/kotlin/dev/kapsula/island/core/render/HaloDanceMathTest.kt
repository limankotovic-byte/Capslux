package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.HaloSpectrumStyle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloDanceMathTest {
    @Test
    fun `both styles are bounded and pulse dance has a beat envelope`() {
        for (style in HaloSpectrumStyle.entries) {
            for (frame in 0..100) {
                for (bar in 0 until 48) {
                    assertTrue(HaloDanceMath.amplitude(style, frame / 100f, bar, 48) in 0f..1f)
                }
            }
        }
        val pulse = HaloSpectrumStyle.PULSE_DANCE
        fun mean(phase: Float) = (0 until 48).map { HaloDanceMath.amplitude(pulse, phase, it, 48) }.average()
        assertTrue(mean(0f) > mean(0.25f))
        assertEquals(0f, HaloDanceMath.amplitude(pulse, Float.NaN, 0, 48))
        assertEquals(HaloDanceMath.amplitude(pulse, 0f, 7, 48),
            HaloDanceMath.amplitude(pulse, 1f, 7, 48), 0.0001f)
    }
}
