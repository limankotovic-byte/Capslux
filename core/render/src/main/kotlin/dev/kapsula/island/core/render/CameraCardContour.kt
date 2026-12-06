package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.IslandGeometry
import kotlin.math.hypot

/**
 * Keep the physical lens inside the same rounded rectangle used by Canvas,
 * content clipping and Android compositor blur. A corner is not allowed to
 * cut through the lens just because the card is taller than the compact pill.
 */
internal object CameraCardContour {
    fun applies(geometry: IslandGeometry): Boolean =
        geometry.hasCameraAnchor && !geometry.expandedAsCard && !geometry.waterdrop

    fun clearance(geometry: IslandGeometry, fraction: Float = 1f): Float {
        val diameter = geometry.cameraDiameterPx.takeIf { it > 0 }?.toFloat()
            ?: minOf(geometry.capsuleWidth, geometry.capsuleHeight) * FALLBACK_DIAMETER_FRACTION
        val edgeRoom = minOf(
            geometry.cameraCenterX,
            geometry.screenWidthPx - geometry.cameraCenterX,
            geometry.cameraCenterY,
            geometry.screenHeightPx - geometry.cameraCenterY,
        ).coerceAtLeast(0).toFloat()
        val wanted = diameter / 2f + RIM_CLEARANCE_DP * geometry.densityPxPerDp * fraction.coerceIn(0f, 1f)
        return minOf(wanted, edgeRoom)
    }

    /**
     * Largest requested uniform radius that contains the protected circle.
     * Distances to the nearest vertical and horizontal edges are sufficient:
     * the closest rounded corner is the only corner that can cut the lens.
     * Keeping a uniform radius preserves exact native blur alignment.
     */
    fun safeRadius(requested: Float, horizontalRoom: Float, verticalRoom: Float, clearance: Float): Float {
        val radius = requested.coerceAtLeast(0f)
        val protected = clearance.coerceIn(0f, minOf(horizontalRoom, verticalRoom).coerceAtLeast(0f))
        if (fits(radius, horizontalRoom, verticalRoom, protected)) return radius
        var low = 0f
        var high = radius
        repeat(SEARCH_STEPS) {
            val middle = (low + high) / 2f
            if (fits(middle, horizontalRoom, verticalRoom, protected)) low = middle else high = middle
        }
        return low
    }

    private fun fits(radius: Float, horizontalRoom: Float, verticalRoom: Float, clearance: Float): Boolean {
        val room = minOf(horizontalRoom, verticalRoom)
        // Outside the corner square the nearest boundary is a straight edge.
        return when {
            room < clearance -> false
            horizontalRoom >= radius || verticalRoom >= radius -> true
            else -> hypot(radius - horizontalRoom, radius - verticalRoom) + clearance <= radius
        }
    }

    private const val FALLBACK_DIAMETER_FRACTION = 0.78f
    // Includes the half-width of the widest themed rim glow and a small gap.
    private const val RIM_CLEARANCE_DP = 5f
    private const val SEARCH_STEPS = 16
}
