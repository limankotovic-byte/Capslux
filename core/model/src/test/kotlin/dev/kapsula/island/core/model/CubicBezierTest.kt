package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CubicBezierTest {
    private val easing = CubicBezier(0.4, 0.0, 0.2, 1.0)

    @Test
    fun `краевые точки совпадают с t`() {
        assertEquals(0.0, easing.transform(0.0), 1e-9)
        assertEquals(1.0, easing.transform(1.0), 1e-9)
        assertEquals(0.0, easing.transform(-5.0), 1e-9)
        assertEquals(1.0, easing.transform(5.0), 1e-9)
    }

    @Test
    fun `кривая монотонна по x`() {
        var previous = easing.transform(0.0)
        val steps = 200
        for (i in 1..steps) {
            val current = easing.transform(i.toDouble() / steps)
            assertTrue(current >= previous - 1e-9, "не монотонна при t=${i / steps}")
            previous = current
        }
    }

    @Test
    fun `кривая standard - быстрый старт, к половине времени почти у цели`() {
        // cubic-bezier(0.4, 0, 0.2, 1): при t=0.5 прогресс ≈0.78 —
        // кривая «быстрый старт, долгая посадка».
        val midpoint = easing.transform(0.5)
        assertTrue(midpoint in 0.7..0.85, "midpoint=$midpoint")
        // При этом на доле времени 0.35 прогресс только половинный.
        val early = easing.transform(0.35)
        assertTrue(early in 0.45..0.55, "early=$early")
    }

    @Test
    fun `кривая с перелётом выходит за 1 и возвращается к 1`() {
        val overshoot = CubicBezier(0.22, 1.02, 0.3, 1.0)
        val peak = (1..999).maxOf { overshoot.transform(it / 1000.0) }
        assertTrue(peak > 1.0, "перелёт не наблюдается: peak=$peak")
        assertEquals(1.0, overshoot.transform(1.0), 1e-9)
    }
}
