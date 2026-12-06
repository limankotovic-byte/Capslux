@file:Suppress("MagicNumber")

package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.kapsula.island.core.model.FractalArtwork
import dev.kapsula.island.core.model.StudioMaterial

/**
 * Logarithmic filigree rendered with shared, immutable paths.
 * Geometry is built once; per-surface placement preserves the spiral's aspect ratio.
 * No frame clock, bitmap allocations, blur or shaders.
 */
class FractalPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        density: Float,
        strength: Float,
    ) {
        val w = bounds.width()
        val h = bounds.height()
        if (w <= 0f || h <= 0f) return
        if (density <= 0f || strength <= 0f) return
        val saved = canvas.save()
        canvas.clipRect(bounds)
        val radius = minOf(w * .47f, h * .91f)
        val tall = h > w * 1.3f
        val small = minOf(w, h) < 48f * density
        if (tall) {
            drawRosette(canvas, bounds.left + w * .82f, bounds.top + h * .20f, radius, density, strength, small)
            drawRosette(
                canvas,
                bounds.left + w * .15f,
                bounds.top + h * .83f,
                radius * .86f,
                density,
                strength * .70f,
                small,
            )
        } else {
            drawRosette(canvas, bounds.left + w * .79f, bounds.top + h * .53f, radius, density, strength, small)
        }
        canvas.restoreToCount(saved)
    }

    @Suppress("LongParameterList")
    private fun drawRosette(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        density: Float,
        strength: Float,
        small: Boolean,
    ) {
        if (radius <= 0f) return
        val saved = canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius, radius)
        val paths = if (small) compactPaths else detailedPaths
        val colors = StudioMaterial.FRACTAL.swatches
        for (index in paths.indices) {
            paint.color = colors[index].toInt()
            val emphasis = if (index == 3) 1f else .66f
            paint.alpha = (255f * strength * emphasis).toInt().coerceIn(0, 255)
            paint.strokeWidth = (if (index == 3) .85f else .48f) * density / radius
            canvas.drawPath(paths[index], paint)
        }
        canvas.restoreToCount(saved)
    }

    private companion object {
        val detailedPaths: List<Path> by lazy { buildPaths(FractalArtwork.curves) }
        val compactPaths: List<Path> by lazy {
            buildPaths(FractalArtwork.curves.take(10).filterIndexed { i, _ -> i % 2 == 0 || i == 9 })
        }

        fun buildPaths(curves: List<FractalArtwork.Curve>): List<Path> {
            val paths = List(4) { Path() }
            for (curve in curves) {
                val path = paths[curve.colorIndex]
                curve.points.forEachIndexed { index, point ->
                    if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
            }
            return paths
        }
    }
}
