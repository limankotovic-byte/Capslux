package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Дополнительные векторные значки для неоновой темы, в поле 24×24. */
@Suppress("MagicNumber")
internal class NeonGlyphPaths {
    private val paths =
        mapOf(
            IslandGlyph.CHECK to Path().apply {
                moveTo(4.5f, 12f)
                lineTo(9.3f, 16.8f)
                lineTo(19.5f, 6.6f)
            },
            IslandGlyph.HOTSPOT to Path().apply {
                arcTo(2f, 2f, 22f, 22f, 147f, 246f, true)
                arcTo(5.5f, 5.5f, 18.5f, 18.5f, 147f, 246f, true)
                addCircle(12f, 12f, 2.6f, Path.Direction.CW)
                moveTo(12f, 14.6f)
                lineTo(12f, 21f)
            },
            IslandGlyph.SHIELD to Path().apply {
                moveTo(12f, 2.8f)
                quadTo(16.8f, 5.5f, 20f, 5.9f)
                lineTo(20f, 11.6f)
                quadTo(20f, 17.6f, 12f, 21.2f)
                quadTo(4f, 17.6f, 4f, 11.6f)
                lineTo(4f, 5.9f)
                quadTo(7.2f, 5.5f, 12f, 2.8f)
                close()
                moveTo(8.8f, 11.9f)
                lineTo(11f, 14f)
                lineTo(15.5f, 9.5f)
            },
            IslandGlyph.USB to Path().apply {
                moveTo(12f, 18.5f)
                lineTo(12f, 3.5f)
                moveTo(9.5f, 6f)
                lineTo(12f, 3.5f)
                lineTo(14.5f, 6f)
                moveTo(12f, 16f)
                lineTo(6.6f, 12.2f)
                lineTo(6.6f, 9.7f)
                moveTo(12f, 13.8f)
                lineTo(17.4f, 10.8f)
                lineTo(17.4f, 8.9f)
                addCircle(12f, 20f, 1.5f, Path.Direction.CW)
                addCircle(6.6f, 8.4f, 1.3f, Path.Direction.CW)
                addRect(16f, 6.1f, 18.8f, 8.9f, Path.Direction.CW)
            },
            IslandGlyph.TORCH to Path().apply {
                moveTo(6f, 4f)
                lineTo(18f, 4f)
                lineTo(18f, 8f)
                lineTo(15f, 12f)
                lineTo(15f, 20f)
                lineTo(9f, 20f)
                lineTo(9f, 12f)
                lineTo(6f, 8f)
                close()
                moveTo(6.5f, 8f)
                lineTo(17.5f, 8f)
                moveTo(12f, 13.5f)
                lineTo(12f, 15f)
            },
            IslandGlyph.SUN to Path().apply {
                addCircle(12f, 12f, 4.7f, Path.Direction.CW)
                moveTo(12f, 2.4f)
                lineTo(12f, 4.8f)
                moveTo(12f, 19.2f)
                lineTo(12f, 21.6f)
                moveTo(2.4f, 12f)
                lineTo(4.8f, 12f)
                moveTo(19.2f, 12f)
                lineTo(21.6f, 12f)
                moveTo(5.2f, 5.2f)
                lineTo(6.9f, 6.9f)
                moveTo(17.1f, 17.1f)
                lineTo(18.8f, 18.8f)
                moveTo(5.2f, 18.8f)
                lineTo(6.9f, 17.1f)
                moveTo(17.1f, 6.9f)
                lineTo(18.8f, 5.2f)
            },
            IslandGlyph.LOCATION to Path().apply {
                moveTo(12f, 21f)
                cubicTo(9f, 17f, 5f, 13.7f, 5f, 9.5f)
                cubicTo(5f, 0.8f, 19f, 0.8f, 19f, 9.5f)
                cubicTo(19f, 13.7f, 15f, 17f, 12f, 21f)
                close()
                addCircle(12f, 9.5f, 2.6f, Path.Direction.CW)
            },
            IslandGlyph.TRASH to Path().apply {
                moveTo(4f, 6.5f)
                lineTo(20f, 6.5f)
                moveTo(9f, 6.5f)
                lineTo(9f, 3.5f)
                lineTo(15f, 3.5f)
                lineTo(15f, 6.5f)
                moveTo(6f, 6.5f)
                lineTo(7.2f, 20f)
                lineTo(16.8f, 20f)
                lineTo(18f, 6.5f)
                moveTo(10f, 10f)
                lineTo(10.5f, 16.5f)
                moveTo(14f, 10f)
                lineTo(13.5f, 16.5f)
            },
        )

    fun draw(
        canvas: Canvas,
        glyph: IslandGlyph,
        paint: Paint,
    ) {
        paths[glyph]?.let { canvas.drawPath(it, paint) }
    }
}
