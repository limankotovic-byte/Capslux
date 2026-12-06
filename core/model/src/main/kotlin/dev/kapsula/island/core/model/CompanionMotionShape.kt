package dev.kapsula.island.core.model

import kotlin.math.PI
import kotlin.math.sin

/**
 * Геометрия перехода второй капсулы: отскок, масштаб, вытягивание, перемычка
 * и проявление содержимого. Вынесено из [CompanionMotion], чтобы каждая часть
 * читалась отдельно от общего кадра.
 */
internal object CompanionMotionShape {
    fun landingBounce(t: Float): Float {
        val late = ((t - TRAVEL_OVERSHOOT_START) / (1f - TRAVEL_OVERSHOOT_START)).coerceIn(0f, 1f)
        return sin(PI.toFloat() * late).coerceAtLeast(0f)
    }

    /** Ход второй капсулы: DROP и POP перелетают цель, SLIDE идёт ровно. */
    fun travel(
        eased: Float,
        bounce: Float,
        separation: CompanionSeparation,
    ): Float =
        when (separation) {
            CompanionSeparation.DROP -> eased + LANDING_OVERSHOOT * bounce
            CompanionSeparation.POP -> 1f
            CompanionSeparation.SLIDE -> eased
        }

    /** Стартовый масштаб: капля рождается маленькой, слайд — в полный размер. */
    fun startScale(separation: CompanionSeparation): Float =
        when (separation) {
            CompanionSeparation.DROP -> DROP_START_SCALE
            CompanionSeparation.POP -> POP_START_SCALE
            CompanionSeparation.SLIDE -> 1f
        }

    /** Вертикальное сжатие есть только у капли: она вытягивается в полёте. */
    fun dropStretch(
        t: Float,
        separation: CompanionSeparation,
    ): Float =
        if (separation == CompanionSeparation.DROP) {
            val stretch = DROP_STRETCH * sin(PI.toFloat() * (t / STRETCH_END).coerceIn(0f, 1f))
            val recoil =
                if (t > STRETCH_END) {
                    RECOIL * sin(PI.toFloat() * ((t - STRETCH_END) / (1f - STRETCH_END)).coerceIn(0f, 1f))
                } else {
                    0f
                }
            stretch - recoil
        } else {
            0f
        }

    /** Перемычка живёт между каплей и родителем и сужается к обоим концам. */
    fun neckAlpha(
        t: Float,
        separation: CompanionSeparation,
    ): Float {
        if (separation != CompanionSeparation.DROP) return 0f
        return when {
            t <= NECK_START || t >= NECK_END -> 0f
            t <= NECK_PEAK -> CompanionMotion.smooth((t - NECK_START) / (NECK_PEAK - NECK_START))
            else -> 1f - CompanionMotion.smooth((t - NECK_PEAK) / (NECK_END - NECK_PEAK))
        }
    }

    /** Содержимое проявляется позже корпуса, и у капли — со своей задержкой. */
    fun contentAlpha(
        t: Float,
        separation: CompanionSeparation,
    ): Float {
        val start = if (separation == CompanionSeparation.DROP) DROP_CONTENT_START else CONTENT_START
        val end = if (separation == CompanionSeparation.DROP) DROP_CONTENT_END else CONTENT_END
        return CompanionMotion.smooth(((t - start) / (end - start)).coerceIn(0f, 1f))
    }

    private const val DROP_START_SCALE = 0.36f
    private const val POP_START_SCALE = 0.24f
    private const val DROP_STRETCH = 0.29f
    private const val RECOIL = 0.075f
    private const val LANDING_OVERSHOOT = 0.065f
    private const val NECK_START = 0f
    private const val NECK_PEAK = 0.34f
    private const val NECK_END = 0.74f
    private const val DROP_CONTENT_START = 0.69f
    private const val DROP_CONTENT_END = 0.90f
    private const val CONTENT_START = 0.49f
    private const val CONTENT_END = 0.86f
    private const val TRAVEL_OVERSHOOT_START = 0.71f
    private const val STRETCH_END = 0.74f
}
