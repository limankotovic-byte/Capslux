package dev.kapsula.island.core.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Cubic-bezier тайминг-функция (08 §7: easingDecelerate / standard / overshoot).
 * Стандартный решатель: сначала Ньютон, при расходимости — бинарный поиск.
 * Чистая математика без Android-зависимостей, покрыта тестами.
 */
class CubicBezier(
    private val x1: Double,
    private val y1: Double,
    private val x2: Double,
    private val y2: Double,
) {
    fun transform(t: Double): Double =
        when {
            t <= 0.0 -> 0.0
            t >= 1.0 -> 1.0
            else -> evaluateY(solveX(t))
        }

    private fun solveX(t: Double): Double {
        // Ньютон: 8 итераций хватает для монотонного кубика по X (x1, x2 ∈ [0, 1]).
        var x = t
        var iteration = 0
        while (iteration < NEWTON_ITERATIONS) {
            val currentX = sampleX(x, 1.0) - t
            if (abs(currentX) < EPSILON) return x
            val derivative = sampleDerivativeX(x)
            if (abs(derivative) < EPSILON) break
            x -= currentX / derivative
            iteration++
        }
        // Бинарный поиск как страховка.
        var low = 0.0
        var high = 1.0
        x = t
        while (high - low > EPSILON) {
            val currentX = sampleX(x, 1.0)
            if (abs(currentX - t) < EPSILON) break
            if (currentX < t) low = x else high = x
            x = (low + high) / 2.0
        }
        return x
    }

    private fun evaluateY(x: Double): Double = sampleY(x, 1.0)

    // Полином: (1-t)^3·p0 + 3(1-t)^2·t·p1 + 3(1-t)·t^2·p2 + t^3·p3, p0/p3 = 0/1.
    private fun sampleX(
        t: Double,
        start: Double,
    ): Double = sample(t, x1, x2, start)

    private fun sampleY(
        t: Double,
        start: Double,
    ): Double = sample(t, y1, y2, start)

    private fun sample(
        t: Double,
        p1: Double,
        p2: Double,
        p3: Double,
    ): Double {
        val u = 1.0 - t
        return CUBIC * u * u * t * p1 + CUBIC * u * t * t * p2 + t * t * t * p3
    }

    private fun sampleDerivativeX(t: Double): Double {
        val u = 1.0 - t
        return CUBIC * u * u * x1 + SIX * u * t * (x2 - x1) + CUBIC * t * t * (1.0 - x2)
    }

    companion object {
        private const val NEWTON_ITERATIONS = 8
        private const val EPSILON = 1e-6
        private const val CUBIC = 3.0
        private const val SIX = 6.0
    }
}

/**
 * Анимационные токены (08 §7) и формулы фаз (04 §3).
 */
object MotionTokens {
    const val DURATION_SHORT_MS: Long = 240L
    const val DURATION_STANDARD_MS: Long = 300L
    const val DURATION_LONG_MS: Long = 440L

    /** Вторая фаза (контент после контейнера) — доля от базы (04 §3). */
    const val PHASE_SECOND_NARROW: Float = 0.2f
    const val PHASE_SECOND_WIDE: Float = 0.4f

    const val SPEED_MIN_PERCENT: Int = 50
    const val SPEED_MAX_PERCENT: Int = 200

    /** Допустимый диапазон длительности раскрытия (F-04: 240–440 мс). */
    const val DURATION_MIN_MS: Long = 240L
    const val DURATION_MAX_MS: Long = 440L

    /**
     * Альфа второй фазы (контент после контейнера, 04 §3): контент проявляется
     * на последнем [phaseRatio] движения. Чистая функция — тестируется напрямую.
     */
    fun phaseAlpha(
        progress: Float,
        phaseRatio: Float,
    ): Float {
        val start = 1f - phaseRatio
        return smoothStep((progress - start) / phaseRatio)
    }

    fun smoothStep(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (SMOOTHSTEP_C - SMOOTHSTEP_K * t)
    }

    val EASING_DECELERATE = CubicBezier(0.2, 0.0, 0.0, 1.0)
    val EASING_STANDARD = CubicBezier(0.4, 0.0, 0.2, 1.0)
    val EASING_OVERSHOOT = CubicBezier(0.22, 1.02, 0.3, 1.0)
    val EASING_PILL_SPRING = CubicBezier(0.24, 1.25, 0.42, 1.16)
    val EASING_LIQUID_EXPAND = CubicBezier(0.36, 0.05, 0.20, 1.0)
    val EASING_LIQUID_COLLAPSE = CubicBezier(0.42, 0.0, 0.24, 1.0)
    const val LIQUID_OPEN_MS = 420L
    const val LIQUID_CLOSE_MS = 360L
    const val ELASTIC_OPEN_STIFFNESS = 490.0
    const val ELASTIC_CLOSE_STIFFNESS = 410.0
    const val ELASTIC_OPEN_DAMPING = 0.58
    const val ELASTIC_CLOSE_DAMPING = 0.53

    /** Пределы множителя жёсткости по скорости: медленнее — мягче, быстрее — жёстче. */
    const val ELASTIC_SPEED_FACTOR_MIN = 0.35
    const val ELASTIC_SPEED_FACTOR_MAX = 3.5
    const val LIQUID_CONTENT_PHASE = 0.28f

    fun elasticStiffness(
        speedPercent: Int,
        opening: Boolean,
    ): Double {
        val base = if (opening) ELASTIC_OPEN_STIFFNESS else ELASTIC_CLOSE_STIFFNESS
        val factor = speedPercent.coerceIn(SPEED_MIN_PERCENT, SPEED_MAX_PERCENT) / PERCENT_BASE
        return base * (factor * factor).coerceIn(ELASTIC_SPEED_FACTOR_MIN, ELASTIC_SPEED_FACTOR_MAX)
    }

    /** Ступенчатая задержка элементов: (база − фаза2) × 0,8, минимум 1 мс (04 §3). */
    fun staggerMs(
        baseDurationMs: Long,
        phaseSecondRatio: Float = PHASE_SECOND_NARROW,
    ): Long {
        val phaseMs = baseDurationMs * phaseSecondRatio
        return max(1L, ((baseDurationMs - phaseMs) * STAGGER_FACTOR).toLong())
    }

    /**
     * «Скорость» из настроек (50–200 %) делит длительность; результат
     * зажимается в [DURATION_MIN_MS]…[DURATION_MAX_MS] (F-04).
     */
    fun durationForSpeed(
        baseDurationMs: Long,
        speedPercent: Int,
    ): Long {
        val safeSpeed = min(max(speedPercent, SPEED_MIN_PERCENT), SPEED_MAX_PERCENT)
        val scaled = baseDurationMs * PERCENT_BASE / safeSpeed
        return min(max(scaled.toLong(), DURATION_MIN_MS), DURATION_MAX_MS)
    }

    private const val SMOOTHSTEP_C = 3f
    private const val SMOOTHSTEP_K = 2f
    private const val STAGGER_FACTOR = 0.8
    private const val PERCENT_BASE = 100.0
}
