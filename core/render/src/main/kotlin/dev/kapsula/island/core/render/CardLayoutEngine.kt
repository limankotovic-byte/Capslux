package dev.kapsula.island.core.render

import android.graphics.Paint
import android.graphics.RectF
import dev.kapsula.island.core.model.IslandGeometry

@Suppress("TooManyFunctions") // Drawing and hit testing share a single layout pass.
internal class CardLayoutEngine(private val pillTextPaint: Paint) {

    /** Screen-space layout shared by rendering and hit testing. */
    fun layout(
        geometry: IslandGeometry,
        content: IslandContent,
        cardExtraHeightDp: Float = 0f,
    ): IslandCardLayout {
        val density = geometry.densityPxPerDp
        val padding = IslandTokens.CARD_PADDING_DP * density
        val card = expandedCardRect(geometry, content, cardExtraHeightDp)
        val bodyTop = cardBodyTop(geometry, card.top)
        val search = content.search
        return when {
            search != null -> searchLayout(card, search, density, padding, bodyTop)
            else -> controlsLayout(
                content,
                density,
                padding,
                card,
                bodyTop,
                cardHeaderHeight(geometry, content),
                heroHeight(geometry, content),
            )
        }
    }

    private fun controlsLayout(
        content: IslandContent,
        density: Float,
        padding: Float,
        card: RectF,
        bodyTop: Float,
        headerHeight: Float,
        heroHeight: Float,
    ): IslandCardLayout {
        val sliderRowHeight = IslandTokens.SLIDER_ROW_DP * density
        val chipRowHeight = chipRowHeight(content) * density
        val lyricsExtra = lyricsHeight(content, density)
        val detailsExtra = detailsHeight(content, density)
        val messageExtra = messageHeight(content, density)
        val progressHeight = progressRowHeight(content) * density
        val waveHeight = musicWaveformHeight(content, density)
        val heroTop = bodyTop + headerHeight + lyricsExtra + messageExtra + detailsExtra + waveHeight
        val clockTop = heroTop + heroHeight
        val clockHeight = if (content.clock != null) clockRowHeight(content) * density else 0f
        val progressTop = clockTop + clockHeight
        val sliderTop = progressTop + progressHeight
        // A chevron without sliders still needs its own visible/touchable row.
        val extraChevronHeight =
            CardHeaderColumns.standaloneChevronRows(content.expandable, content.sliders.size) * sliderRowHeight
        val chipTop = sliderTop + sliderRowHeight * content.sliders.size + extraChevronHeight
        val progressOffset =
            if (content.transfer != null && content.details.isEmpty()) {
                IslandTokens.TRANSFER_PROGRESS_OFFSET_DP * density
            } else 0f

        val chevronZone = if (content.expandable) IslandTokens.CHEVRON_ZONE_DP * density else 0f
        val expandMore = expandMoreZone(content, card, padding, sliderTop, sliderRowHeight, chevronZone)

        val progressRect = if (progressHeight > 0f) {
            progressRect(card, density, padding, progressTop + progressOffset)
        } else {
            null
        }
        val seekZone = mediaSeekZone(progressRect, content, density)
        return IslandCardLayout(
            card = card,
            progress = progressRect,
            mediaSeek = seekZone,
            hero = if (
                heroHeight > 0f) RectF(card.left + padding,
                heroTop,
                card.right - padding,
                heroTop + heroHeight,
            ) else null,
            clockDial = if (content.clock != null) {
                clockDialBounds(content, card, density, padding, clockTop)
            } else null,
            sliders = sliderZones(card, content.sliders, density, padding, sliderTop, sliderRowHeight, chevronZone),
            chips = when {
                content.clock != null -> clockChipZones(content, card, density, padding, clockTop)
                content.controlGrid -> gridChipZones(card, content.chips, density, padding, chipTop, chipRowHeight)
                else -> chipZones(card, content.chips, density, padding, chipTop, chipRowHeight)
            },
            expandMore = expandMore,
            bodyTop = bodyTop,
            headerHeight = headerHeight,
        )
    }

