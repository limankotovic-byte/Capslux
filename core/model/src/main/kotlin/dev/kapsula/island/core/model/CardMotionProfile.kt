package dev.kapsula.island.core.model

/** Shared motion timing for overlay and preview; retired styles resolve to the new spring. */
@Suppress("MagicNumber", "TooManyFunctions") // Тайминги, слои и CRT-фазы одной анимации держим вместе.
object CardMotionProfile {
    private val crtTiming = CubicBezier(0.0, 0.0, 1.0, 1.0)
    const val CRT_OPEN_MS = 570L
    const val CRT_CLOSE_MS = 470L
    const val CRT_FRAME_END = 0.32f
    const val CRT_LINE_END = 0.44f
    const val CRT_SCREEN_END = 0.80f

    fun duration(
        style: MotionStyle,
        opening: Boolean,
    ): Long =
        when (style.effective) {
            MotionStyle.CRT -> {
                openClose(CRT_OPEN_MS, CRT_CLOSE_MS, opening)
            }

            MotionStyle.APERTURE -> {
                openClose(480L, 420L, opening)
            }

            MotionStyle.EVENT_HORIZON -> {
                openClose(520L, 460L, opening)
            }

            MotionStyle.MAGIC_LAMP -> {
                openClose(450L, 420L, opening)
            }

            MotionStyle.HEXAGON -> {
                openClose(500L, 440L, opening)
            }

            MotionStyle.PHOENIX -> {
                openClose(760L, 850L, opening)
            }

            MotionStyle.ACCENT -> {
                openClose(
                    MotionTokens.DURATION_STANDARD_MS,
                    MotionTokens.DURATION_SHORT_MS,
                    opening,
                )
            }

            else -> {
                MotionTokens.DURATION_SHORT_MS
            }
        }

    private fun openClose(
        open: Long,
        close: Long,
        opening: Boolean,
    ): Long = if (opening) open else close

    fun scaledDuration(
        style: MotionStyle,
        opening: Boolean,
        speed: Int,
    ): Long {
        val base = duration(style, opening)
        return if (isExtended(style)) {
            (base * 100L / speed.coerceIn(MotionTokens.SPEED_MIN_PERCENT, MotionTokens.SPEED_MAX_PERCENT))
                .coerceIn(280L, 1200L)
        } else {
            MotionTokens.durationForSpeed(base, speed)
        }
    }

    fun easing(
        style: MotionStyle,
        opening: Boolean,
    ): CubicBezier =
        if (isExtended(style)) {
            crtTiming
        } else if (opening) {
            MotionTokens.EASING_DECELERATE
        } else {
            MotionTokens.EASING_STANDARD
        }

    fun isCinematic(style: MotionStyle): Boolean =
        when (style.effective) {
            MotionStyle.APERTURE,
            MotionStyle.EVENT_HORIZON,
            MotionStyle.MAGIC_LAMP,
            MotionStyle.HEXAGON,
            MotionStyle.PHOENIX,
            -> true

            else -> false
        }

    fun isExtended(style: MotionStyle): Boolean = style.effective == MotionStyle.CRT || isCinematic(style)

    fun staged(style: MotionStyle): Boolean = style.effective == MotionStyle.SPRING

    fun contentAlpha(
        style: MotionStyle,
        progress: Float,
        phaseRatio: Float,
    ): Float =
        when (style.effective) {
            MotionStyle.SPRING -> {
                progress.coerceIn(0f, 1f)
            }

            MotionStyle.CRT -> {
                crtContent(progress)
            }

            else -> {
                if (isCinematic(style)) {
                    CinematicMotion.content(style, progress)
                } else {
                    MotionTokens.phaseAlpha(progress, phaseRatio)
                }
            }
        }

    /** Cascade follows the elastic geometry; the controls finish last and leave first. */
    fun layer(
        style: MotionStyle,
        progress: Float,
        index: Int,
    ): Float {
        val start = if (staged(style)) 0.43f + index.coerceIn(0, 2) * 0.17f else 0.60f
        return MotionTokens.smoothStep((progress - start) / (1f - start))
    }

    fun crtFrame(progress: Float): Float = MotionTokens.smoothStep(progress / CRT_FRAME_END)

    /** Each front covers exactly half the contour, independent of the camera position. */
    fun crtHalfSweep(progress: Float): Float = crtFrame(progress) / 2f

    fun crtLine(progress: Float): Float =
        MotionTokens.smoothStep((progress - CRT_FRAME_END) / (CRT_LINE_END - CRT_FRAME_END))

    fun crtScreen(progress: Float): Float =
        MotionTokens.smoothStep((progress - CRT_LINE_END) / (CRT_SCREEN_END - CRT_LINE_END))

    fun crtContent(progress: Float): Float = MotionTokens.smoothStep((progress - 0.57f) / 0.37f)

    fun crtPill(progress: Float): Float = 1f - MotionTokens.smoothStep(progress / 0.21f)
}
