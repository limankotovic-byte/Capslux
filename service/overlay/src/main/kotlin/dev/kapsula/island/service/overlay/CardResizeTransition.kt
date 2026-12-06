package dev.kapsula.island.service.overlay

import android.graphics.RectF

internal class CardResizeTransition {
    private var origin: RectF? = null
    private var startedAt = 0L

    val isActive: Boolean get() = origin != null

    fun start(from: RectF, now: Long) {
        origin = from
        startedAt = now
    }

    fun clear() {
        origin = null
    }

    fun retire(now: Long) {
        if (isActive && now - startedAt >= CardResizeMotion.DURATION_MS) clear()
    }

    fun bounds(now: Long, to: RectF?, screenHeightPx: Int?): RectF? {
        val from = origin
        if (from == null || to == null || screenHeightPx == null) return null
        val fraction = CardResizeMotion.fraction(now - startedAt)
        fun mix(a: Float, b: Float) = a + (b - a) * fraction
        val top = mix(from.top, to.top).coerceAtLeast(0f)
        val floor = top + 1f
        val ceiling = screenHeightPx.toFloat().coerceAtLeast(floor)
        val bottom = mix(from.bottom, to.bottom).coerceIn(floor, ceiling)
        return RectF(to.left, top, to.right, bottom)
    }
}
