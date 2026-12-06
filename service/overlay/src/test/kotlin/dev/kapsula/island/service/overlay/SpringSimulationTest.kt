package dev.kapsula.island.service.overlay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

class SpringSimulationTest {

    @Test
    fun `пружина приходит в цель и успокаивается`() {
        val spring = SpringSimulation()
        spring.reset(0.0)
        spring.setTarget(1.0)

        var settled = false
        repeat(600) {
            settled = spring.advance(1.0 / 60.0)
        }

        assertTrue(settled, "не устаканилась за 10 с модельного времени")
        assertEquals(1.0, spring.value, 1e-2)
        assertTrue(spring.isSettled)
    }

    @Test
    fun `разгон конечен и без NaN`() {
        val spring = SpringSimulation().apply {
            reset(0.0)
            setTarget(1.0)
        }
        var max = 0.0
        repeat(600) {
            spring.advance(1.0 / 60.0)
            max = maxOf(max, spring.value)
        }
        assertTrue(!max.isNaN())
        assertTrue(max <= 1.0 + OVERSHOOT_TOLERANCE, "перелёт слишком большой: $max")
    }

    @Test
    fun `подшаги дают тот же результат что один крупный шаг`() {
        val stepwise = SpringSimulation().apply {
            reset(0.0)
            setTarget(1.0)
        }
        val single = SpringSimulation().apply {
            reset(0.0)
            setTarget(1.0)
        }

        repeat(8) {
            repeat(60) { stepwise.advance(1.0 / 60.0) }
            single.advance(1.0)
        }

        assertTrue(abs(stepwise.value - single.value) < 1e-9)
    }

    @Test
    fun `устаканившаяся пружина не двигается`() {
        val spring = SpringSimulation().apply {
            reset(1.0)
            setTarget(1.0)
        }
        assertTrue(spring.isSettled)
        assertTrue(spring.advance(1.0 / 60.0))
        assertEquals(1.0, spring.value, 1e-9)
    }

    private companion object {
        // Демпфирование 0.9 допускает небольшой перелёт — не более 2 %.
        const val OVERSHOOT_TOLERANCE = 0.02
    }
}
