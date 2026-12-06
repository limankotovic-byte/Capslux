package dev.kapsula.island.core.model

/** Pure, reversible phases used by the camera-origin effects. */
@Suppress("MagicNumber")
object CinematicMotion {
    const val SETTLED = 0.90f

    // Reserve both ends of the reversible timeline for the ash to finish burning.
    const val PHOENIX_FRONT_START = 0.18f
    const val PHOENIX_FRONT_END = 0.82f

    fun smooth(value: Float): Float = MotionTokens.smoothStep(value)

    fun range(
        progress: Float,
        start: Float,
        end: Float,
    ): Float = smooth((progress - start) / (end - start))

    fun compact(progress: Float): Float = 1f - range(progress, 0f, 0.28f)

    fun reveal(
        style: MotionStyle,
        progress: Float,
    ): Float =
        when (style.effective) {
            MotionStyle.APERTURE -> range(progress, 0.08f, SETTLED)
            MotionStyle.EVENT_HORIZON -> range(progress, 0.05f, SETTLED)
            MotionStyle.MAGIC_LAMP -> range(progress, 0f, SETTLED)
            MotionStyle.HEXAGON -> range(progress, 0.04f, SETTLED)
            MotionStyle.PHOENIX -> range(progress, PHOENIX_FRONT_START, PHOENIX_FRONT_END)
            else -> range(progress, 0f, SETTLED)
        }

    fun content(
        style: MotionStyle,
        progress: Float,
    ): Float {
        val start =
            when (style.effective) {
                MotionStyle.APERTURE -> 0.36f
                MotionStyle.EVENT_HORIZON -> 0.40f
                MotionStyle.MAGIC_LAMP -> 0.22f
                MotionStyle.HEXAGON -> 0.30f
                MotionStyle.PHOENIX -> return range(progress, 0.02f, 0.20f)
                else -> 0.36f
            }
        return range(progress, start, 0.96f)
    }

    fun accent(progress: Float): Float = range(progress, 0f, 0.14f) * (1f - range(progress, 0.64f, SETTLED))

    /** Near cells assemble first; the same field reverses on collapse. */
    fun hexCell(
        progress: Float,
        distance: Float,
    ): Float {
        val start = 0.04f + distance.coerceIn(0f, 1f) * 0.56f
        return range(progress, start, start + 0.28f)
    }

    /** Curved funnel: near edge stays narrow until the far edge has unfolded. */
    fun lampWing(
        reveal: Float,
        depth: Float,
    ): Float {
        val p = reveal.coerceIn(0f, 1f)
        val d = depth.coerceIn(0f, 1f)
        // The mouth flares early, the narrow throat stays at the lens until late.
        val farWing = range(p, 0.03f, 0.70f)
        val nearWing = range(p, 0.46f, 1f)
        val spread = smooth(d)
        return nearWing + (farWing - nearWing) * spread
    }
}
