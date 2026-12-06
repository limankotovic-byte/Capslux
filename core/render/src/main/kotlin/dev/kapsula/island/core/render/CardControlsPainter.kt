package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * Отрисовка интерактивных элементов раскрытой карточки (04 §2):
 * слайдеры с залитой частью, вторая тонкая дорожка с маркером, разделитель,
 * чипы действий и шеврон «развернуть ещё».
 *
 * Вынесено из [IslandRenderer], чтобы рендер капсулы и карточки оставался
 * читаемым: у этих элементов свои кисти и своя геометрия.
 */
@Suppress("TooManyFunctions") // Контролы одной карточки: строки, чипы, транспорт.
internal class CardControlsPainter(assets: android.content.res.AssetManager? = null) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val chipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val sliderLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chevronPath = Path()
    private val clipPath = Path()
    private val scratch = RectF()
    private val opticalTrack = RectF()
    private val filledProgress = RectF()
    private val typefaces = TypefaceCache(assets)
    private val glyphPainter = IslandGlyphPainter()
    private val themePainters = ThemePainterCache()

    /** Тема сама выбирает характер света: неон или сапфировое стекло. */
    private fun painter(style: IslandRenderStyle): NeonPainter = themePainters.painter(style)

    fun draw(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
        sheenPhase: Float = 0f,
    ) {
        drawSliders(canvas, density, layout, content, alpha, style)
        drawChips(canvas, density, layout, content, alpha, style)
        drawChevron(canvas, density, layout, alpha, style, up = content.controlsExpanded)
        drawProgress(canvas, layout.progress, content, alpha, style, sheenPhase)
        val detail = content.transfer?.detail
        val track = layout.progress
        if (!detail.isNullOrBlank() && track != null && content.details.isEmpty()) {
            sliderLabelPaint.color = style.textSecondaryColor
            sliderLabelPaint.alpha = alpha
            sliderLabelPaint.textSize = IslandTokens.SLIDER_LABEL_SP * density
            sliderLabelPaint.typeface = typefaces.get(style.typefaceFamily, bold = false)
            val caption = fittedLabel(sliderLabelPaint, detail, track.width())
            if (caption.isNotEmpty()) {
                val baseline = track.top - TRANSFER_CAPTION_GAP_DP * density
                canvas.drawText(caption, track.left, baseline, sliderLabelPaint)
            }
        }
    }

    /**
     * Дорожка прогресса воспроизведения: серая основа, заливка и — пока музыка играет —
     * мягкий блик по заполненной части. Блик читается как «звук идёт», но не мигает.
     */
    private fun drawProgress(
        canvas: Canvas,
        track: RectF?,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
        sheenPhase: Float,
    ) {
        val progress = content.progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        if (track == null) return
        val radius = track.height() / HALF
        trackPaint.color = style.textSecondaryColor
        trackPaint.alpha = alpha / TRACK_ALPHA_DIVISOR
        canvas.drawRoundRect(track, radius, radius, trackPaint)
        if (progress == null && content.transfer != null) {
            drawSheen(canvas, track, radius, alpha, sheenPhase)
        }
        if (progress == null || progress <= 0f) {
            drawMediaTime(canvas, track, content, alpha, style)
            return
        }
        val filled = filledProgress
        filled.set(track.left, track.top, track.left + track.width() * progress, track.bottom)
        if (style.isThemed) {
            painter(style).drawMeter(canvas, filled, radius, alpha)
        } else {
            progressPaint.color = style.outlineColor or OPAQUE_MASK
            progressPaint.alpha = alpha
            canvas.drawRoundRect(filled, radius, radius, progressPaint)
        }
        if (content.playing || content.transfer != null) drawSheen(canvas, filled, radius, alpha, sheenPhase)
        val transportControls = content.mediaSeekable || content.transfer != null
        if (style.isNeon && !style.material.enabled && transportControls) {
            val marker = track.height() * MARKER_SCALE
            progressPaint.color = style.textPrimaryColor
            progressPaint.alpha = alpha / MARKER_ALPHA_DIVISOR
            canvas.drawCircle(filled.right, track.centerY(), marker * MARKER_GLOW_SCALE, progressPaint)
            progressPaint.alpha = alpha
            canvas.drawCircle(filled.right, track.centerY(), marker, progressPaint)
        }
        drawMediaTime(canvas, track, content, alpha, style)
    }

    /** Real elapsed/total times under the track, never fabricated from its pixel width. */
    private fun drawMediaTime(
        canvas: Canvas,
        track: RectF,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        val duration = content.mediaDurationMs?.takeIf { it > 0L } ?: return
        val position = content.mediaPositionMs?.coerceIn(0L, duration) ?: 0L
        val density = (track.height() / IslandTokens.PROGRESS_HEIGHT_DP).coerceAtLeast(1f)
        sliderLabelPaint.textSize = IslandTokens.SLIDER_LABEL_SP * density
        sliderLabelPaint.typeface = typefaces.get(style.typefaceFamily, bold = false)
        sliderLabelPaint.color = style.textSecondaryColor
        sliderLabelPaint.alpha = alpha
        val baseline = track.bottom + MEDIA_TIME_OFFSET_DP * density
        sliderLabelPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(formatMediaTime(position), track.left, baseline, sliderLabelPaint)
        sliderLabelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(formatMediaTime(duration), track.right, baseline, sliderLabelPaint)
        sliderLabelPaint.textAlign = Paint.Align.LEFT
    }

    private fun formatMediaTime(timeMs: Long): String {
        val seconds = (timeMs / MILLIS_PER_SECOND).coerceAtLeast(0L)
        val minutes = seconds / SECONDS_PER_MINUTE
        val remaining = seconds % SECONDS_PER_MINUTE
        return "${minutes}:${remaining.toString().padStart(2, '0')}"
    }

    /** Блик идёт по заполненной части и не выходит за её скруглённые края. */
    private fun drawSheen(
        canvas: Canvas,
        filled: RectF,
        radius: Float,
        alpha: Int,
        sheenPhase: Float,
    ) {
        val width = filled.width() * SHEEN_WIDTH_SHARE
        if (width <= 0f) return
        val offset = (filled.width() + width) * sheenPhase.coerceIn(0f, 1f) - width
        val saved = canvas.save()
        clipPath.rewind()
        clipPath.addRoundRect(filled, radius, radius, Path.Direction.CW)
        canvas.clipPath(clipPath)
        progressPaint.color = IslandTokens.TEXT_PRIMARY
        progressPaint.alpha = (alpha * SHEEN_ALPHA).toInt().coerceIn(0, MAX_ALPHA)
        val left = filled.left + offset
        canvas.drawRoundRect(left, filled.top, left + width, filled.bottom, radius, radius, progressPaint)
        canvas.restoreToCount(saved)
    }

    /** Каждый поток звука занимает отдельную подписанную строку. */
    private fun drawSliders(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        if (layout.sliders.isEmpty()) return
        layout.sliders.forEach { zone ->
            if (zone.track.width() <= 0f) return@forEach
            val slider = content.sliders.firstOrNull { it.id == zone.id } ?: return@forEach
            val value = slider.value.coerceIn(0f, 1f)
            val volume = slider.id in VOLUME_STREAMS
            if (volume) {
                drawVolumeSlider(canvas, density, zone, slider, value, alpha, style)
                return@forEach
            }
            val optical = style.isLiquidGlass && style.material.enabled
            val visibleTrack = if (optical) {
                opticalTrack.set(zone.track)
                opticalTrack.inset(0f, zone.track.height() * OPTICAL_TRACK_INSET)
                opticalTrack
            } else zone.track
            val radius = visibleTrack.height() / HALF
            drawSliderLabel(canvas, slider.label, zone, density, alpha, style)
            trackPaint.color = style.textSecondaryColor
            trackPaint.alpha = (alpha * if (optical) OPTICAL_TRACK_ALPHA else TRACK_ALPHA_FRACTION)
                .toInt().coerceIn(0, MAX_ALPHA)
            canvas.drawRoundRect(visibleTrack, radius, radius, trackPaint)

            val filledRight = zone.track.left + zone.track.width() * value
            scratch.set(visibleTrack.left, visibleTrack.top, filledRight, visibleTrack.bottom)
            progressPaint.color = style.textPrimaryColor
            progressPaint.alpha = alpha
            if (optical) {
                progressPaint.color = 0xFFD6E5EC.toInt()
                if (scratch.width() > 0f) canvas.drawRoundRect(scratch, radius, radius, progressPaint)
            } else if (style.isThemed) {
                painter(style).drawMeter(canvas, scratch, radius, alpha)
            } else {
                canvas.drawRoundRect(scratch, radius, radius, progressPaint)
            }

            drawSliderHandle(canvas, zone.track, filledRight, alpha, style)
        }
    }

    /** A glass-like recessed channel with an illuminated fill and a compact thumb. */
    @Suppress("MagicNumber", "LongParameterList")
    private fun drawVolumeSlider(
        canvas: Canvas,
        density: Float,
        zone: SliderZone,
        slider: IslandSlider,
        value: Float,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        val track = zone.track
        val radius = minOf(track.height() * 0.36f, 6f * density)
        val y = track.centerY()
        val thumb = (track.left + track.width() * value).coerceIn(track.left, track.right)
        val tone = style.toneColors(NeonTone.BLUE)
        val second = style.toneColors(NeonTone.VIOLET)
        sliderLabelPaint.textSize = IslandTokens.SLIDER_LABEL_SP * density
        sliderLabelPaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
        sliderLabelPaint.color = style.textPrimaryColor
        sliderLabelPaint.alpha = alpha
        val percent = "${(value * 100f).toInt()}%"
        val labelY = zone.touchBounds.top
        sliderLabelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(percent, track.right, labelY, sliderLabelPaint)
        sliderLabelPaint.textAlign = Paint.Align.LEFT
        val room = track.width() - sliderLabelPaint.measureText(percent) - 12f * density
        canvas.drawText(fittedLabel(sliderLabelPaint, slider.label, room), track.left, labelY, sliderLabelPaint)
        scratch.set(track.left, y - radius, track.right, y + radius)
        trackPaint.color = style.textSecondaryColor
        trackPaint.alpha = alpha / 6
        canvas.drawRoundRect(scratch, radius, radius, trackPaint)
        strokePaint.color = style.textSecondaryColor
        strokePaint.alpha = alpha / 5
        strokePaint.strokeWidth = density * 0.7f
        canvas.drawRoundRect(scratch, radius, radius, strokePaint)
        if (thumb > track.left) {
            val saved = canvas.save()
            canvas.clipRect(track.left, y - radius, thumb, y + radius)
            progressPaint.shader = LinearGradient(track.left, y, track.right, y,
                tone.bright, second.bright, Shader.TileMode.CLAMP)
            progressPaint.alpha = alpha
            canvas.drawRoundRect(scratch, radius, radius, progressPaint)
            progressPaint.shader = null
            progressPaint.color = tone.light
            progressPaint.alpha = alpha / 4
            canvas.drawRoundRect(track.left, y - radius, track.right, y - radius * 0.35f, radius, radius, progressPaint)
            canvas.restoreToCount(saved)
        }
        val knob = minOf(8f * density, track.width() / 2f)
        val center = thumb.coerceIn(track.left + knob, track.right - knob)
        iconPaint.color = tone.bright
        iconPaint.alpha = alpha / 5
        canvas.drawCircle(center, y, knob * 1.4f, iconPaint)
        iconPaint.color = tone.light
        iconPaint.alpha = alpha
        canvas.drawCircle(center, y, knob, iconPaint)
        strokePaint.color = second.bright
        strokePaint.alpha = alpha
        strokePaint.strokeWidth = density
        canvas.drawCircle(center, y, knob, strokePaint)
    }

    private fun drawSliderLabel(
        canvas: Canvas,
        label: String,
        zone: SliderZone,
        density: Float,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        if (label.isBlank()) return
        sliderLabelPaint.color = style.textSecondaryColor
        sliderLabelPaint.alpha = alpha
        sliderLabelPaint.textSize = IslandTokens.SLIDER_LABEL_SP * density
        sliderLabelPaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
        val text = fittedLabel(sliderLabelPaint, label, zone.track.width())
        if (text.isNotEmpty()) canvas.drawText(text, zone.track.left, zone.touchBounds.top, sliderLabelPaint)
    }

    private fun drawSliderHandle(
        canvas: Canvas,
        track: RectF,
        filledRight: Float,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        iconPaint.color = if (style.isThemed) style.toneColors(NeonTone.BLUE).light else style.textPrimaryColor
        iconPaint.alpha = alpha
        val radius = minOf(track.height() * KNOB_SHARE, track.width() / HALF)
        val centerX = filledRight.coerceIn(track.left + radius, track.right - radius)
        canvas.drawCircle(centerX, track.centerY(), radius, iconPaint)
    }

    /** Чипы действий под слайдерами: выбранный залит светлым (04 §2). */
    private fun drawChips(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        if (layout.chips.isEmpty()) return
        chipTextPaint.textSize = IslandTokens.CHIP_TEXT_SP * density
        chipTextPaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
        layout.chips.forEach { zone ->
            val chip = content.chips.firstOrNull { it.id == zone.id } ?: return@forEach
            drawChip(canvas, density, zone, content, chip, alpha, style)
        }
    }

    /** Одна плашка: сетка, иконка, действие звонка или обычная заливка с подписью. */
    private fun drawChip(
        canvas: Canvas,
        density: Float,
        zone: ChipZone,
        content: IslandContent,
        chip: IslandChip,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        val bounds = zone.rect
        if (content.clock != null) {
            drawClockAction(canvas, density, bounds, content, chip, alpha, style)
            return
        }
        if (drawSpecialChip(canvas, density, zone, content, chip, alpha, style)) return
        val radius = if (content.clock != null) bounds.height() / 2f else chipRadius(density)
        drawChipBody(canvas, density, bounds, chip, alpha, style, radius, content)
        chipTextPaint.alpha = alpha
        drawCenteredText(
            canvas = canvas,
            paint = chipTextPaint,
            text = fittedLabel(
                chipTextPaint,
                chip.label,
                bounds.width() - CHIP_TEXT_INSET_DP * density * HALF,
            ),
            centerX = bounds.centerX(),
            centerY = bounds.centerY(),
        )
    }

    @Suppress("MagicNumber", "LongParameterList")
    private fun drawClockAction(
        canvas: Canvas,
        density: Float,
        bounds: RectF,
        content: IslandContent,
        chip: IslandChip,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        val reveal = (alpha / 255f).coerceIn(0f, 1f)
        val saved = canvas.save()
        canvas.translate(0f, (1f - reveal) * 8f * density)
        val scale = 0.92f + 0.08f * reveal
        canvas.scale(scale, scale, bounds.centerX(), bounds.centerY())
        drawChipBody(canvas, density, bounds, chip, alpha, style, bounds.height() / 2f, content)
        chipTextPaint.alpha = alpha
        val icon = chip.icon
        val iconSize = minOf(18f * density, bounds.height() * 0.48f)
        val gap = 6f * density
        val inset = 9f * density
        val iconSpace = if (icon != null) iconSize + gap else 0f
        val label = fittedLabel(chipTextPaint, chip.label, bounds.width() - inset * 2f - iconSpace)
        val textWidth = chipTextPaint.measureText(label)
        val left = bounds.centerX() - (textWidth + iconSpace) / 2f
        if (icon != null) {
            glyphPainter.draw(canvas, icon, left + iconSize / 2f, bounds.centerY(), iconSize,
                if (chip.selected) style.accentColor else style.textPrimaryColor, alpha)
        }
        drawCenteredText(canvas, chipTextPaint, label, left + iconSpace + textWidth / 2f, bounds.centerY())
        canvas.restoreToCount(saved)
    }

    /** Плашки особого вида: сетка управления, иконка или действие звонка. */
    private fun drawSpecialChip(
        canvas: Canvas,
        density: Float,
        zone: ChipZone,
        content: IslandContent,
        chip: IslandChip,
        alpha: Int,
        style: IslandRenderStyle,
    ): Boolean {
        val bounds = zone.rect
        val icon = chip.icon
        return when {
            content.controlGrid -> {
                drawGridChip(canvas, density, bounds, chip, alpha, style)
                true
            }
            icon != null -> {
                drawIconChip(canvas, density, zone, chip, icon, alpha, style)
                true
            }
            else -> style.isThemed && content.kind?.id == ONGOING_CALL_ID &&
                drawCallActionChip(canvas, bounds, chip, alpha, style, density)
        }
    }

    /** Фон плашки: тема, выбранное состояние, громкость или тихая обводка. */
    private fun drawChipBody(
        canvas: Canvas,
        density: Float,
        bounds: RectF,
        chip: IslandChip,
        alpha: Int,
        style: IslandRenderStyle,
        radius: Float,
        content: IslandContent,
    ) {
        when {
            style.isThemed -> {
                painter(style).drawControl(
                    canvas, bounds, radius, density, alpha,
                    selected = chip.selected, material = style.material,
                )
                chipTextPaint.color = style.textPrimaryColor
            }
            chip.selected -> {
                fillPaint.color = style.textPrimaryColor
                fillPaint.alpha = alpha
                canvas.drawRoundRect(bounds, radius, radius, fillPaint)
                chipTextPaint.color = style.surfaceColor
            }
            content.glyph == IslandGlyph.VOLUME -> {
                fillPaint.color = style.textPrimaryColor
                fillPaint.alpha = (alpha * VOLUME_CHIP_ALPHA).toInt()
                canvas.drawRoundRect(bounds, radius, radius, fillPaint)
                chipTextPaint.color = style.textPrimaryColor
            }
            else -> {
                strokePaint.color = style.textSecondaryColor
                strokePaint.alpha = (alpha * CHIP_STROKE_ALPHA_FRACTION).toInt()
                strokePaint.strokeWidth = density * CHIP_STROKE_WIDTH_DP
                canvas.drawRoundRect(bounds, radius, radius, strokePaint)
                chipTextPaint.color = style.textPrimaryColor
            }
        }
    }

    /** Call actions use the reference's red decline / mint answer vocabulary. */
    private fun drawCallActionChip(
        canvas: Canvas,
        bounds: RectF,
        chip: IslandChip,
        alpha: Int,
        style: IslandRenderStyle,
        density: Float,
    ): Boolean {
        val tone = when (chip.id) {
            IslandChipIds.ONGOING_ANSWER -> CALL_ACCEPT_COLOR
            IslandChipIds.ONGOING_DECLINE, IslandChipIds.ONGOING_END -> CALL_DECLINE_COLOR
            else -> return false
        }
        val radius = bounds.height() / 2f
        fillPaint.color = tone
        fillPaint.alpha = (alpha * CALL_FILL_ALPHA).toInt()
        canvas.drawRoundRect(bounds, radius, radius, fillPaint)
        strokePaint.color = tone
        strokePaint.alpha = alpha
        strokePaint.strokeWidth = CALL_BORDER_WIDTH_DP * density
        canvas.drawRoundRect(bounds, radius, radius, strokePaint)
        chipTextPaint.color = style.textPrimaryColor
        chipTextPaint.alpha = alpha
        chipTextPaint.textSize = IslandTokens.CHIP_TEXT_SP * density
        chipTextPaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
        drawCenteredText(
            canvas, chipTextPaint,
            fittedLabel(chipTextPaint, chip.label, bounds.width() - CALL_TEXT_INSET_DP * density),
            bounds.centerX(), bounds.centerY(),
        )
        return true
    }

    private fun drawGridChip(
        canvas: Canvas,
        density: Float,
        bounds: RectF,
        chip: IslandChip,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        if (bounds.isEmpty) return
        val radius = GRID_CORNER_DP * density
        if (chip.selected && style.isNeon && !style.material.enabled) {
            fillPaint.shader = LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom,
                intArrayOf(0xFF125C99.toInt(), 0xFF303B9D.toInt(), 0xFF7643B8.toInt()), null, Shader.TileMode.CLAMP)
            fillPaint.alpha = alpha
            canvas.drawRoundRect(bounds, radius, radius, fillPaint)
            fillPaint.shader = null
            strokePaint.color = 0xFF9DE5FF.toInt()
            strokePaint.strokeWidth = density
            strokePaint.alpha = alpha * STROKE_ALPHA_NUM / STROKE_ALPHA_DEN
            canvas.drawRoundRect(bounds, radius, radius, strokePaint)
        } else if (style.isThemed) {
            painter(style).drawControl(canvas, bounds, radius, density, alpha, chip.selected, material = style.material)
        } else {
            fillPaint.color = if (chip.selected) style.textPrimaryColor else style.textSecondaryColor
            fillPaint.alpha = if (chip.selected) alpha else alpha / TRACK_ALPHA_DIVISOR
            canvas.drawRoundRect(bounds, radius, radius, fillPaint)
        }
        val color = if (chip.selected && !style.isThemed) style.surfaceColor else style.textPrimaryColor
        val icon = chip.icon
        if (icon != null) {
            glyphPainter.draw(
                canvas, icon, bounds.centerX(), bounds.centerY() - GRID_ICON_LIFT_DP * density,
                GRID_ICON_SIZE_DP * density, color, alpha,
            )
        }
        chipTextPaint.color = color
        chipTextPaint.alpha = alpha
        chipTextPaint.textSize = GRID_TEXT_SP * density
        val center = bounds.centerY() + if (icon != null) GRID_LABEL_DROP_DP * density else 0f
        val room = (bounds.width() - GRID_TEXT_PADDING_DP * density).coerceAtLeast(0f)
        val label = fittedLabel(chipTextPaint, chip.label, room)
        drawCenteredText(canvas, chipTextPaint, label, bounds.centerX(), center)
    }

    /**
     * Кнопка-кружок управления музыкой: подложка + значок вместо длинной подписи.
     * Выбранная (пауза во время игры) заливается светлым, как чипы громкости.
     */
    /** Never paint long control labels across a neighboring control. */
    private fun fittedLabel(paint: Paint, label: String, width: Float): String {
        val available = width - paint.measureText(ELLIPSIS)
        return when {
            width <= 0f -> ""
            paint.measureText(label) <= width -> label
            available <= 0f -> ""
            else -> label.take(paint.breakText(label, true, available, null).coerceAtLeast(0)) + ELLIPSIS
        }
    }

    private fun drawIconChip(
        canvas: Canvas,
        density: Float,
        zone: ChipZone,
        chip: IslandChip,
        icon: IslandGlyph,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        val radius = minOf(zone.rect.width(), zone.rect.height()) / HALF
        if (style.isThemed) {
            painter(
                style).drawControl(canvas,
                zone.rect,
                radius,
                density,
                alpha,
                selected = chip.selected,
                material = style.material,
            )
        } else {
            fillPaint.color = style.textPrimaryColor
            fillPaint.alpha = (alpha * if (chip.selected) 1f else MEDIA_BUTTON_ALPHA).toInt().coerceIn(0, MAX_ALPHA)
            canvas.drawCircle(zone.rect.centerX(), zone.rect.centerY(), radius, fillPaint)
        }
        val glyphColor = if (!style.isThemed && chip.selected) style.surfaceColor else style.textPrimaryColor
        glyphPainter.draw(
            canvas = canvas,
            glyph = icon,
            x = zone.rect.centerX(),
            y = zone.rect.centerY(),
            size = radius * MEDIA_GLYPH_SHARE,
            color = glyphColor,
            alpha = alpha,
        )
    }

    /** Шеврон «развернуть ещё» справа от слайдеров (04 §2). */
    private fun drawChevron(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        alpha: Int,
        style: IslandRenderStyle,
        up: Boolean,
    ) {
        val zone = layout.expandMore ?: return
        val size = IslandTokens.CHEVRON_SIZE_DP * density
        val centerX = zone.centerX()
        val centerY = zone.centerY()
        // Кнопка-«шайба» под шевроном: в раскрытой карточке видно, что это нажатие.
        val buttonRadius = minOf(zone.width(), zone.height()) / 2f * CHEVRON_BUTTON_SHARE
        fillPaint.color = style.textPrimaryColor
        fillPaint.alpha = (alpha * CHEVRON_BUTTON_ALPHA).toInt().coerceIn(0, MAX_ALPHA)
        val radius = buttonRadius * CHEVRON_BUTTON_RADIUS_SHARE
        scratch.set(centerX - buttonRadius, centerY - buttonRadius, centerX + buttonRadius, centerY + buttonRadius)
        if (style.isThemed) {
            painter(
                style).drawControl(canvas,
                scratch,
                radius,
                density,
                alpha,
                selected = false,
                material = style.material,
            )
        } else {
            canvas.drawRoundRect(scratch, radius, radius, fillPaint)
        }
        chevronPath.reset()
        val dy = size / QUARTER * if (up) -1f else 1f
        chevronPath.moveTo(centerX - size / HALF, centerY - dy)
        chevronPath.lineTo(centerX, centerY + dy)
        chevronPath.lineTo(centerX + size / HALF, centerY - dy)
        strokePaint.color = style.textSecondaryColor
        strokePaint.alpha = alpha
        strokePaint.strokeWidth = density * CHEVRON_STROKE_DP
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(chevronPath, strokePaint)
    }

    private companion object {
        val VOLUME_STREAMS = setOf(
            IslandSliderIds.VOLUME, IslandSliderIds.RINGER, IslandSliderIds.ALARM, IslandSliderIds.NOTIFICATIONS,
        )
        val CALL_ACCEPT_COLOR = 0xFF20E6AF.toInt()
        val CALL_DECLINE_COLOR = 0xFFFF5B80.toInt()
        const val CALL_FILL_ALPHA = 0.29f
        const val CALL_BORDER_WIDTH_DP = 1.2f
        const val CALL_TEXT_INSET_DP = 10f
        const val MAX_ALPHA = 255
        const val MEDIA_TIME_OFFSET_DP = 21f
        const val MILLIS_PER_SECOND = 1_000L
        const val SECONDS_PER_MINUTE = 60L
        const val TRACK_ALPHA_FRACTION = 0.35f
        const val CHIP_STROKE_ALPHA_FRACTION = 0.55f
        const val VOLUME_CHIP_ALPHA = 0.13f
        const val CHEVRON_BUTTON_ALPHA = 0.10f
        const val MEDIA_BUTTON_ALPHA = 0.16f
        const val MEDIA_GLYPH_SHARE = 0.9f
        const val HALF = 2f
        const val CHEVRON_BUTTON_SHARE = 0.86f
        const val CHEVRON_BUTTON_RADIUS_SHARE = 0.42f
        const val CHIP_STROKE_WIDTH_DP = 1f
        const val CHEVRON_STROKE_DP = 1.6f
        const val KNOB_SHARE = 0.40f
        const val TRANSFER_CAPTION_GAP_DP = 6f
        const val GRID_CORNER_DP = 14f
        const val GRID_ICON_LIFT_DP = 9f
        const val GRID_ICON_SIZE_DP = 22f
        const val GRID_LABEL_DROP_DP = 13f
        const val GRID_TEXT_SP = 11f
        const val GRID_TEXT_PADDING_DP = 6f
        const val CHIP_TEXT_INSET_DP = 5f
        const val ELLIPSIS = "…"
        const val QUARTER = 4f
        const val TRACK_ALPHA_DIVISOR = 3
        const val OPAQUE_MASK = 0xFF000000.toInt()
        const val SHEEN_WIDTH_SHARE = 0.22f
        const val SHEEN_ALPHA = 0.35f
    }
}

/** Метка ползунка: круг масштабируется от высоты дорожки. */
private const val MARKER_SCALE = 0.66f
private const val MARKER_GLOW_SCALE = 1.6f
private const val MARKER_ALPHA_DIVISOR = 5

/** Оптическая дорожка чуть тоньше обычной. */
private const val OPTICAL_TRACK_INSET = 0.23f

/** Альфа обводки — три четверти от базовой. */
private const val STROKE_ALPHA_NUM = 3
private const val STROKE_ALPHA_DEN = 4

/** Оптическая дорожка почти прозрачная: блик рисуется отдельно. */
private const val OPTICAL_TRACK_ALPHA = 0.25f

/** Высота плашки задаёт радиус, пока её не перекрывает режим часов. */
private fun chipRadius(density: Float): Float = IslandTokens.CHIP_HEIGHT_DP * density / 2f

/** Идентификатор карточки входящего звонка. */
private const val ONGOING_CALL_ID = "ongoing_call"
