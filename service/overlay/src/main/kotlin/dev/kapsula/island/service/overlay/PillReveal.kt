package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.MotionTokens
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.sin

/** Появление события и уход обратно к камере. Независимо от раскрытия карточки. */
internal class PillReveal {
    var fraction: Float = 0f
        private set

    private var from = 0f
    private var target = 0f
    private var startedAt = 0L
    private var duration = 0L
    private var spring = false
    private var linearTimeline = false

    val isAnimating: Boolean get() = fraction != target

    /** Куда движется доля: true — показывается, false — уходит. */
    val targetVisible: Boolean get() = target > 0f

    fun move(
        visible: Boolean,
        now: Long,
        speedPercent: Int,
        bounce: Boolean = false,
        durationMs: Long? = null,
        linear: Boolean = false,
    ) {
        val next = if (visible) 1f else 0f
        if (next == target) return
        tick(now)
        from = fraction
        target = next
        spring = bounce || !visible
        linearTimeline = linear
        startedAt = now
        val base = if (visible) MotionTokens.DURATION_STANDARD_MS else COLLAPSE_SPRING_MS
        duration = if (durationMs != null) {
            // A mid-flight reversal preserves the current position and runs
            // only the remaining fraction of the liquid-split timeline.
            (durationMs * abs(target - from)).toLong().coerceAtLeast(MIN_REVERSE_MS)
        } else {
            MotionTokens.durationForSpeed(base, speedPercent)
        }
    }

    fun tick(now: Long): Boolean {
        if (!isAnimating) return false
        val t = ((now - startedAt).toDouble() / duration).coerceIn(0.0, 1.0)
        val easing = when {
            linearTimeline -> null
            target <= from -> null // bounded damped spring below, never underflows geometry
            spring -> MotionTokens.EASING_PILL_SPRING
            else -> MotionTokens.EASING_DECELERATE
        }
        val eased = when {
            linearTimeline -> t
            target <= from -> collapseSpring(t)
            else -> easing?.transform(t) ?: t
        }
        fraction = if (t >= 1.0) target else
            (from + (target - from) * eased).toFloat().coerceIn(0f, 1f)
        return isAnimating
    }

    fun snap(visible: Boolean) {
        target = if (visible) 1f else 0f
        fraction = target
    }

    fun clear() = snap(visible = false)

    /** A gentle two-stage recoil without a negative scale or an early zero snap. */
    private fun collapseSpring(t: Double): Double {
        val eased = MotionTokens.EASING_STANDARD.transform(t)
        val wobble = COLLAPSE_RECOIL * sin(PI * t) * sin(2.0 * PI * t)
        return (eased + wobble).coerceIn(0.0, 1.0)
    }

    private companion object {
        const val COLLAPSE_RECOIL = 0.065
        const val COLLAPSE_SPRING_MS = 380L
        const val MIN_REVERSE_MS = 120L
    }
}
