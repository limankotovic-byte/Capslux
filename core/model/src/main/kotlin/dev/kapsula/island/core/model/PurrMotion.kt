package dev.kapsula.island.core.model

import kotlin.math.PI
import kotlin.math.sin

/** Prints are stamped at fixed positions, not translated as a moving sticker. */
@Suppress("MagicNumber")
object PurrMotion {
    const val STEP_MS = 340L
    const val LIFE_MS = 2500L
    const val CYCLE_MS = 5600L
    const val BUTTON_STEP_MS = 135L
    const val BUTTON_CYCLE_MS = 2400L

    fun age(
        time: Long,
        index: Int,
        seed: Int,
    ): Long = Math.floorMod(time + (seed.toLong() and 0x7fffffffL) % CYCLE_MS - index * STEP_MS, CYCLE_MS)

    /** Button steps are closer together than the full-card trail. */
    fun buttonAge(
        time: Long,
        index: Int,
        seed: Int,
    ): Long =
        Math.floorMod(
            time + (seed.toLong() and 0x7fffffffL) % BUTTON_CYCLE_MS - index * BUTTON_STEP_MS,
            BUTTON_CYCLE_MS,
        )

    fun buttonOpacity(age: Long): Float =
        when {
            age < 0L || age >= 1050L -> 0f
            age < 95L -> MotionTokens.smoothStep(age / 95f)
            age < 270L -> 1f
            else -> 1f - MotionTokens.smoothStep((age - 270L) / 780f)
        }

    fun opacity(age: Long): Float =
        when {
            age < 0L || age >= LIFE_MS -> 0f
            age < 150L -> MotionTokens.smoothStep(age / 150f)
            age < 680L -> 1f
            else -> 1f - MotionTokens.smoothStep((age - 680L) / (LIFE_MS - 680L).toFloat())
        }

    fun glow(age: Long): Float =
        if (age in 0L until LIFE_MS) {
            val pulse = .48f + .32f * sin(age / 360.0).toFloat()
            opacity(age) * pulse
        } else {
            0f
        }

    fun breathe(time: Long): Float = sin(Math.floorMod(time, 4600L) / 4600.0 * 2.0 * PI).toFloat()

    /** Ordered six-pose cycle. Adjacent rows never use the same sprite, even at wraparound. */
    fun catVariant(index: Int): Int =
        when (Math.floorMod(index, 6)) {
            0 -> 0

            // black peeker
            1 -> 1

            // calico with hanging tail
            2 -> 5

            // seated tabby, both paws hanging
            3 -> 3

            // ginger sleeping
            4 -> 4

            // stretching calico
            else -> 2 // white sleeping
        }

    /** A pose owns its contact position. The hanging-tail calico is always on the right. */
    fun perchSlot(variant: Int): Int =
        when (variant) {
            1, 2 -> 2
            4, 5 -> 1
            else -> 0
        }

    fun count(
        mode: SceneMotion,
        backdrop: Boolean,
    ): Int =
        when (mode) {
            SceneMotion.STATIC -> if (backdrop) 30 else 7
            SceneMotion.ECO -> if (backdrop) 20 else 6
            SceneMotion.FULL -> if (backdrop) 40 else 10
        }
}
