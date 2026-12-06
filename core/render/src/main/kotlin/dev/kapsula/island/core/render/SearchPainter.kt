package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/**
 * Карточка поиска (05 §4.1, P-6): значок лупы, строки найденных вариантов
 * и подсказка, когда ничего не нашлось.
 *
 * Текст запроса рисует не канва, а поле ввода окна оверлея — только у настоящего
 * `EditText` есть курсор и клавиатура. Поэтому здесь запрос занимает пустое место
 * ([IslandCardLayout.searchQuery]), а painter рисует значок и результаты.
 */
internal class SearchPainter {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iconPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
    private val scratch = RectF()

    fun draw(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
        typefaces: TypefaceCache,
    ) {
        val search = content.search
        val query = layout.searchQuery
        if (search == null || query == null || alpha <= 0) return
        drawIcon(canvas, density, query, style, alpha)
        if (search.results.isEmpty()) {
            drawEmptyHint(canvas, density, query, style, alpha, typefaces)
        } else {
            drawResults(canvas, density, layout, search, alpha, style, typefaces)
        }
    }

    /** Подсказка на месте первой строки: карточка не «схлопывается» до строки ввода. */
    private fun drawEmptyHint(
        canvas: Canvas,
        density: Float,
        query: RectF,
        style: IslandRenderStyle,
        alpha: Int,
        typefaces: TypefaceCache,
    ) {
        paint.textSize = IslandTokens.SEARCH_HINT_SP * density
        paint.color = style.textSecondaryColor
        paint.alpha = alpha
        paint.typeface = typefaces.get(style.typefaceFamily, bold = false)
        val rowHeight = IslandTokens.SEARCH_ROW_DP * density
        val baseline = query.bottom + rowHeight / 2f - (paint.fontMetrics.ascent + paint.fontMetrics.descent) / 2f
        canvas.drawText(fittedText(EMPTY_HINT, paint, query.width()), query.left, baseline, paint)
    }

    private fun drawResults(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        search: SearchContent,
        alpha: Int,
        style: IslandRenderStyle,
        typefaces: TypefaceCache,
    ) {
        val inset = ROW_TEXT_INSET_DP * density
        layout.searchResults.forEachIndexed { index, row ->
            val hit = search.results.getOrNull(index) ?: return@forEachIndexed
            if (index == SELECTED_INDEX) {
                rowPaint.color = style.outlineColor or OPAQUE_MASK
                rowPaint.alpha = alpha / SELECTED_ALPHA_DIVISOR
                scratch.set(row.left, row.top + ROW_GAP_DP * density, row.right, row.bottom - ROW_GAP_DP * density)
                val radius = scratch.height() / 2f * SELECTED_RADIUS_FACTOR
                canvas.drawRoundRect(scratch, radius, radius, rowPaint)
            }
            val available = (row.width() - ROW_TEXT_INSET_DP * density * 2f).coerceAtLeast(0f)
            val saved = canvas.save()
            canvas.clipRect(row.left + inset, row.top, row.right - inset, row.bottom)
            paint.typeface = typefaces.get(style.typefaceFamily, bold = true)
            paint.textSize = IslandTokens.SEARCH_RESULT_SP * density
            paint.color = style.textPrimaryColor
            paint.alpha = alpha
            canvas.drawText(
                fittedText(hit.title, paint, available),
                row.left + inset, row.top + row.height() * TITLE_LINE_SHARE, paint,
            )
            paint.typeface = typefaces.get(style.typefaceFamily, bold = false)
            paint.textSize = IslandTokens.SEARCH_HINT_SP * density
            paint.color = style.textSecondaryColor
            paint.alpha = alpha
            canvas.drawText(
                fittedText(hit.subtitle, paint, available),
                row.left + inset, row.top + row.height() * SUBTITLE_LINE_SHARE, paint,
            )
            canvas.restoreToCount(saved)
        }
    }

    /** Лупа: окружность и ручка. Рисуется штрихом, как контур капсулы. */
    private fun drawIcon(
        canvas: Canvas,
        density: Float,
        query: RectF,
        style: IslandRenderStyle,
        alpha: Int,
    ) {
        val radius = IslandTokens.SEARCH_ICON_DP * density / 2f
        val centerX = query.left + radius
        val centerY = query.centerY()
        iconPaint.color = style.outlineColor or OPAQUE_MASK
        iconPaint.alpha = alpha
        iconPaint.strokeWidth = ICON_STROKE_DP * density
        canvas.drawCircle(centerX, centerY, radius, iconPaint)
        canvas.drawLine(
            centerX + radius * HANDLE_SHARE,
            centerY + radius * HANDLE_SHARE,
            centerX + radius * HANDLE_END_SHARE,
            centerY + radius * HANDLE_END_SHARE,
            iconPaint,
        )
    }

    /** Search labels may be file paths or app names: constrain them per row. */
    private fun fittedText(text: String, paint: Paint, maxWidth: Float): String {
        val space = maxWidth - paint.measureText(ELLIPSIS)
        return when {
            maxWidth <= 0f -> ""
            paint.measureText(text) <= maxWidth -> text
            space <= 0f -> ""
            else -> text.take(paint.breakText(text, true, space, null)) + ELLIPSIS
        }
    }

    private companion object {
        const val OPAQUE_MASK = 0xFF000000.toInt()
        const val SELECTED_INDEX = 0
        const val SELECTED_ALPHA_DIVISOR = 12
        const val SELECTED_RADIUS_FACTOR = 0.35f
        const val ROW_GAP_DP = 4f
        const val ROW_TEXT_INSET_DP = 12f
        const val TITLE_LINE_SHARE = 0.42f
        const val SUBTITLE_LINE_SHARE = 0.78f
        const val ICON_STROKE_DP = 1.6f
        const val HANDLE_SHARE = 0.7f
        const val HANDLE_END_SHARE = 1.7f
        const val EMPTY_HINT = "Ничего не найдено"
        const val ELLIPSIS = "…"
    }
}
