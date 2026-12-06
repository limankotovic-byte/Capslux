package dev.kapsula.island.service.overlay

import kotlin.math.cos
import kotlin.math.exp

/** A finite damped spring, with exact final value so the surface and hit layout converge. */
internal object CardResizeMotion {
    const val DURATION_MS = 420L

    fun fraction(elapsedMs: Long): Float = when {
        elapsedMs <= 0L -> 0f
        elapsedMs >= DURATION_MS -> 1f
        else -> spring(elapsedMs.toDouble() / DURATION_MS)
    }

    /** Демпфированная пружина: перелёт ограничен, финальное значение точное. */
    private fun spring(t: Double): Float =
        (1.0 - exp(-DAMPING * t) * cos(FREQUENCY * t)).toFloat().coerceIn(0f, MAX_OVERSHOOT)
}

/** Демпфированная пружина: скорость затухания, частота и допустимый перелёт. */
private const val DAMPING = 6.4
private const val FREQUENCY = 10.0
private const val MAX_OVERSHOOT = 1.12f