    private fun clockRowHeight(content: IslandContent): Float {
        val extra = (content.chips.size - CLOCK_SIDE_ACTIONS).coerceAtLeast(0)
        val rows = (extra + CLOCK_EXTRA_COLUMNS - 1) / CLOCK_EXTRA_COLUMNS
        return IslandTokens.CLOCK_DIAL_ROW_DP +
            rows * (IslandTokens.CLOCK_ACTION_ROW_DP + IslandTokens.CLOCK_ACTION_GAP_DP)
    }

    private fun clockDialBounds(
        content: IslandContent,
        card: RectF,
        density: Float,
        padding: Float,
        clockTop: Float,
    ): RectF {
        val height = IslandTokens.CLOCK_DIAL_ROW_DP * density
        val usableWidth =
            if (content.chips.isNotEmpty()) {
                card.width() * IslandTokens.CLOCK_DIAL_WIDTH_SHARE
            } else {
                card.width() - padding * 2f
            }
        val diameter = minOf(height - IslandTokens.CLOCK_DIAL_VERTICAL_MARGIN_DP * density, usableWidth - padding)
        val left = if (content.chips.isEmpty()) card.centerX() - diameter / 2f else card.left + padding
        val top = clockTop + (height - diameter) / 2f
        return RectF(left, top, left + diameter, top + diameter)
    }

    private fun clockChipZones(
        content: IslandContent,
        card: RectF,
        density: Float,
        padding: Float,
        clockTop: Float,
    ): List<ChipZone> {
        val chips = content.chips
        if (chips.isEmpty()) return emptyList()
        val height = IslandTokens.CLOCK_ACTION_ROW_DP * density
        val gap = IslandTokens.CLOCK_ACTION_GAP_DP * density
        val sideCount = minOf(chips.size, CLOCK_SIDE_ACTIONS)
        val stackHeight = height * sideCount + gap * (sideCount - 1)
        val stackTop = clockTop + (IslandTokens.CLOCK_DIAL_ROW_DP * density - stackHeight) / 2f
        val left = card.left + card.width() * IslandTokens.CLOCK_ACTION_LEFT_SHARE
        val side = chips.take(sideCount).mapIndexed { index, chip ->
            val top = stackTop + index * (height + gap)
            ChipZone(chip.id, RectF(left, top, card.right - padding, top + height))
        }
        val extra = chips.drop(sideCount).chunked(CLOCK_EXTRA_COLUMNS).flatMapIndexed { row, group ->
            val width = (card.width() - padding * 2f - gap * (group.size - 1)) / group.size
            val top = clockTop + IslandTokens.CLOCK_DIAL_ROW_DP * density + row * (height + gap)
            group.mapIndexed { index, chip ->
                val x = card.left + padding + index * (width + gap)
                ChipZone(chip.id, RectF(x, top, x + width, top + height))
            }
        }
        return side + extra
    }

    /**
     * Кнопка «ещё» прижата к правому краю строки слайдеров. Без неё (нечего раскрывать)
     * зона не создаётся, чтобы не перехватывать касания.
     */
    private fun expandMoreZone(
        content: IslandContent,
        card: RectF,
        padding: Float,
        sliderTop: Float,
        sliderRowHeight: Float,
        chevronZone: Float,
    ): RectF? {
        if (!content.expandable) return null
        val centerY = sliderTop + sliderRowHeight / 2f
        return RectF(
            card.right - padding - chevronZone,
            centerY - chevronZone / 2f,
            card.right - padding,
            centerY + chevronZone / 2f,
        )
    }

    /**
     * Зона перетаскивания прогресса: только если плеер объявил перемотку и известна
     * длительность. У передач прогресс не перетаскивается — там свои кнопки.
     */
    private fun mediaSeekZone(
        progressRect: RectF?,
        content: IslandContent,
        density: Float,
    ): SliderZone? {
        val seekable = content.mediaSeekable && content.mediaDurationMs != null
        val track = progressRect?.takeIf { content.transfer == null }
        if (!seekable || track == null) return null
        return SliderZone(
            IslandSliderIds.MEDIA_PROGRESS,
            RectF(track),
            RectF(
                track.left,
                track.top - MEDIA_SEEK_TOUCH_TOP_DP * density,
                track.right,
                track.bottom + MEDIA_SEEK_TOUCH_BOTTOM_DP * density,
            ),
        )
    }

