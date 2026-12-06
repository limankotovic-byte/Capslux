package dev.kapsula.island.core.model

import kotlin.math.sin

/** Analytic wet-glass motion: adhesion, release, acceleration and a fading wake. */
@Suppress("MagicNumber")
object RainMotion {
    fun count(
        mode: SceneMotion,
        heightDp: Float,
        background: Boolean = false,
    ): Int =
        if (mode == SceneMotion.STATIC) {
            0
        } else if (background) {
            if (mode == SceneMotion.FULL) {
                12
            } else {
                6
            }
        } else if (heightDp < 48f) {
            1
        } else if (heightDp < 100f) {
            2
        } else if (mode == SceneMotion.FULL) {
            5
        } else {
            2
        }

    fun phase(
        time: Long,
        index: Int,
    ): Float {
        val duration = 6800L + index % 5 * 1900L
        return ((time.coerceAtLeast(0L) + index * 2417L + 1730L) % duration).toFloat() / duration
    }

    fun travel(p: Float): Float =
        when {
            p < .30f -> .132f * MotionTokens.smoothStep(p / .30f)
            p < .52f -> .132f + .143f * MotionTokens.smoothStep((p - .30f) / .22f)
            p < .64f -> .275f
            else -> .275f + .725f * ((p - .64f) / .36f).let { it * it }
        }.coerceIn(0f, 1f)

    fun opacity(p: Float): Float = minOf(1f, p * 10f, (1f - p) * 8f).coerceIn(0f, 1f)

    fun stretch(p: Float): Float = 1f + if (p > .64f) .45f * ((p - .64f) / .36f).coerceIn(0f, 1f) else 0f

    fun lane(i: Int): Float = .06f + ((i * 37 + 11) % 88) / 100f

    fun drift(
        p: Float,
        index: Int,
    ): Float = sin(p * 8f + index) * .8f + sin(p * 19f + index * 2f) * .25f

    fun trail(p: Float): Float =
        (
            .10f * MotionTokens.smoothStep(p / .30f) + .18f * MotionTokens.smoothStep((p - .30f) / .22f) +
                .72f * MotionTokens.smoothStep((p - .64f) / .36f)
        ).coerceIn(0f, 1f)

    /** A single soft cloud illumination, not repeated flashes. Only full motion. */
    fun stormGlow(
        time: Long,
        mode: SceneMotion,
    ): Float {
        if (mode != SceneMotion.FULL || time < 0L) return 0f
        val cycle = time / 29_000L
        val onset = 18_000L + (cycle % 7L) * 930L
        val age = time % 29_000L - onset
        return if (age !in 0L..1_650L) {
            0f
        } else {
            .13f *
                if (age < 300L) {
                    MotionTokens.smoothStep(age / 300f)
                } else {
                    1f - MotionTokens.smoothStep((age - 300L) / 1350f)
                }
        }
    }
}
