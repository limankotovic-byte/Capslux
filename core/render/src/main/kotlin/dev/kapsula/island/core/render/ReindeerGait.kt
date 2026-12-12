package dev.kapsula.island.core.render

import kotlin.math.cos
import kotlin.math.sin

/** One gallop, in quarter cycles. Each pose gives the three bone angles from vertical. */
@Suppress("MagicNumber")
internal object ReindeerGait {
    private const val RAD = .01745329252f
    private val fore = arrayOf(
        floatArrayOf(22f, 64f, 50f),
        floatArrayOf(8f, 39f, 28f),
        floatArrayOf(-14f, 12f, -12f),
        floatArrayOf(-26f, 10f, -37f),
        floatArrayOf(-18f, 43f, -58f),
        floatArrayOf(0f, 67f, -49f),
        floatArrayOf(12f, 73f, -13f),
        floatArrayOf(23f, 71f, 28f),
    )
    private val hind = arrayOf(
        floatArrayOf(8f, -69f, -64f),
        floatArrayOf(20f, -72f, -67f),
        floatArrayOf(39f, -63f, -43f),
        floatArrayOf(53f, -52f, 6f),
        floatArrayOf(61f, -39f, 25f),
        floatArrayOf(55f, -38f, 4f),
        floatArrayOf(31f, -49f, -17f),
        floatArrayOf(14f, -59f, -37f),
    )
    private val foreLengths = floatArrayOf(6.5f, 8f, 7.5f)
    private val hindLengths = floatArrayOf(8f, 8.5f, 8.5f)

    /** Interpolate angles rather than points so the shin never collapses during recovery. */
    fun pose(phase: Float, front: Boolean, joints: FloatArray) {
        val poses = if (front) fore else hind
        val lengths = if (front) foreLengths else hindLengths
        val frame = (phase % 4f) * 2f
        val index = frame.toInt()
        val t = frame - index
        val a = poses[(index + 7) % 8]
        val b = poses[index]
        val c = poses[(index + 1) % 8]
        val d = poses[(index + 2) % 8]
        joints[0] = 0f
        joints[1] = -2f
        for (i in lengths.indices) {
            val velocity = c[i] - a[i]
            val bend = 2f * a[i] - 5f * b[i] + 4f * c[i] - d[i]
            val ease = -a[i] + 3f * b[i] - 3f * c[i] + d[i]
            val angle = (b[i] + .5f * t * (velocity + t * (bend + t * ease))) * RAD
            val j = i * 2
            joints[j + 2] = joints[j] + lengths[i] * sin(angle)
            joints[j + 3] = joints[j + 1] + lengths[i] * cos(angle)
        }
    }
}
