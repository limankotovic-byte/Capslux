package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import dev.kapsula.island.core.model.HaloLiquidMorph

/** A single path for track, measured segment and the emerging shell rail. No union or interior seam. */
@Suppress("MagicNumber")
class HaloLiquidMorphPainter {
    private val contour = Path()
    private val segment = Path()
    private val measure = PathMeasure()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val gradient = HaloPainter()
    private val corner = RectF()

    fun draw(
        canvas: Canvas, visual: HaloVisual, surface: RectF, radius: Float, coverage: Float,
        shellVisual: HaloVisual = visual,
    ) {
        if (visual.radiusPx <= 0f || surface.isEmpty) return
        val circle = HaloLiquidMorph.Shape(
            visual.centerX - visual.radiusPx, visual.centerY - visual.radiusPx,
            visual.centerX + visual.radiusPx, visual.centerY + visual.radiusPx, visual.radiusPx,
        )
        val shell = HaloLiquidMorph.Shape(surface.left, surface.top, surface.right, surface.bottom, radius)
        val shape = HaloLiquidMorph.shape(circle, shell, coverage)
        trace(shape)
        val amount = HaloLiquidMorph.railAmount(coverage)
        val fullRing = visual.notificationIndicator || (visual.progress == null && !visual.indeterminate)
        val track = visual.trackAlpha + (visual.arcAlpha - visual.trackAlpha) * amount
        paint.color = shellVisual.primaryColor
        paint.shader = gradient.contourGradient(shellVisual)
        paint.strokeWidth = visual.thicknessPx + visual.glowPx * 0.6f
        paint.alpha = alpha(visual.glowAlpha * amount * 0.35f)
        if (paint.alpha > 0) canvas.drawPath(contour, paint)
        paint.strokeWidth = visual.thicknessPx
        paint.alpha = alpha(if (fullRing) visual.arcAlpha else track)
        if (paint.alpha > 0) canvas.drawPath(contour, paint)

        // Preserve the actual measured arc only while the light is still a ring.
        // At the end the full rail is decoration, not a second progress indicator.
        if (!fullRing && amount < 1f) {
            measure.setPath(contour, true)
            val length = measure.length
            val fraction = visual.progress?.coerceIn(0f, 1f) ?: (HaloVisual.INDETERMINATE_SWEEP_DEGREES / 360f)
            segment.rewind()
            val (from, to) = segmentRange(visual.clockwise, length, fraction)
            if (measure.getSegment(from, to, segment, true)) {
                // The measured arc has already become part of the visible shell:
                // preserve its length, but never paint an event color on that rail.
                // Source-over compensation: the segment should reach arcAlpha,
                // not add another opaque rail over the track.
                paint.alpha = alpha(((visual.arcAlpha - track) / (1f - track).coerceAtLeast(0.001f)).coerceIn(0f, 1f))
                if (paint.alpha > 0) canvas.drawPath(segment, paint)
            }
        }
        paint.shader = null
    }

    /** Restore the latest live palette and progress, not the opening snapshot. */
    fun returnVisual(seed: HaloVisual, current: HaloVisual, fraction: Float): HaloVisual {
        val t = fraction.coerceIn(0f, 1f)
        return when (t) {
            0f -> seed
            1f -> current
            else -> mixVisual(seed, current, t)
        }
    }

    /** Смешивает кадры на середине перехода: всё, что плавно меняется между seed и current. */
    private fun mixVisual(seed: HaloVisual, current: HaloVisual, t: Float): HaloVisual {
        fun mix(a: Float, b: Float) = a + (b - a) * t
        return seed.copy(
            radiusPx = mix(seed.radiusPx, current.radiusPx),
            thicknessPx = mix(seed.thicknessPx, current.thicknessPx),
            glowPx = mix(seed.glowPx, current.glowPx),
            arcAlpha = mix(seed.arcAlpha, current.arcAlpha),
            trackAlpha = mix(seed.trackAlpha, current.trackAlpha),
            glowAlpha = mix(seed.glowAlpha, current.glowAlpha),
            primaryColor = blend(seed.primaryColor, current.primaryColor, t),
            secondaryColor = blend(seed.secondaryColor, current.secondaryColor, t),
            middleColor = blend(seed.middleColor ?: seed.primaryColor, current.middleColor ?: current.primaryColor, t),
            fourthColor = if (seed.fourthColor == null && current.fourthColor == null) null
                else blend(seed.fourthColor ?: seed.secondaryColor, current.fourthColor ?: current.secondaryColor, t),
            progress = current.progress,
            indeterminate = current.indeterminate,
            notificationIndicator = current.notificationIndicator,
        )
    }

    /** Диапазон измеренной дуги вдоль контура: по часовой — от начала, против — от конца. */
    private fun segmentRange(clockwise: Boolean, length: Float, fraction: Float): Pair<Float, Float> =
        if (clockwise) 0f to length * fraction
        else length * (1f - fraction) to length

    /** Start at twelve o'clock for measured progress, with no extra radial seam. */
    private fun trace(s: HaloLiquidMorph.Shape) {
        val r = s.radius.coerceIn(0f, minOf(s.right - s.left, s.bottom - s.top) / 2f)
        contour.rewind()
        contour.moveTo((s.left + s.right) / 2f, s.top)
        contour.lineTo(s.right - r, s.top)
        arc(s.right - 2f*r, s.top, s.right, s.top + 2f*r, -90f)
        contour.lineTo(s.right, s.bottom - r)
        arc(s.right - 2f*r, s.bottom - 2f*r, s.right, s.bottom, 0f)
        contour.lineTo(s.left + r, s.bottom)
        arc(s.left, s.bottom - 2f*r, s.left + 2f*r, s.bottom, 90f)
        contour.lineTo(s.left, s.top + r)
        arc(s.left, s.top, s.left + 2f*r, s.top + 2f*r, 180f)
        contour.close()
    }

    private fun arc(l: Float, t: Float, r: Float, b: Float, start: Float) {
        corner.set(l, t, r, b)
        if (r > l && b > t) contour.arcTo(corner, start, 90f, false)
    }

    private fun alpha(value: Float) = (value.coerceIn(0f, 1f) * 255f).toInt()
}
