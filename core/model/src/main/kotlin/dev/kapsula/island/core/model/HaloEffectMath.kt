package dev.kapsula.island.core.model

import kotlin.math.PI
import kotlin.math.cos

/**
 * Чистая математика декора кольца (ТЗ §4). Декор меняет только яркость, ширину следа
 * и положение бликов — **никогда** длину измеренной дуги, поэтому все функции живут
 * без Android и проверяются unit-тестом.
 */
object HaloEffectMath {
    /** Полный круг в радианах: из него считается «дыхание». */
    private const val FULL_TURN = 2.0 * PI

    /** Мягкое «дыхание» 0...1 без рывков: минимум в начале цикла, максимум в середине. */
    fun breathing(phase: Float): Float = (HALF - HALF * cos(FULL_TURN * phase.mod(1f))).toFloat()

    /**
     * Двойной удар сердца 0...1: два коротких импульса за цикл, остальное время — покой.
     * Такой профиль не похож на «дыхание» и читается как живой пульс.
     */
    fun heartbeat(phase: Float): Float {
        val p = phase.mod(1f)
        return when {
            p < FIRST_BEAT_UP -> smooth(p / FIRST_BEAT_UP)
            p < FIRST_BEAT_DOWN -> smooth(1f - (p - FIRST_BEAT_UP) / (FIRST_BEAT_DOWN - FIRST_BEAT_UP))
            p < SECOND_BEAT_UP -> smooth((p - FIRST_BEAT_DOWN) / (SECOND_BEAT_UP - FIRST_BEAT_DOWN))
            p < SECOND_BEAT_DOWN -> smooth(1f - (p - SECOND_BEAT_UP) / (SECOND_BEAT_DOWN - SECOND_BEAT_UP))
            else -> 0f
        }
    }

    /** Сколько равномерных бликов (точек или сегментов) рисует вид эффекта. */
    fun marks(kind: HaloEffectKind): Int =
        when (kind) {
            HaloEffectKind.COMET_ORBIT -> COMET_MARKS
            HaloEffectKind.ORBITING_DOTS -> ORBIT_DOTS
            HaloEffectKind.SEGMENTED_FLOW -> FLOW_SEGMENTS
            else -> 0
        }

    /** Крутятся ли блики вдоль кольца. */
    fun rotates(kind: HaloEffectKind): Boolean =
        when (kind) {
            HaloEffectKind.COMET_ORBIT, HaloEffectKind.ORBITING_DOTS, HaloEffectKind.SEGMENTED_FLOW -> true
            else -> false
        }

    /** Во сколько раз эффект усиливает внешнее свечение. */
    fun glowScale(kind: HaloEffectKind): Float =
        when (kind) {
            HaloEffectKind.NEON_BLOOM -> NEON_GLOW_SCALE
            HaloEffectKind.SOFT_PULSE -> SOFT_GLOW_SCALE
            else -> 1f
        }

    /** Модуляция яркости и ширины дуги 0...1 для «дышащих» эффектов; иначе `null`. */
    fun pulse(
        kind: HaloEffectKind,
        phase: Float,
    ): Float? =
        when (kind) {
            HaloEffectKind.BREATHING -> breathing(phase)
            HaloEffectKind.HEARTBEAT -> heartbeat(phase)
            HaloEffectKind.SOFT_PULSE -> softPulse(phase)
            else -> null
        }

    /** Мягкий однородный пульс: медленнее дыхания и без полной потери яркости. */
    private fun softPulse(phase: Float): Float =
        SOFT_PULSE_FLOOR + (1f - SOFT_PULSE_FLOOR) * breathing(phase / SOFT_PULSE_PERIOD)

    /** Сглаживание 0...1 для границ удара сердца. */
    private fun smooth(value: Float): Float {
        val clamped = value.coerceIn(0f, 1f)
        return clamped * clamped * (SMOOTH_CUBIC - SMOOTH_QUADRATIC * clamped)
    }

    private const val COMET_MARKS = 1
    private const val ORBIT_DOTS = 3
    private const val FLOW_SEGMENTS = 8
    private const val HALF = 0.5f
    private const val SOFT_PULSE_PERIOD = 2f
    private const val FIRST_BEAT_UP = 0.10f
    private const val FIRST_BEAT_DOWN = 0.20f
    private const val SECOND_BEAT_UP = 0.28f
    private const val SECOND_BEAT_DOWN = 0.40f
    private const val NEON_GLOW_SCALE = 1.8f
    private const val SOFT_GLOW_SCALE = 1.2f
    private const val SOFT_PULSE_FLOOR = 0.45f
    private const val SMOOTH_CUBIC = 3f
    private const val SMOOTH_QUADRATIC = 2f
}
