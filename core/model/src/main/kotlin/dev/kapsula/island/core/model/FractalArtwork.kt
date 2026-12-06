package dev.kapsula.island.core.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/** Immutable finite approximation of a recursively scaled logarithmic spiral. */
@Suppress("MagicNumber")
object FractalArtwork {
    private const val STEPS = 120
    private const val PHI = 1.618033988749895
    private val growth = ln(PHI) / (PI / 2.0)
    private val sweep = 4.0 * PI

    data class Curve(
        val points: List<StudioPoint>,
        val colorIndex: Int,
    )

    /** Curves are authored in isotropic unit space, not stretched to card dimensions. */
    val curves: List<Curve> by lazy {
        buildList {
            repeat(9) { arm ->
                add(spiral(0f, 0f, 1f, arm * 2.0 * PI / 9, arm % 3))
            }
            add(spiral(0f, 0f, 1f, .33, 3))
            // Smaller copies along the outer arms make the recursion visible.
            repeat(3) { child ->
                val angle = child * 2.0 * PI / 3 + .46
                val x = (.64 * cos(angle)).toFloat()
                val y = (.64 * sin(angle)).toFloat()
                repeat(5) { arm ->
                    add(spiral(x, y, .28f, angle + arm * 2.0 * PI / 5, arm % 3))
                }
                add(spiral(x, y, .28f, angle + .22, 3))
            }
        }
    }

    private fun spiral(
        cx: Float,
        cy: Float,
        scale: Float,
        rotation: Double,
        color: Int,
    ): Curve =
        Curve(
            List(STEPS + 1) { index ->
                val t = sweep * index / STEPS
                val radius = scale * exp(growth * (t - sweep))
                StudioPoint(
                    cx + (radius * cos(t + rotation)).toFloat(),
                    cy + (radius * sin(t + rotation)).toFloat(),
                )
            },
            color,
        )
}
