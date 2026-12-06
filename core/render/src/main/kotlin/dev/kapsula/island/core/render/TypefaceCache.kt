package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

/** Общие кисти и помощники рендера острова: кэш начертаний и центрированный текст. */
internal class TypefaceCache(private val assets: android.content.res.AssetManager? = null) {
    private val cache = HashMap<String, Typeface>()

    fun get(
        family: String?,
        bold: Boolean,
    ): Typeface = cache.getOrPut("${family ?: SYSTEM_FAMILY}#$bold") {
        IslandFonts.resolve(assets, family ?: SYSTEM_FAMILY, bold)
    }

    private companion object {
        const val SYSTEM_FAMILY = "sans-serif"
    }
}

/**
 * Текст по центру точки: вертикаль считается по метрикам шрифта,
 * горизонталь — с учётом выравнивания кисти, иначе центр-выровненный
 * текст уезжал бы влево на половину ширины.
 */
internal fun drawCenteredText(
    canvas: Canvas,
    paint: Paint,
    text: String,
    centerX: Float,
    centerY: Float,
) {
    val metrics = paint.fontMetrics
    val baseline = centerY - (metrics.ascent + metrics.descent) / 2f
    val x =
        if (paint.textAlign == Paint.Align.CENTER) {
            centerX
        } else {
            centerX - paint.measureText(text) / 2f
        }
    canvas.drawText(text, x, baseline, paint)
}
