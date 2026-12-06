package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class HaloCoordinatedTransition { ORBIT, LIQUID_MORPH, LEGACY, RIPPLE, PARTICLES }

/** A rounded contour from the actual camera circle to the current shell bounds. */
object HaloLiquidMorph {
    data class Shape(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val radius: Float,
    )

    fun coverage(
        pill: Float,
        card: Float,
        accessory: Float = 0f,
    ): Float = maxOf(safe(pill), safe(card), safe(accessory))

    /** The shell is the only outline once the handoff has settled. */
    fun shape(
        circle: Shape,
        shell: Shape,
        coverage: Float,
    ): Shape {
        val t = HaloTimeline.smooth((safe(coverage) / GEOMETRY_SETTLE).coerceIn(0f, 1f))
        return when (t) {
            0f -> {
                circle
            }

            1f -> {
                shell
            }

            else -> {
                fun mix(
                    a: Float,
                    b: Float,
                ) = a + (b - a) * t
                // Interpolate the extra space around the actual shell, rather than
                // shrinking the outline into its content while its width is growing.
                val left = minOf(shell.left, mix(circle.left, shell.left))
                val top = minOf(shell.top, mix(circle.top, shell.top))
                val right = maxOf(shell.right, mix(circle.right, shell.right))
                val bottom = maxOf(shell.bottom, mix(circle.bottom, shell.bottom))
                val radius = mix(circle.radius, shell.radius).coerceIn(0f, minOf(right - left, bottom - top) / 2f)
                Shape(left, top, right, bottom, radius)
            }
        }
    }

    fun railAmount(coverage: Float): Float = HaloTimeline.smooth((safe(coverage) / GEOMETRY_SETTLE).coerceIn(0f, 1f))

    private fun safe(value: Float) = if (value.isFinite()) value.coerceIn(0f, 1f) else 1f

    private const val GEOMETRY_SETTLE = 0.55f
}
