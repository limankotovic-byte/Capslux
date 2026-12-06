package dev.kapsula.island.core.model

/** A bounded, deterministic thermal animation; no wall-clock dependence or random allocations. */
@Suppress("MagicNumber")
object MoltenMotion {
    fun emberCount(mode: SceneMotion): Int =
        when (mode) {
            SceneMotion.STATIC -> 0
            SceneMotion.ECO -> 7
            SceneMotion.FULL -> 18
        }

    fun phase(
        timeMs: Long,
        index: Int,
        periodMs: Long,
    ): Float {
        require(periodMs > 0)
        val offset = (index.toLong() * 1327L) % periodMs
        return (((timeMs % periodMs + periodMs) % periodMs + offset) % periodMs).toFloat() / periodMs
    }

    fun heat(phase: Float): Float = (0.5 + 0.5 * kotlin.math.sin(phase * 2.0 * kotlin.math.PI)).toFloat()
}