    /**
     * Раскладка карточки поиска: строка ввода (в неё встаёт поле ввода окна оверлея)
     * и строки результатов. Геометрия одна для отрисовки и касаний.
     */
    private fun searchLayout(
        card: RectF,
        search: SearchContent,
        density: Float,
        padding: Float,
        bodyTop: Float,
    ): IslandCardLayout {
        val queryHeight = IslandTokens.SEARCH_QUERY_DP * density
        val rowHeight = IslandTokens.SEARCH_ROW_DP * density
        val left = card.left + padding
        val right = card.right - padding
        var top = bodyTop + padding
        val query = RectF(left, top, right, top + queryHeight)
        top = query.bottom
        val rows = ArrayList<RectF>(searchRowCount(search))
        repeat(searchRowCount(search)) {
            rows += RectF(left, top, right, top + rowHeight)
            top += rowHeight
        }
        return IslandCardLayout(card = card, searchQuery = query, searchResults = rows, bodyTop = bodyTop)
    }

    /**
     * Сколько строк рисуем: пустой результат занимает одну строку под подсказку
     * «Ничего не найдено», поэтому карточка не схлопывается до одной строки ввода.
     */
    private fun searchRowCount(search: SearchContent): Int =
        if (search.results.isEmpty()) {
            1
        } else {
            search.results.size.coerceAtMost(IslandTokens.SEARCH_MAX_ROWS)
        }

    private fun sliderZones(
        card: RectF,
        sliders: List<IslandSlider>,
        density: Float,
        padding: Float,
        sliderTop: Float,
        rowHeight: Float,
        chevronZone: Float,
    ): List<SliderZone> {
        if (sliders.isEmpty()) return emptyList()
        val left = card.left + padding
        return sliders.mapIndexed { index, slider ->
            val top = sliderTop + index * rowHeight
            val right = card.right - padding - if (index == 0) chevronZone else 0f
            val offset = if (slider.label.isBlank()) 0f else IslandTokens.SLIDER_LABEL_OFFSET_DP * density
            val centerY = top + (rowHeight + offset) / 2f
            val height = when (slider.id) {
                IslandSliderIds.VOLUME, IslandSliderIds.RINGER, IslandSliderIds.ALARM, IslandSliderIds.NOTIFICATIONS,
                -> IslandTokens.VOLUME_TRACK_HEIGHT_DP
                else -> IslandTokens.PRIMARY_TRACK_HEIGHT_DP
            } * density
            SliderZone(
                id = slider.id,
                track = RectF(left, centerY - height / 2f, right, centerY + height / 2f),
                touchBounds = RectF(left, top + offset, right, top + rowHeight),
            )
        }
    }

    private fun chipZones(
        card: RectF,
        chips: List<IslandChip>,
        density: Float,
        padding: Float,
        chipTop: Float,
        rowHeight: Float,
    ): List<ChipZone> {
        return when {
            chips.isEmpty() -> emptyList()
            chips.all { it.icon != null } -> iconChipZones(card, chips, density, padding, chipTop, rowHeight)
            else -> textChipZones(card, chips, density, padding, chipTop, rowHeight)
        }
    }

    private fun gridChipZones(
        card: RectF,
        chips: List<IslandChip>,
        density: Float,
        padding: Float,
        chipTop: Float,
        rowHeight: Float,
    ): List<ChipZone> {
        val gap = GRID_GAP_DP * density
        val contentWidth = card.width() - padding * 2
        return chips.groupBy { it.row }.flatMap { (row, group) ->
            val width = ((contentWidth - gap * (group.size - 1)) / group.size).coerceAtLeast(0f)
            val top = chipTop + row * rowHeight
            group.mapIndexed { index, chip ->
                val left = card.left + padding + index * (width + gap)
                ChipZone(chip.id, RectF(left, top, left + width, top + rowHeight - gap))
            }
        }
    }

    private fun chipRowHeight(content: IslandContent): Float =
        if (content.controlGrid) IslandTokens.CONTROL_GRID_ROW_DP else IslandTokens.CHIP_ROW_DP

