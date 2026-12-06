package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import dev.kapsula.island.core.model.HaloFusionMath
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader

/**
 * Camera Halo is the island's outer boundary, not a second ring overlaid on a pill.
 *
 * The camera circle and the current animated island surface produce one UNION path.
 * One cyan rail is drawn around that silhouette. The opposite half of the original
 * Halo keeps its live progress/decor, while the growing half becomes the island edge.
 * Nothing allocates bitmaps or offscreen layers on the animation frame.
 */
class HaloMorphPainter {
    private val camera = Path()
    private val island = Path()
    private val joined = Path()
    private val bridge = Path()
    private val cameraBounds = RectF()
    private val bridgeBounds = RectF()
    // Music can animate at 60/90 Hz while the pill stays still. Reuse the
    // boolean-union path until its actual geometric inputs change.
    private val previousBounds = RectF()
    private var previousCenterX = Float.NaN
    private var previousCenterY = Float.NaN
    private var previousLensRadius = Float.NaN
    private var previousCornerRadius = Float.NaN
    private var gradient: LinearGradient? = null
    private val gradientMatrix = Matrix()
    private var gradientSignature: List<Number>? = null
    private val rail = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun draw(
        canvas: Canvas,
        visual: HaloVisual,
        surfaceBounds: RectF,
        cornerRadius: Float,
        growingRight: Boolean?,
        haloPainter: HaloPainter,
        neonOutline: Boolean = false,
        shellVisual: HaloVisual = visual,
    ) {
        if (visual.radiusPx <= 0f || surfaceBounds.isEmpty) return
        // Never create a long bridge across the display for a stale or mismatched anchor.
        val dx = visual.centerX - visual.centerX.coerceIn(surfaceBounds.left, surfaceBounds.right)
        val dy = visual.centerY - visual.centerY.coerceIn(surfaceBounds.top, surfaceBounds.bottom)
        if (dx * dx + dy * dy > visual.radiusPx * visual.radiusPx * MORPH_REACH_FACTOR) {
            haloPainter.draw(canvas, visual)
            return
        }

        // The unobstructed half of the camera continues to animate. The base
        // ring track is replaced by the unified boundary, avoiding double strokes.
        val saved = canvas.save()
        val seam = visual.thicknessPx * CLIP_SEAM_SHARE
        if (growingRight == true) {
            canvas.clipRect(0f, 0f, visual.centerX + seam, canvas.height.toFloat())
        } else if (growingRight == false) {
            canvas.clipRect(visual.centerX - seam, 0f, canvas.width.toFloat(), canvas.height.toFloat())
        }
        if (growingRight != null) haloPainter.draw(
            canvas,
            if (neonOutline) {
                // Hide the independent violet arc/decor that caused a purple
                // wedge at the lens seam. The unified outer rail supplies color.
                visual.copy(
                    trackAlpha = 0f,
                    secondaryColor = visual.primaryColor,
                    middleColor = null,
                    fourthColor = null,
                    activityColors = emptyList(),
                    wavePhase = null,
                    indeterminate = false,
                )
            } else visual.copy(trackAlpha = 0f),
        )
        canvas.restoreToCount(saved)

        buildContour(visual, surfaceBounds, cornerRadius)
        val animatedRim = shellVisual.primaryColor != shellVisual.secondaryColor ||
            shellVisual.middleColor != null || shellVisual.fourthColor != null
        rail.shader = if (animatedRim) rimGradient(shellVisual, surfaceBounds).also { shader ->
            val phase = HaloFusionMath.colorRotation(shellVisual.colorMotion, shellVisual.wavePhase ?: 0f)
            gradientMatrix.setTranslate(
                kotlin.math.sin(phase * kotlin.math.PI / DEGREES_IN_HALF_TURN).toFloat() *
                    surfaceBounds.width() * MORPH_DRIFT_FRACTION,
                0f,
            )
            shader.setLocalMatrix(gradientMatrix)
        } else null
        rail.color = shellVisual.primaryColor
        rail.strokeWidth = visual.thicknessPx + visual.glowPx * GLOW_WIDTH_SHARE
        rail.alpha = (visual.glowAlpha.coerceIn(0f, 1f) * GLOW_ALPHA_SHARE * MAX_ALPHA).toInt()
        if (rail.alpha > 0) canvas.drawPath(joined, rail)
        rail.strokeWidth = visual.thicknessPx
        rail.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * MAX_ALPHA).toInt()
        canvas.drawPath(joined, rail)
        rail.shader = null
    }

    private fun rimGradient(visual: HaloVisual, surface: RectF): LinearGradient {
        val left = minOf(visual.centerX - visual.radiusPx, surface.left)
        val right = maxOf(visual.centerX + visual.radiusPx, surface.right)
        val middle = visual.middleColor ?: blend(visual.primaryColor, visual.secondaryColor, MID_COLOR_FRACTION)
        val fourth = visual.fourthColor
        val key = listOf(left, right, visual.primaryColor, middle, visual.secondaryColor) +
            listOfNotNull(fourth)
        if (key == gradientSignature && gradient != null) return requireNotNull(gradient)
        gradientSignature = key
        return LinearGradient(
            left, 0f, right.coerceAtLeast(left + 1f), 0f,
            if (fourth == null) intArrayOf(visual.primaryColor, middle, visual.secondaryColor)
            else intArrayOf(visual.primaryColor, middle, fourth, visual.secondaryColor),
            if (fourth == null) floatArrayOf(0f, RIM_MIDDLE_STOP, 1f) else null,
            Shader.TileMode.CLAMP,
        ).also { gradient = it }
    }

    /** Union removes the shared seam entirely; there is never a separate island border. */
    private fun buildContour(visual: HaloVisual, surface: RectF, radius: Float) {
        val sameCenter = previousCenterX == visual.centerX && previousCenterY == visual.centerY
        val sameGeometry = previousLensRadius == visual.radiusPx && previousCornerRadius == radius
        if (sameCenter && sameGeometry && previousBounds == surface) return
        previousCenterX = visual.centerX
        previousCenterY = visual.centerY
        previousLensRadius = visual.radiusPx
        previousCornerRadius = radius
        previousBounds.set(surface)
        camera.rewind()
        island.rewind()
        joined.rewind()
        cameraBounds.set(
            visual.centerX - visual.radiusPx,
            visual.centerY - visual.radiusPx,
            visual.centerX + visual.radiusPx,
            visual.centerY + visual.radiusPx,
        )
        camera.addCircle(visual.centerX, visual.centerY, visual.radiusPx, Path.Direction.CW)
        island.addRoundRect(surface, radius.coerceAtLeast(0f), radius.coerceAtLeast(0f), Path.Direction.CW)

        // "Expanded as card" may place the card below the cutout. Join the shapes
        // via a narrow neck so the full card remains connected to its camera.
        if (!RectF.intersects(cameraBounds, surface)) {
            val x = visual.centerX.coerceIn(surface.left, surface.right)
            val halfNeck = visual.radiusPx * NECK_WIDTH_SHARE
            bridgeBounds.set(
                x - halfNeck, minOf(visual.centerY, surface.top),
                x + halfNeck, maxOf(visual.centerY, surface.top),
            )
            bridge.rewind()
            bridge.addRoundRect(bridgeBounds, halfNeck, halfNeck, Path.Direction.CW)
            island.op(island, bridge, Path.Op.UNION)
        }
        if (!joined.op(camera, island, Path.Op.UNION)) {
            // Fail safe: a disconnected or degenerate shape must never crash drawing.
            joined.set(island)
        }
    }

    private companion object {
        const val MAX_ALPHA = 255f
        const val CLIP_SEAM_SHARE = 0.25f
        const val GLOW_WIDTH_SHARE = 0.6f
        const val GLOW_ALPHA_SHARE = 0.36f
        const val NECK_WIDTH_SHARE = 0.62f
        /** Position of the middle stop in a three-color contour. */
        const val RIM_MIDDLE_STOP = 0.52f

        /** Середина хорды, когда средний цвет контура не задан явно. */
        const val MID_COLOR_FRACTION = 0.5f
    }
}

/** Точка входит в морф-контур, пока не вышла за три радиуса. */
private const val MORPH_REACH_FACTOR = 9f
private const val DEGREES_IN_HALF_TURN = 180.0
private const val MORPH_DRIFT_FRACTION = 0.25f
