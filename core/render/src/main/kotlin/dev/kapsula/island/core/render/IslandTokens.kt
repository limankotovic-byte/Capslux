package dev.kapsula.island.core.render

/**
 * Токены острова из дизайн-системы (08 §1, §3, §4). Цвета — факты из ТЗ,
 * графика рисуется своя. Альфа фона капсулы в ТЗ помечена UNKNOWN —
 * значение подобрано визуально и вынесено сюда единственной точкой правды.
 */
object IslandTokens {
    /** Фон капсулы/карточки: почти чёрный, полупрозрачный (08 §1, точная альфа UNKNOWN). */
    val SURFACE: Int = 0xE60C0B10.toInt()

    /** Непрозрачная основа фона: «Прозрачность фона» из настроек задаёт альфу поверх неё. */
    val SURFACE_SOLID: Int = 0xFF0C0B10.toInt()

    /** Контур: #D8BDF8 при 14 % прозрачности (08 §1, VERIFIED). */
    const val OUTLINE: Int = 0x24D8BDF8

    /** Контур без прозрачности — полоса прогресса медиа. */
    val OUTLINE_SOLID: Int = 0xFFD8BDF8.toInt()

    val TEXT_PRIMARY: Int = 0xFFF3E8FC.toInt()

    val TEXT_SECONDARY: Int = 0xFFC9B4DA.toInt()

    /** Акцент значка-заглушки (пример акцента алерта из 08 §1). */
    val ACCENT: Int = 0xFF8AD5A6.toInt()

    // Размеры (08 §3: 1dp = density px; текст — sp, множитель тот же density).
    const val OUTLINE_WIDTH_DP = 0.3f
    const val CARD_MARGIN_DP = 20f
    const val CARD_HEIGHT_DP = 112f
    const val CARD_GAP_DP = 8f
    const val CAMERA_CARD_GAP_DP = 4f
    const val CAMERA_CARD_HEADER_DP = 57f
    const val CARD_MAX_RADIUS_DP = 30f
    const val CARD_PADDING_DP = 16f
    /** Воздух под последней строкой карточки: чипы не липнут к скруглённому краю. */
    const val CARD_BOTTOM_PADDING_DP = 10f
    /** Насколько заголовок выше, если под ним есть вторая строка (подпись источника). */
    const val HEADER_SUBTITLE_EXTRA_DP = 12f
    const val TITLE_SP = 16f
    const val SUBTITLE_SP = 13f
    const val VALUE_SP = 30f
    const val PILL_TEXT_SP = 12f
    const val ICON_RADIUS_DP = 4f
    const val ICON_GAP_DP = 8f
    const val COMPACT_GLYPH_DP = 16f
    const val MAX_COMPACT_LABEL_DP = 116f
    const val MIN_EVENT_ROOM_DP = 48f
    const val TAP_INFLATE_DP = 12f
    const val PROGRESS_HEIGHT_DP = 4f
    /** Своя строка под дорожку прогресса: она не должна ложиться на кнопки. */
    const val PROGRESS_ROW_DP = 18f
    /** Time labels under draggable music progress without interfering with playback buttons. */
    const val MEDIA_PROGRESS_ROW_DP = 42f
    /** Separate decorative neon waveform between music header and seekbar. */
    const val MEDIA_WAVEFORM_ROW_DP = 33f
    const val MESSAGE_BODY_DP = 82f
    const val MESSAGE_LINES_MAX = 3
    const val DETAIL_ROW_DP = 30f
    const val DETAIL_MAX_ROWS = 4
    const val TRANSFER_PROGRESS_ROW_DP = 42f
    /** Stopwatch and countdown own a substantial dial above provider-owned actions. */
    const val CLOCK_DIAL_ROW_DP = 162f
    const val CLOCK_ACTION_ROW_DP = 42f
    const val CLOCK_ACTION_GAP_DP = 8f
    const val CLOCK_DIAL_WIDTH_SHARE = 0.56f
    const val CLOCK_ACTION_LEFT_SHARE = 0.59f
    const val CLOCK_DIAL_VERTICAL_MARGIN_DP = 14f
    const val MEDIA_WAVEFORM_HORIZONTAL_INSET_DP = 5f
    const val TRANSFER_PROGRESS_OFFSET_DP = 22f
    /** Отступ дорожки прогресса от конца текста заголовка. */
    const val PROGRESS_TOP_DP = 2f
    const val ARTWORK_SIZE_DP = 48f

    // Раскрытая карточка с управлением (04 §2): слайдеры, чипы, шеврон.
    const val SLIDER_ROW_DP = 42f
    const val SLIDER_LABEL_OFFSET_DP = 14f
    const val SLIDER_LABEL_SP = 12f
    const val CHIP_ROW_DP = 42f
    const val CONTROL_GRID_ROW_DP = 65f
    const val PRIMARY_TRACK_HEIGHT_DP = 6f
    const val VOLUME_TRACK_HEIGHT_DP = 14f
    const val CHEVRON_ZONE_DP = 40f
    const val CHEVRON_SIZE_DP = 9f
    const val CHIP_HEIGHT_DP = 28f
    const val CHIP_GAP_DP = 8f
    const val CHIP_PADDING_DP = 12f
    const val CHIP_TEXT_SP = 12f

    // Карточка поиска (05 §4.1, P-6): строка ввода и строки результатов.
    const val SEARCH_QUERY_DP = 44f
    const val SEARCH_ROW_DP = 54f
    const val SEARCH_ICON_DP = 16f
    const val SEARCH_ICON_GAP_DP = 20f
    const val SEARCH_MAX_ROWS = 4
    const val SEARCH_RESULT_SP = 15f
    const val SEARCH_HINT_SP = 12f

    // Лирика в медиа-карточке (05 §2): две строки под исполнителем.
    const val LYRICS_LINE_DP = 22f
    const val LYRICS_MAX_LINES = 2

    // Карточка, отданная виджету (05 §4.1, P-4): высота области под виджет.
    /** Высота области виджета: около 2 клеток сетки, под неё провайдер строит разметку. */
    const val WIDGET_HEIGHT_DP = 148f

    // Вторая капсула (02 §4.4, P-2).
    const val COMPANION_RING_WIDTH_DP = 2f
    const val COMPANION_BEARD_DP = 6f
    const val COMPANION_TEXT_SP = 9f
    /** Блик по дорожке прогресса: медленный проход, не мигание. */
    const val PROGRESS_SHEEN_PERIOD_MS = 2_400L
    const val COMPANION_TEXT_GAP_DP = 6f

    /** Минимальный боковой отступ содержимого внутри второй доли. */
    const val COMPANION_PADDING_DP = 7f
    /** Сколько места внутри доли отдаём короткому значению («62 %»). */
    const val COMPANION_MAX_TEXT_DP = 36f
    /** Тонкая линия прогресса по нижнему краю доли. */
    const val COMPANION_LINE_DP = 2.2f
    const val COMPANION_LINE_INSET_DP = 6f
    /** Кнопка-кружок управления музыкой. */
    const val MEDIA_BUTTON_DP = 36f
    const val MEDIA_BUTTON_GAP_DP = 22f
    /** Насколько старое значение уезжает вверх, пока новое встаёт на его место. */
    const val VALUE_SWAP_SHIFT_DP = 5f
}