    private fun textChipZones(
        card: RectF,
        chips: List<IslandChip>,
        density: Float,
        padding: Float,
        chipTop: Float,
        rowHeight: Float,
    ): List<ChipZone> {
        if (chips.isEmpty()) return emptyList()
        val height = IslandTokens.CHIP_HEIGHT_DP * density
        val gap = IslandTokens.CHIP_GAP_DP * density
        val horizontalPadding = IslandTokens.CHIP_PADDING_DP * density
        val top = chipTop + (rowHeight - height) / 2f
        val available = (card.width() - padding * 2).coerceAtLeast(0f)
        pillTextPaint.textSize = IslandTokens.CHIP_TEXT_SP * density
        val wanted = chips.map { pillTextPaint.measureText(it.label) + horizontalPadding * 2 }
        val naturalWidth = wanted.sum() + gap * (chips.size - 1)
        val actualGap =
            if (naturalWidth <= available) gap else minOf(gap, available / chips.size / CHIP_GAP_SHRINK_DIVISOR)
        val maxEqual = ((available - actualGap * (chips.size - 1)) / chips.size).coerceAtLeast(0f)
        val fitted = if (naturalWidth <= available) wanted else List(chips.size) { maxEqual }
        var x = card.left + padding + ((available - fitted.sum() - actualGap * (chips.size - 1))
            .coerceAtLeast(0f) / 2f)
        return chips.mapIndexed { index, chip ->
            val width = fitted[index]
            ChipZone(chip.id, RectF(x, top, x + width, top + height)).also {
                x += width + actualGap
            }
        }
    }

    /**
     * Ряд кнопок-кружков (управление музыкой): равные промежутки и общий центр карточки.
     */
    private fun iconChipZones(
        card: RectF,
        chips: List<IslandChip>,
        density: Float,
        padding: Float,
        chipTop: Float,
        rowHeight: Float,
    ): List<ChipZone> {
        if (chips.isEmpty()) return emptyList()
        val preferredSize = IslandTokens.MEDIA_BUTTON_DP * density
        val preferredGap = IslandTokens.MEDIA_BUTTON_GAP_DP * density
        val rowLeft = card.left + padding
        val available = (card.width() - padding * 2).coerceAtLeast(0f)
        val gap = if (chips.size == 1) 0f else {
            minOf(preferredGap, (available - chips.size * preferredSize) / (chips.size - 1))
                .coerceAtLeast(0f)
        }
        val size = minOf(
            preferredSize,
            ((available - gap * (chips.size - 1)) / chips.size).coerceAtLeast(0f),
        )
        val total = chips.size * size + (chips.size - 1) * gap
        val start = rowLeft + (available - total).coerceAtLeast(0f) / HALF_DIVISOR
        val top = chipTop + (rowHeight - size) / HALF_DIVISOR
        return chips.mapIndexed { index, chip ->
            val left = start + index * (size + gap)
            ChipZone(chip.id, RectF(left, top, left + size, top + size))
        }
    }

