package dev.kapsula.island.core.model

import kotlin.math.sin

/**
 * Shared deterministic motion. Each seed wraps at the edge, not across the text.
 *
 * Числа — это фазовая арифметика чистой аналитики, а не настраиваемые параметры.
 */
@Suppress("MagicNumber")
object SakuraPetals {
    const val CYCLE_MS = 24000L

    fun interval(mode: SceneMotion): Long =
        when (mode) {
            SceneMotion.STATIC -> 0L
            SceneMotion.ECO -> 83L
            SceneMotion.FULL -> 42L
        }

    fun backgroundCount(mode: SceneMotion): Int =
        when (mode) {
            SceneMotion.STATIC -> 12
            SceneMotion.ECO -> 12
            SceneMotion.FULL -> 20
        }

    fun surfaceCount(
        heightDp: Float,
        mode: SceneMotion,
    ): Int =
        when {
            heightDp < 48f -> 4
            heightDp < 100f -> 6
            else -> if (mode == SceneMotion.FULL) 10 else 8
        }

    fun phase(
        timeMs: Long,
        index: Int,
    ): Float {
        val cycle = 10500L + (index % 5) * 2400L
        return ((timeMs.coerceAtLeast(0L) + index * 3137L) % cycle).toFloat() / cycle
    }

    fun x(
        index: Int,
        phase: Float,
    ): Float = .12f + ((index * 37 + 19) % 78) / 100f + .07f * sin(phase * 6.283185f + index)

    fun y(phase: Float): Float = -.10f + 1.20f * phase

    fun angle(
        index: Int,
        phase: Float,
    ): Float = index * 49f + phase * 145f

    fun fade(phase: Float): Float = minOf(1f, phase * 9f, (1f - phase) * 9f).coerceAtLeast(0f)
}
