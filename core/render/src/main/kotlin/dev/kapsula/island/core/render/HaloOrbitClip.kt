package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF

/** Shared angular mask for runtime and settings preview. Caller owns canvas save/restore. */
class HaloOrbitClip {
    private val path = Path()
    private val bounds = RectF()

    fun apply(canvas: Canvas, visual: HaloVisual, fraction: Float) {
        if (fraction >= 1f) return
        if (fraction <= 0f || !fraction.isFinite()) {
            canvas.clipRect(0f, 0f, 0f, 0f)
            return
        }
        val extent = maxOf(canvas.width, canvas.height) * 2f
        bounds.set(visual.centerX - extent, visual.centerY - extent,
            visual.centerX + extent, visual.centerY + extent)
        path.rewind()
        path.moveTo(visual.centerX, visual.centerY)
        path.arcTo(bounds, ARC_START_DEGREES, FULL_TURN_DEGREES * fraction * if (visual.clockwise) 1f else -1f, false)
        path.close()
        canvas.clipPath(path)
    }

    fun fade(visual: HaloVisual, fraction: Float): HaloVisual =
        if (fraction >= 1f) visual else visual.copy(
            arcAlpha = visual.arcAlpha * fraction,
            glowAlpha = visual.glowAlpha * fraction,
            trackAlpha = visual.trackAlpha * fraction,
        )

    private companion object {
        /** Дуга стартует с «12 часов» и описывает полный оборот. */
        const val ARC_START_DEGREES = -90f
        const val FULL_TURN_DEGREES = 360f
    }
}
