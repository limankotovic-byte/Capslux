package dev.kapsula.island.service.overlay

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Only the visible expanded card owns touch input. Everything outside this
 * rectangle belongs to the application below the accessibility overlay.
 *
 * This helper intentionally has no Android dependencies so rotation, clipping
 * and empty-card behaviour are covered by plain JVM tests.
 */
internal data class CardTouchBounds(val x: Int, val y: Int, val width: Int, val height: Int)

internal object CardTouchBoundsCalculator {
    fun calculate(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        paddingPx: Float,
        viewportWidth: Int,
        viewportHeight: Int,
    ): CardTouchBounds? {
        val finite = left.isFinite() && top.isFinite() && right.isFinite() &&
            bottom.isFinite() && paddingPx.isFinite()
        val validViewport = viewportWidth > 0 && viewportHeight > 0
        val validRectangle = right > left && bottom > top
        return if (!finite || !validViewport || !validRectangle) {
            null
        } else {
            clippedBounds(left, top, right, bottom, paddingPx, viewportWidth, viewportHeight)
        }
    }

    private fun clippedBounds(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        paddingPx: Float,
        viewportWidth: Int,
        viewportHeight: Int,
    ): CardTouchBounds? {
        val pad = paddingPx.coerceAtLeast(0f)
        val x0 = floor((left - pad).toDouble()).toInt().coerceIn(0, viewportWidth)
        val y0 = floor((top - pad).toDouble()).toInt().coerceIn(0, viewportHeight)
        val x1 = ceil((right + pad).toDouble()).toInt().coerceIn(0, viewportWidth)
        val y1 = ceil((bottom + pad).toDouble()).toInt().coerceIn(0, viewportHeight)
        return if (x1 <= x0 || y1 <= y0) null
            else CardTouchBounds(x0, y0, x1 - x0, y1 - y0)
    }

}
