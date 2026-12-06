package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.IslandGeometry

/** Базовая часть вокруг камеры неподвижна; область события начинается за её краем. */
internal data class CompactPlacement(
    val left: Float,
    val right: Float,
    val contentLeft: Float,
    val contentRight: Float,
    val glyphRight: Float = contentRight,
    val labelLeft: Float? = null,
) {
    val width: Float get() = right - left
}

internal fun compactPlacement(
    geometry: IslandGeometry,
    contentWidth: Float,
    reveal: Float,
    glyphWidth: Float = contentWidth / 2f,
): CompactPlacement {
    val freeLeft = geometry.capsuleLeft.toFloat()
    val freeRight = (geometry.screenWidthPx - geometry.capsuleRight).toFloat()
    if (geometry.splitsCompactContent) {
        val leftNeed = glyphWidth.coerceIn(0f, contentWidth.coerceAtLeast(0f))
        val rightNeed = (contentWidth - leftNeed).coerceAtLeast(0f)
        // Equal wings, but a long label must not double the entire text budget.
        val wingBudget = minOf(
            MAX_CENTER_WING_DP * geometry.densityPxPerDp,
            growthBudget(geometry, MAX_CENTER_WIDTH_SHARE) / 2f,
        )
        val growth = minOf(maxOf(leftNeed, rightNeed), freeLeft, freeRight, wingBudget) *
            reveal.coerceIn(0f, 1f)
        val left = freeLeft - growth
        val right = geometry.capsuleRight + growth
        return CompactPlacement(left, right, left, right, freeLeft, geometry.capsuleRight.toFloat())
    }
    val requestedLeft = geometry.expandDirection == ExpandDirection.LEFT
    val preferredSpace = if (requestedLeft) freeLeft else freeRight
    val otherSpace = if (requestedLeft) freeRight else freeLeft
    val extra = if (geometry.hasCameraAnchor) contentWidth else (contentWidth - geometry.capsuleWidth).coerceAtLeast(0f)
    val minimumRoom = minOf(extra, IslandTokens.MIN_EVENT_ROOM_DP * geometry.densityPxPerDp)
    val toLeft = if (preferredSpace < minimumRoom && otherSpace > preferredSpace) !requestedLeft else requestedLeft
    val available = if (toLeft) freeLeft else freeRight
    val growthLimit = minOf(available, growthBudget(geometry, MAX_SIDE_WIDTH_SHARE))
    val growth = (minOf(extra, growthLimit) * reveal.coerceAtLeast(0f)).coerceAtMost(growthLimit)
    val left = freeLeft - if (toLeft) growth else 0f
    val right = geometry.capsuleRight + if (toLeft) 0f else growth
    val contentLeft = if (geometry.hasCameraAnchor && !toLeft) geometry.capsuleRight.toFloat() else left
    val contentRight = if (geometry.hasCameraAnchor && toLeft) geometry.capsuleLeft.toFloat() else right
    return CompactPlacement(left, right, contentLeft, contentRight)
}

/** The configured camera shell is never reduced, even on a narrow display. */
private fun growthBudget(geometry: IslandGeometry, widthShare: Float): Float =
    (geometry.screenWidthPx * widthShare - geometry.capsuleWidth).coerceAtLeast(0f)

private const val MAX_CENTER_WING_DP = 76f
private const val MAX_CENTER_WIDTH_SHARE = 0.55f
private const val MAX_SIDE_WIDTH_SHARE = 0.65f
