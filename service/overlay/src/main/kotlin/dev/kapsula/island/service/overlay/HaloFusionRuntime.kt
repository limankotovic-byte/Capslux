package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.HaloFusionMath
import dev.kapsula.island.core.render.HaloVisual

/** Preserve phase across speed/effect changes and blend only colors, not measured data. */
internal class HaloFusionRuntime {
    private var lastTime: Long? = null
    private var phase = 0f
    private var previous: HaloVisual? = null
    private var from: Colors? = null
    private var target: Colors? = null
    private var start = 0L

    fun phaseAt(now: Long, period: Int, animate: Boolean): Float {
        val elapsed = (now - (lastTime ?: now)).coerceIn(0L, MAX_STEP_MS)
        lastTime = now
        if (animate) phase = (phase + elapsed.toFloat() / period.coerceAtLeast(1)).mod(1f)
        return phase
    }

    fun blend(next: HaloVisual, now: Long, animate: Boolean): HaloVisual {
        val colors = Colors.of(next)
        if (colors != target) {
            from = previous?.let { Colors.of(it) } ?: colors
            target = colors
            start = now
        }
        val old = from ?: colors
        val f = if (animate) HaloFusionMath.handoff((now - start).toFloat() / HaloFusionMath.COLOR_BLEND_MS, null)
            else 1f
        val result = if (f >= 1f || old == colors) next else next.copy(
            primaryColor = mix(old.first, colors.first, f),
            secondaryColor = mix(old.last, colors.last, f),
            middleColor = mix(old.middle ?: old.first, colors.middle ?: colors.first, f),
            fourthColor = if (old.fourth == null && colors.fourth == null) null
                else mix(old.fourth ?: old.last, colors.fourth ?: colors.last, f),
        )
        previous = result
        return result
    }

    fun blending(now: Long): Boolean = from != target && now - start < HaloFusionMath.COLOR_BLEND_MS

    fun reset() {
        lastTime = null
        phase = 0f
        previous = null
        from = null
        target = null
    }

    private data class Colors(val first: Int, val last: Int, val middle: Int?, val fourth: Int?) {
        companion object {
            fun of(v: HaloVisual) = Colors(v.primaryColor, v.secondaryColor, v.middleColor, v.fourthColor)
        }
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        var result = 0
        for (shift in 0..ALPHA_SHIFT step CHANNEL_BITS) {
            val x = a ushr shift and CHANNEL_MASK
            val y = b ushr shift and CHANNEL_MASK
            result = result or ((x + (y - x) * t).toInt() shl shift)
        }
        return result
    }
}

/** Кадр не должен «прыгать»: смещение фазы ограничено 150 мс. */
private const val MAX_STEP_MS = 150L

/** ARGB-канал: 8 бит на компоненту, альфа в старшем байте. */
private const val CHANNEL_BITS = 8
private const val ALPHA_SHIFT = 24
private const val CHANNEL_MASK = 255
