package dev.kapsula.island.core.model

import kotlin.math.exp
import kotlin.math.sin

/** Analytic snow motion with bounded particle counts and no sensor dependence. */
@Suppress("MagicNumber", "TooManyFunctions")
object WinterMotion {
    const val SHED_MS = 1150L
    const val BANK_CYCLE_MS = 26000L
    const val FLIGHT_CYCLE_MS = 38000L
    const val FLIGHT_MS = 10500L

    fun flakes(
        mode: SceneMotion,
        heightDp: Float,
        background: Boolean = false,
    ): Int =
        if (background) {
            if (mode == SceneMotion.FULL) {
                34
            } else {
                17
            }
        } else if (heightDp < 48f) {
            3
        } else if (heightDp < 100f) {
            4
        } else if (mode == SceneMotion.FULL) {
            12
        } else {
            6
        }

    fun phase(
        time: Long,
        index: Int,
    ): Float {
        val duration =
            when (index % 5) {
                0 -> 3900L + index % 4 * 430L
                1, 2 -> 6900L + index % 7 * 550L
                else -> 11200L + index % 7 * 790L
            }
        return ((time.coerceAtLeast(0L) + index * 2317L) % duration).toFloat() / duration
    }

    fun x(
        index: Int,
        phase: Float,
    ): Float =
        (
            .04f + ((index * 37 + 13) % 92) / 100f +
                (.014f + index % 5 * .009f) * sin(phase * 6.283185f + index)
        ).coerceIn(.01f, .99f)

    fun alpha(phase: Float): Float = minOf(1f, phase * 8f, (1f - phase) * 8f).coerceAtLeast(0f)

    fun twinkle(
        time: Long,
        index: Int,
    ): Float = .35f + .65f * (.5f + .5f * sin((time % 12000L) / 12000f * 6.283185f * (2 + index % 3) + index * 1.7f))

    private fun bankPhase(
        time: Long,
        seed: Int,
    ): Long = (time.coerceAtLeast(0L) + seed * 997L) % BANK_CYCLE_MS

    // Periodic accumulation and a continuous avalanche; touching a bank briefly
    // displaces snow before it settles and slowly replenishes.
    fun bank(
        time: Long,
        lastTouch: Long,
        seed: Int,
        motion: Boolean,
        strength: Float = 1f,
    ): Float {
        if (!motion) return .86f
        val elapsed = bankPhase(time, seed)
        val natural =
            if (elapsed < SHED_MS) {
                1f - .76f * MotionTokens.smoothStep(elapsed.toFloat() / SHED_MS)
            } else {
                .24f + .76f * MotionTokens.smoothStep((elapsed - SHED_MS).toFloat() / (BANK_CYCLE_MS - SHED_MS))
            }
        val age = (time - lastTouch).coerceAtLeast(0L)
        val displacement =
            if (lastTouch < 0L || age >= 11000L) {
                0f
            } else if (age < 330L) {
                MotionTokens.smoothStep(age / 330f)
            } else {
                1f - MotionTokens.smoothStep((age - 330L) / 10670f)
            }
        return (natural - (natural - .24f) * displacement * .85f * strength.coerceIn(0f, 1f))
            .coerceIn(.24f, 1f)
    }

    fun shed(
        time: Long,
        lastTouch: Long,
        seed: Int,
    ): Float? {
        // A touch is a one-shot event, not a repeating timer.
        val elapsed = if (lastTouch >= 0L) (time - lastTouch).coerceAtLeast(0L) else bankPhase(time, seed)
        return if (elapsed in 0L..SHED_MS) elapsed.toFloat() / SHED_MS else null
    }

    fun spin(
        time: Long,
        index: Int,
    ): Float {
        val duration = 4200L + index % 5 * 1100L
        val direction = if (index % 2 == 0) 1f else -1f
        return index * 47f + direction * ((time.coerceAtLeast(0L) % duration).toFloat() / duration * 360f)
    }

    fun flutter(
        time: Long,
        index: Int,
    ): Float {
        val duration = 2300L + index % 4 * 450L
        return .76f + .24f * sin((time.coerceAtLeast(0L) % duration).toFloat() / duration * 6.283185f + index)
    }

    fun flight(time: Long): Float? {
        val elapsed = time.coerceAtLeast(0L) % FLIGHT_CYCLE_MS
        return if (elapsed < FLIGHT_MS) elapsed.toFloat() / FLIGHT_MS else null
    }
}

/** One bounded snowbank per edge. Input adds a drain impulse, not a new animation origin. */
@Suppress("MagicNumber", "ReturnCount")
class WinterBankMotion {
    var remaining = 1f
        private set
    var lastBurst = -1L
        private set
    private var lastFrame = -1L
    private var lastTouch = -1L
    private var drain = 0f

    /** Returns the released mass for a new, independent ballistic shower. */
    fun advance(
        time: Long,
        touch: Long,
        strength: Float,
    ): Float {
        if (time <= 0L) return 0f
        if (lastFrame < 0L || time < lastFrame || time - lastFrame > 2000L) {
            lastFrame = time
            drain = 0f
        }
        val dt = (time - lastFrame).coerceIn(0L, 150L) / 1000f
        lastFrame = time
        remaining =
            (
                remaining + (1f - remaining) * (1f - exp(-dt / 13f)) -
                    drain * dt
            ).coerceIn(.25f, 1f)
        drain *= exp(-dt / .22f)
        if (touch <= lastTouch || touch > time || time - touch > 300L) return 0f
        lastTouch = touch
        val impulse = strength.coerceIn(0f, 1f)
        if (impulse < .12f || remaining < .30f) return 0f
        drain = (drain + impulse * 1.1f).coerceAtMost(2.2f)
        if (lastBurst >= 0L && time - lastBurst < 260L) return 0f
        lastBurst = time
        return impulse * remaining
    }
}
