package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.CardMotionProfile
import dev.kapsula.island.core.model.IslandGeometry
import kotlin.math.sin

/** No bitmap capture, shader animation or fullscreen flash: all effects are bounded by the card. */
@Suppress("MagicNumber", "LongParameterList")
internal class CrtCardPainter {
    private val perimeter = Path()
    private val notchContour = WaterdropContour()
    private val segment = Path()
    private val clip = Path()
    private val measure = PathMeasure()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val position = FloatArray(2)
    private val head = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(canvas: Canvas, bounds: RectF, radius: Float, geometry: IslandGeometry,
        style: IslandRenderStyle, phase: Float, line: Float, aperture: Float) {
        val density = geometry.densityPxPerDp
        val tone = style.toneColors(NeonTone.VIOLET)
        val startX = if (geometry.hasCameraAnchor) geometry.cameraCenterX.toFloat()
            .coerceIn(bounds.left + radius, bounds.right - radius) else bounds.centerX()
        val notch = geometry.notch?.takeUnless { geometry.expandedAsCard }
        if (notch == null) trace(bounds, radius, startX, geometry.isCameraBelowMiddle)
        else notchContour.shell(perimeter, bounds, radius, notch)
        drawFrame(canvas, bounds, style, phase, density)
        if (line > 0f && aperture < 1f) {
            val saved = canvas.save()
            clip.rewind()
            clip.addRoundRect(bounds, radius, radius, Path.Direction.CW)
            canvas.clipPath(clip)
            val y = bounds.centerY()
            val half = bounds.width() * 0.48f * line
            val alpha = (255f * line * (1f - aperture)).toInt().coerceIn(0, 255)
            paint.color = tone.bright
            paint.alpha = alpha / 3
            paint.strokeWidth = 7f * density
            canvas.drawLine(bounds.centerX() - half, y, bounds.centerX() + half, y, paint)
            paint.color = tone.light
            paint.alpha = alpha
            paint.strokeWidth = 2f * density
            canvas.drawLine(bounds.centerX() - half, y, bounds.centerX() + half, y, paint)
            val edgeAlpha = (90f * sin(Math.PI * aperture)).toInt().coerceIn(0, 255)
            paint.alpha = edgeAlpha
            paint.strokeWidth = density
            val offset = bounds.height() * aperture / 2f
            canvas.drawLine(bounds.left, y - offset, bounds.right, y - offset, paint)
            canvas.drawLine(bounds.left, y + offset, bounds.right, y + offset, paint)
            canvas.restoreToCount(saved)
        }
    }

    /**
     * Both fronts use the same measured closed perimeter. Drawing the tail segment
     * from the end of the path makes it travel in reverse without a second geometry.
     * The shared progress also makes the two fronts retract toward the camera on close.
     */
    private fun drawFrame(
        canvas: Canvas,
        bounds: RectF,
        style: IslandRenderStyle,
        phase: Float,
        density: Float,
    ) {
        measure.setPath(perimeter, true)
        val total = measure.length
        val half = CardMotionProfile.crtHalfSweep(phase)
        if (total <= 0f || half <= 0f) return
        val distance = total * half
        val rim = 1f - ((phase - CardMotionProfile.CRT_SCREEN_END) /
            (1f - CardMotionProfile.CRT_SCREEN_END)).coerceIn(0f, 1f)
        val tone = style.toneColors(NeonTone.VIOLET)
        segment.rewind()
        val complete = half >= 0.5f
        if (complete) {
            // A single closed contour avoids bright overlapping caps at the meeting point.
            segment.set(perimeter)
        } else {
            measure.getSegment(0f, distance, segment, true)
            measure.getSegment(total - distance, total, segment, true)
        }
        paint.shader = null
        paint.color = tone.bright
        paint.alpha = (42 * rim).toInt()
        paint.strokeWidth = 5f * density
        canvas.drawPath(segment, paint)
        paint.shader = LinearGradient(
            bounds.left, bounds.top, bounds.right, bounds.bottom,
            tone.light, tone.bright, Shader.TileMode.CLAMP,
        )
        paint.alpha = (230 * rim).toInt()
        paint.strokeWidth = maxOf(1.2f, style.outlineWidthDp) * density
        canvas.drawPath(segment, paint)
        paint.shader = null
        if (!complete) {
            head.color = tone.light
            // Ease the twin heads at their common origin and meeting point; no flash.
            val fade = minOf(distance, total / 2f - distance) / (5f * density)
            head.alpha = (245 * fade.coerceIn(0f, 1f)).toInt()
            drawHead(canvas, distance, density)
            drawHead(canvas, total - distance, density)
        }
    }

    private fun drawHead(canvas: Canvas, distance: Float, density: Float) {
        if (measure.getPosTan(distance, position, null)) {
            canvas.drawCircle(position[0], position[1], 2.2f * density, head)
        }
    }

    /** Start on the camera-facing horizontal edge and follow the rounded outline once. */
    private fun trace(b: RectF, r: Float, start: Float, upsideDown: Boolean) {
        val top = if (upsideDown) b.bottom else b.top
        val bottom = if (upsideDown) b.top else b.bottom
        val d = if (upsideDown) -1f else 1f
        val k = 0.55228475f
        perimeter.rewind()
        perimeter.moveTo(start, top)
        perimeter.lineTo(b.right - r, top)
        perimeter.cubicTo(b.right - r + k*r, top, b.right, top + d*r*(1-k), b.right, top + d*r)
        perimeter.lineTo(b.right, bottom - d*r)
        perimeter.cubicTo(b.right, bottom - d*r*(1-k), b.right-r+k*r, bottom, b.right-r, bottom)
        perimeter.lineTo(b.left+r, bottom)
        perimeter.cubicTo(b.left+r-k*r, bottom, b.left, bottom-d*r*(1-k), b.left, bottom-d*r)
        perimeter.lineTo(b.left, top+d*r)
        perimeter.cubicTo(b.left, top+d*r*(1-k), b.left+r-k*r, top, b.left+r, top)
        perimeter.lineTo(start, top)
        perimeter.close()
    }
}
