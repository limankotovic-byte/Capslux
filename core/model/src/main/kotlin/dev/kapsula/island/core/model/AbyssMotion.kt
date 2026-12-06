package dev.kapsula.island.core.model

import kotlin.math.PI
import kotlin.math.sin

/** Deterministic and bounded; one clock drives the entire deep-sea scene. */
@Suppress("MagicNumber")
object AbyssMotion {
    fun jellyCount(mode: SceneMotion): Int =
        when (mode) {
            SceneMotion.STATIC -> 2
            SceneMotion.ECO -> 2
            SceneMotion.FULL -> 3
        }

    fun planktonCount(mode: SceneMotion): Int =
        when (mode) {
            SceneMotion.STATIC -> 88
            SceneMotion.ECO -> 64
            SceneMotion.FULL -> 160
        }

    /** Small controls get fewer dots than the backdrop; no area-sized allocations. */
    fun surfacePlanktonCount(
        mode: SceneMotion,
        compact: Boolean,
        areaDp: Float,
    ): Int {
        val full = if (compact) 7 else (areaDp / 1050f).toInt().coerceIn(12, 34)
        return if (mode == SceneMotion.ECO) (full / 2).coerceAtLeast(3) else full
    }

    /** A travelling, continuous wave: attached root, increasingly free distal end.
     * Phase is in cycles; u is normalized distance from the bell.
     */
    fun tentacleOffset(
        phase: Float,
        u: Float,
        index: Int,
    ): Float {
        val t = u.coerceIn(0f, 1f)
        if (t == 0f) return 0f
        val angle = phase * 2.0 * PI
        val wave = sin(angle - t * 5.4 + index * .49)
        val current = sin(angle - t * 2.2 + .35)
        return (t * t * (.23 * wave + .12 * current)).toFloat()
    }

    /**
     * Thread-major samples. The current depends on distance, not thread index,
     * so all threads can share that part of the wave without changing its shape.
     */
    fun fillTentacleOffsets(
        phase: Float,
        samples: Int,
        offsets: FloatArray,
    ) {
        require(samples > 1 && offsets.size % samples == 0)
        val angle = phase * 2.0 * PI
        val threads = offsets.size / samples
        for (j in 0 until samples) {
            val t = j / (samples - 1).toFloat()
            if (j == 0) {
                for (i in 0 until threads) offsets[i * samples] = 0f
            } else {
                val current = sin(angle - t * 2.2 + .35)
                for (i in 0 until threads) {
                    val wave = sin(angle - t * 5.4 + i * .49)
                    offsets[i * samples + j] = (t * t * (.23 * wave + .12 * current)).toFloat()
                }
            }
        }
    }

    fun sparkle(phase: Float): Float {
        val p = pulse(phase)
        return .24f + .76f * p * p
    }

    fun phase(
        timeMs: Long,
        index: Int,
        periodMs: Long,
    ): Float {
        require(periodMs > 0)
        val time = ((timeMs % periodMs) + periodMs) % periodMs
        val offset = (index.toLong() * 7919L) % periodMs
        return ((time + offset + periodMs) % periodMs).toFloat() / periodMs
    }

    fun pulse(phase: Float): Float = (.5 + .5 * sin(phase * 2.0 * PI)).toFloat()
}