    /**
     * Прямоугольник раскрытой карточки. Высота растёт под содержимое: строка слайдеров
     * и строка чипов добавляют по своему отступу (04 §2 — три строки в карточке громкости).
     */
    private fun expandedCardRect(
        geometry: IslandGeometry,
        content: IslandContent,
        cardExtraHeightDp: Float = 0f,
    ): RectF {
        val density = geometry.densityPxPerDp
        val margin = IslandTokens.CARD_MARGIN_DP * density
        val top =
            if (geometry.hasCameraAnchor && !geometry.expandedAsCard) {
                geometry.capsuleTop.toFloat()
            } else {
                geometry.capsuleBottom + IslandTokens.CARD_GAP_DP * density
            }
        var height = cardHeaderHeight(geometry, content)
        height += progressRowHeight(content) * density
        height += IslandTokens.SLIDER_ROW_DP * density * content.sliders.size
        height += CardHeaderColumns.standaloneChevronRows(content.expandable, content.sliders.size) *
            IslandTokens.SLIDER_ROW_DP * density
        if (content.chips.isNotEmpty() && content.clock == null) {
            val rows = content.chips.maxOf { it.row } + 1
            height += (chipRowHeight(content) * rows + IslandTokens.CARD_BOTTOM_PADDING_DP) * density
        }
        height += lyricsHeight(content, density)
        height += detailsHeight(content, density)
        height += messageHeight(content, density)
        height += musicWaveformHeight(content, density)
        height += heroHeight(geometry, content)
        if (content.clock != null) {
            height += (clockRowHeight(content) + IslandTokens.CARD_BOTTOM_PADDING_DP) * density
        }
        val search = content.search
        if (search != null) {
            // Карточка поиска: отступы, строка запроса и строки результатов (05 §4.1, P-6).
            height =
                IslandTokens.CARD_PADDING_DP * 2 * density +
                    IslandTokens.SEARCH_QUERY_DP * density +
                    searchRowCount(search) * IslandTokens.SEARCH_ROW_DP * density
        }
        if (cardExtraHeightDp > 0f) {
            // Карточка целиком отдана виджету: отступы сверху и снизу (05 §4.1, P-4).
            height = IslandTokens.CARD_PADDING_DP * 2 * density + cardExtraHeightDp * density
        }
        val cameraInset = cameraHeaderInset(geometry)
        // With a left/right camera rotation, the physical lens may sit near the
        // bottom edge. In that case keep the card above it instead of clipping
        // its controls below the screen. Both render and touch layout share this rect.
        val adjustedTop = if (geometry.isCameraBelowMiddle) {
            (geometry.capsuleBottom - height - cameraInset).coerceAtLeast(margin)
        } else {
            top
        }
        val card = RectF(
            margin,
            adjustedTop,
            geometry.screenWidthPx - margin,
            cardBodyTop(geometry, adjustedTop) + height,
        )
        if (CameraCardContour.applies(geometry)) {
            includeCameraInBounds(card, geometry, CameraCardContour.clearance(geometry))
        }
        if (geometry.notch?.rotation == 2 && !geometry.expandedAsCard) card.bottom = geometry.screenHeightPx.toFloat()
        return card
    }

    /** Keep artwork optional on compact landscape viewports; functional controls get priority. */
    private fun heroHeight(geometry: IslandGeometry, content: IslandContent): Float {
        if (!CardHeroPainter.supports(content)) return 0f
        val d = geometry.densityPxPerDp
        val top = if (geometry.isCameraBelowMiddle) IslandTokens.CARD_MARGIN_DP * d else
            geometry.capsuleTop.toFloat() + cameraHeaderInset(geometry)
        val rows = (content.chips.maxOfOrNull { it.row } ?: -1) + 1
        val reserved = cardHeaderHeight(geometry, content) + (chipRowHeight(content) * rows +
            IslandTokens.CARD_BOTTOM_PADDING_DP + IslandTokens.CARD_MARGIN_DP) * d +
            progressRowHeight(content) * d + IslandTokens.SLIDER_ROW_DP * d * content.sliders.size +
            detailsHeight(
                content,
                d) + messageHeight(content,
                d) + lyricsHeight(content,
                d) + musicWaveformHeight(content,
                d,
            )
        val room = geometry.screenHeightPx - top - reserved
        val desired = PLAIN_HEIGHT_DP * d
        return minOf(desired, room).takeIf { it >= MIN_HEIGHT_DP * d } ?: 0f
    }

    /** Прогресс воспроизведения получает свою строку, а не ложится на кнопки внизу. */
    private fun progressRowHeight(content: IslandContent): Float = when {
        content.transfer?.installedPackage != null || content.transfer?.downloadCompleted == true -> 0f
        content.transfer != null -> if (content.details.isEmpty()) {
            IslandTokens.TRANSFER_PROGRESS_ROW_DP
        } else IslandTokens.PROGRESS_ROW_DP
        content.mediaDurationMs != null && content.progress != null -> IslandTokens.MEDIA_PROGRESS_ROW_DP
        content.progress != null && content.sliders.isEmpty() -> IslandTokens.PROGRESS_ROW_DP
        else -> 0f
    }

    /** Дорожка прогресса: на всю ширину карточки, по центру своей строки. */
    private fun progressRect(
        card: RectF,
        density: Float,
        padding: Float,
        top: Float,
    ): RectF {
        val lineHeight = IslandTokens.PROGRESS_HEIGHT_DP * density
        // Дорожка ближе к подписи, а не к кнопкам: снизу остаётся воздух под ряд кнопок.
        val centerY = top + IslandTokens.PROGRESS_TOP_DP * density + lineHeight / HALF_DIVISOR
        return RectF(
            card.left + padding,
            centerY - lineHeight / HALF_DIVISOR,
            card.right - padding,
            centerY + lineHeight / HALF_DIVISOR,
        )
    }

