package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MotionTokensTest {
    @Test
    fun `базовые длительности соответствуют токенам дизайн-системы`() {
        assertEquals(240L, MotionTokens.DURATION_SHORT_MS)
        assertEquals(300L, MotionTokens.DURATION_STANDARD_MS)
        assertEquals(440L, MotionTokens.DURATION_LONG_MS)
    }

    @Test
    fun `скорость 100 процентов не меняет длительность`() {
        assertEquals(300L, MotionTokens.durationForSpeed(300L, 100))
    }

    @Test
    fun `медленная скорость удлиняет, но зажимается в 440 мс (F-04)`() {
        // 300 мс при 50 % = 600 мс → потолок 440.
        assertEquals(440L, MotionTokens.durationForSpeed(300L, 50))
    }

    @Test
    fun `быстрая скорость укорачивает, но зажимается в 240 мс (F-04)`() {
        // 300 мс при 200 % = 150 мс → пол 240.
        assertEquals(240L, MotionTokens.durationForSpeed(300L, 200))
    }

    @Test
    fun `скорость вне диапазона трактуется как граничная`() {
        assertEquals(MotionTokens.durationForSpeed(300L, 50), MotionTokens.durationForSpeed(300L, 10))
        assertEquals(MotionTokens.durationForSpeed(300L, 200), MotionTokens.durationForSpeed(300L, 500))
    }

    @Test
    fun `stagger = база минус фаза2 умножить на 0,8 (04 §3)`() {
        // Узкая фаза: (300 − 300×0,2) × 0,8 = 192.
        assertEquals(192L, MotionTokens.staggerMs(300L, MotionTokens.PHASE_SECOND_NARROW))
        // Широкая фаза: (300 − 300×0,4) × 0,8 = 144.
        assertEquals(144L, MotionTokens.staggerMs(300L, MotionTokens.PHASE_SECOND_WIDE))
        // Широкая фаза на 240 мс: (240 − 96) × 0,8 = 115.
        assertEquals(115L, MotionTokens.staggerMs(240L, MotionTokens.PHASE_SECOND_WIDE))
    }

    @Test
    fun `stagger минимум 1 мс`() {
        assertTrue(MotionTokens.staggerMs(240L) >= 1L)
    }

    @Test
    fun `вторые фазы соответствуют токенам`() {
        assertEquals(0.2f, MotionTokens.PHASE_SECOND_NARROW)
        assertEquals(0.4f, MotionTokens.PHASE_SECOND_WIDE)
    }

    @Test
    fun `alpha второй фазы проявляется только в конце движения`() {
        // Узкая фаза 0.2: контент стартует с progress = 0.8.
        assertEquals(0f, MotionTokens.phaseAlpha(progress = 0.79f, phaseRatio = 0.2f), 1e-3f)
        assertEquals(0.5f, MotionTokens.phaseAlpha(progress = 0.9f, phaseRatio = 0.2f), 0.02f)
        assertEquals(1f, MotionTokens.phaseAlpha(progress = 1f, phaseRatio = 0.2f), 1e-3f)
        // Широкая фаза 0.4: старт с 0.6.
        assertEquals(0f, MotionTokens.phaseAlpha(progress = 0.59f, phaseRatio = 0.4f), 1e-3f)
        assertEquals(1f, MotionTokens.phaseAlpha(progress = 1f, phaseRatio = 0.4f), 1e-3f)
        // Значения зажимаются с обеих сторон.
        assertEquals(0f, MotionTokens.phaseAlpha(progress = -1f, phaseRatio = 0.2f), 1e-3f)
        assertEquals(1f, MotionTokens.phaseAlpha(progress = 2f, phaseRatio = 0.2f), 1e-3f)
    }
}
