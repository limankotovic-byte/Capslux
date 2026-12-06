package dev.kapsula.island.core.model

import kotlin.math.PI
import kotlin.math.sin

/**
 * One timeline for the real overlay AND the Compose settings preview.
 *
 * [progress] is linear time (0..1), not an already-eased spring value.
 * The bridge pinches off before landing; the icon fades in after the drop
 * separates so it never floats over the parent capsule.
 */
data class CompanionMotionFrame(
    val travel: Float,
    val scaleX: Float,
    val scaleY: Float,
    val shellAlpha: Float,
    val contentAlpha: Float,
    val neckAlpha: Float,
)

@Suppress("MagicNumber")
object CompanionMotion {
    private const val DROP_VERTICAL_COMPENSATION = 0.62f
    private const val DROP_START_SCALE = 0.36f
    private const val EXCHANGE_MS = 820L
    private const val EXCHANGE_FADE_START = 0.40f
    private const val EXCHANGE_FADE_END = 0.60f
    private const val DROP_SHOW_MS = 680L
    private const val DROP_HIDE_MS = 520L
    private const val POP_SHOW_MS = 460L
    private const val POP_HIDE_MS = 300L
    private const val SLIDE_SHOW_MS = 540L
    private const val SLIDE_HIDE_MS = 450L
    private const val NORMAL_SPEED = 100L
    private const val FASTEST_MS = 420L
    private const val SLOWEST_MS = 1_300L

    private const val SEED_INSET_SHARE = 0.10f
    private const val SHELL_END = 0.17f
    private const val PINCH_TRAVEL = 0.78f
    private const val PINCH_GAP_SHARE = 0.08f

    fun durationMs(
        separation: CompanionSeparation,
        speedPercent: Int,
        appearing: Boolean,
    ): Long {
        val base =
            when (separation) {
                CompanionSeparation.DROP -> if (appearing) DROP_SHOW_MS else DROP_HIDE_MS
                CompanionSeparation.POP -> if (appearing) POP_SHOW_MS else POP_HIDE_MS
                CompanionSeparation.SLIDE -> if (appearing) SLIDE_SHOW_MS else SLIDE_HIDE_MS
            }
        val speed = speedPercent.coerceIn(MotionTokens.SPEED_MIN_PERCENT, MotionTokens.SPEED_MAX_PERCENT)
        val floor = if (separation == CompanionSeparation.POP) 240L else FASTEST_MS
        return (base * NORMAL_SPEED / speed).coerceIn(floor, SLOWEST_MS)
    }

    fun exchangeDurationMs(speedPercent: Int): Long {
        val speed = speedPercent.coerceIn(MotionTokens.SPEED_MIN_PERCENT, MotionTokens.SPEED_MAX_PERCENT)
        return (EXCHANGE_MS * NORMAL_SPEED / speed).coerceIn(FASTEST_MS, SLOWEST_MS)
    }

    /** Both labels morph on the same clock, with no sudden midpoint swap. */
    fun exchangeMix(progress: Float): Float {
        val t = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        return smooth(((t - EXCHANGE_FADE_START) / (EXCHANGE_FADE_END - EXCHANGE_FADE_START)).coerceIn(0f, 1f))
    }

    /** One soft elastic swell at the midpoint, zero movement at both ends. */
    fun exchangePulse(progress: Float): Float {
        val t = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        return sin(PI.toFloat() * t).coerceAtLeast(0f)
    }

    /** 0 = two shells, 1 = fully fused, held while the payloads change. */
    fun exchangeFusion(progress: Float): Float {
        val t = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        return if (t < 0.5f) smooth(t / 0.38f) else smooth((1f - t) / 0.38f)
    }

    fun frame(
        progress: Float,
        separation: CompanionSeparation,
    ): CompanionMotionFrame {
        val t = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        val eased = smooth(t)
        val bounce = CompanionMotionShape.landingBounce(t)
        val base = CompanionMotionShape.startScale(separation)
        val scale =
            base + (1f - base) * eased +
                if (separation == CompanionSeparation.POP) 0.20f * bounce else 0f
        val stretch = CompanionMotionShape.dropStretch(t, separation)
        return CompanionMotionFrame(
            travel = CompanionMotionShape.travel(eased, bounce, separation),
            scaleX = scale * (1f + stretch),
            scaleY = scale * (1f - stretch * DROP_VERTICAL_COMPENSATION),
            shellAlpha = smooth((t / SHELL_END).coerceIn(0f, 1f)),
            contentAlpha = CompanionMotionShape.contentAlpha(t, separation),
            neckAlpha = CompanionMotionShape.neckAlpha(t, separation),
        )
    }

    /** Signed distance from the parent's edge to the near side of the bud.
     * At zero it is entirely inside the parent; at rest it is exactly the configured gap.
     */
    fun liquidNearOffset(
        parentHeight: Float,
        targetWidth: Float,
        gap: Float,
        travel: Float,
    ): Float {
        val seedInset = targetWidth * DROP_START_SCALE + parentHeight * SEED_INSET_SHARE
        // Reach the pinch point before the drop flies toward the configured gap.
        val pinch = minOf(gap, parentHeight * PINCH_GAP_SHARE)
        return if (travel <= PINCH_TRAVEL) {
            -seedInset + (seedInset + pinch) * (travel / PINCH_TRAVEL).coerceAtLeast(0f)
        } else {
            pinch + (gap - pinch) * ((travel - PINCH_TRAVEL) / (1f - PINCH_TRAVEL))
        }
    }

    internal fun smooth(value: Float): Float = MotionTokens.smoothStep(value)
}