    /** An outward adjustment of the top rim must not move controls into the lens. */
    private fun cardBodyTop(geometry: IslandGeometry, top: Float): Float {
        val inset = cameraHeaderInset(geometry)
        val normal = top + inset
        if (!CameraCardContour.applies(geometry) || geometry.isCameraBelowMiddle) return normal
        return maxOf(
            normal, geometry.capsuleTop + inset,
            geometry.cameraCenterY + CameraCardContour.clearance(geometry),
        )
    }

    private fun cameraHeaderInset(geometry: IslandGeometry): Float =
        if (geometry.hasCameraAnchor && !geometry.expandedAsCard && !geometry.isCameraBelowMiddle) {
            geometry.capsuleHeight + IslandTokens.CAMERA_CARD_GAP_DP * geometry.densityPxPerDp
        } else {
            0f
        }

    /**
     * Высота заголовка карточки: значок, название и необязательная вторая строка.
     * Вторая строка добавляет место, иначе подпись заезжает на дорожку ползунка.
     */
    private fun cardHeaderHeight(
        geometry: IslandGeometry,
        content: IslandContent,
    ): Float {
        val base = if (geometry.hasCameraAnchor) IslandTokens.CAMERA_CARD_HEADER_DP else IslandTokens.CARD_HEIGHT_DP
        val extra = if (content.subtitle.isNotBlank()) IslandTokens.HEADER_SUBTITLE_EXTRA_DP else 0f
        return (base + extra) * geometry.densityPxPerDp
    }

    /** Height reserved by the exact lyrics rows used for drawing. */
    fun lyricsHeight(
        content: IslandContent,
        density: Float,
    ): Float {
        val lines = content.lyricsLines.size.coerceAtMost(IslandTokens.LYRICS_MAX_LINES)
        return lines * IslandTokens.LYRICS_LINE_DP * density
    }

    fun messageHeight(content: IslandContent, density: Float): Float =
        if (content.messageBody.isNullOrBlank()) 0f else IslandTokens.MESSAGE_BODY_DP * density

    fun musicWaveformHeight(content: IslandContent, density: Float): Float =
        // Calls use a static waveform; microphone amplitude is not sampled.
        if (content.kind?.id == "media" || content.kind?.id == "ongoing_call" ||
            content.mediaDurationMs != null
        ) {
            IslandTokens.MEDIA_WAVEFORM_ROW_DP * density
        } else 0f

    fun detailsHeight(content: IslandContent, density: Float): Float =
        content.details.size.coerceAtMost(IslandTokens.DETAIL_MAX_ROWS) *
            IslandTokens.DETAIL_ROW_DP * density

    private companion object {
        const val CLOCK_SIDE_ACTIONS = 3
        const val CLOCK_EXTRA_COLUMNS = 2
        const val MEDIA_SEEK_TOUCH_TOP_DP = 12f
        const val MEDIA_SEEK_TOUCH_BOTTOM_DP = 25f
        const val GRID_GAP_DP = 6f
        const val HALF_DIVISOR = 2f
        const val CHIP_GAP_SHRINK_DIVISOR = 4f
        const val PLAIN_HEIGHT_DP = 112f
        const val MIN_HEIGHT_DP = 68f
    }
}

internal fun includeCameraInBounds(bounds: RectF, geometry: IslandGeometry, clearance: Float) {
    val x = geometry.cameraCenterX.toFloat()
    val y = geometry.cameraCenterY.toFloat()
    bounds.set(
        minOf(bounds.left, x - clearance).coerceAtLeast(0f),
        minOf(bounds.top, y - clearance).coerceAtLeast(0f),
        maxOf(bounds.right, x + clearance).coerceAtMost(geometry.screenWidthPx.toFloat()),
        maxOf(bounds.bottom, y + clearance).coerceAtMost(geometry.screenHeightPx.toFloat()),
    )
}
