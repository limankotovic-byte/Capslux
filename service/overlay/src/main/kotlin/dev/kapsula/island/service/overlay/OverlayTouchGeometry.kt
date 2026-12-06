package dev.kapsula.island.service.overlay

import android.graphics.RectF
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.render.HaloVisual

internal object OverlayTouchGeometry {
    fun cameraZone(geometry: IslandGeometry, cameraTouchAllowed: Boolean): RectF? {
        if (!cameraTouchAllowed || !geometry.hasCameraAnchor) return null
        val half = maxOf(geometry.cameraDiameterPx / 2f, MIN_CAMERA_TOUCH_RADIUS_DP * geometry.densityPxPerDp)
        val x = geometry.cameraCenterX.toFloat()
        val y = geometry.cameraCenterY.toFloat()
        return RectF(x - half, y - half, x + half, y + half)
    }

    fun idleRegion(pill: RectF, buds: RectF?, haloZone: RectF?, cameraTouchZone: RectF?): RectF =
        RectF(haloZone ?: cameraTouchZone ?: buds ?: pill).apply {
            cameraTouchZone?.let { union(it) }
        }

    fun haloZone(geometry: IslandGeometry, visual: HaloVisual): RectF {
        val pad = visual.thicknessPx / 2f + HALO_TOUCH_PAD_DP * geometry.densityPxPerDp
        return visual.notch?.let { notch ->
            val half = notch.width / 2f + visual.notchInsetPx + pad
            val inset = visual.notchInsetPx + pad
            RectF(
                if (notch.horizontalEdge) notch.edgeX - half else minOf(notch.edgeX, notch.tipX) - inset,
                if (notch.horizontalEdge) minOf(notch.edgeY, notch.tipY) - inset else notch.edgeY - half,
                if (notch.horizontalEdge) notch.edgeX + half else maxOf(notch.edgeX, notch.tipX) + inset,
                if (notch.horizontalEdge) maxOf(notch.edgeY, notch.tipY) + inset else notch.edgeY + half,
            )
        } ?: RectF(
            visual.centerX - visual.radiusPx - pad,
            visual.centerY - visual.radiusPx - pad,
            visual.centerX + visual.radiusPx + pad,
            visual.centerY + visual.radiusPx + pad,
        )
    }

    private const val HALO_TOUCH_PAD_DP = 6f
    private const val MIN_CAMERA_TOUCH_RADIUS_DP = 16f
}
