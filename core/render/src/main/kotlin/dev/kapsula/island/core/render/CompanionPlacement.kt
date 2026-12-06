package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.IslandSide

internal object CompanionPlacement {
    fun leftForWidth(
        preferred: IslandSide,
        anchorLeft: Float,
        anchorRight: Float,
        gap: Float,
        width: Float,
        screenWidthPx: Int,
    ): Float {
        val left = anchorLeft - gap - width
        val right = anchorRight + gap
        val first = if (preferred == IslandSide.LEFT) left else right
        val second = if (preferred == IslandSide.LEFT) right else left
        return when {
            fits(first, anchorLeft, anchorRight, width, screenWidthPx) -> first
            fits(second, anchorLeft, anchorRight, width, screenWidthPx) -> second
            else -> Float.NaN
        }
    }

    private fun fits(
        left: Float,
        anchorLeft: Float,
        anchorRight: Float,
        width: Float,
        screenWidthPx: Int,
    ): Boolean {
        if (left < 0f || left + width > screenWidthPx) return false
        return left + width <= anchorLeft + FITS_EPSILON || left >= anchorRight - FITS_EPSILON
    }

    private const val FITS_EPSILON = 0.5f
}
