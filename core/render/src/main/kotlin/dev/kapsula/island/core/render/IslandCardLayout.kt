package dev.kapsula.island.core.render

import android.graphics.RectF

/**
 * Геометрия раскрытой карточки в пикселях экрана (04 §2): где сам прямоугольник,
 * где дорожки слайдеров, где чипы и шеврон «развернуть ещё».
 *
 * Рендер и обработка касаний используют одну и ту же раскладку, поэтому попадание
 * пальцем всегда совпадает с нарисованным элементом — без «магических» констант в движке.
 */
data class IslandCardLayout(
    val card: RectF,
    val sliders: List<SliderZone> = emptyList(),
    val chips: List<ChipZone> = emptyList(),
    val expandMore: RectF? = null,
    /** Строка прогресса воспроизведения между заголовком и кнопками (музыка). */
    val progress: RectF? = null,
    /** Standalone stopwatch/countdown dial, measured with the same hit-test layout. */
    /** Enlarged touch zone on the real media-progress track, if seek is supported. */
    val mediaSeek: SliderZone? = null,
    /** Строка ввода карточки поиска (05 §4.1, P-6): сюда встаёт поле ввода окна оверлея. */
    val searchQuery: RectF? = null,
    /** Строки результатов поиска сверху вниз (первая — ближайшее совпадение). */
    val searchResults: List<RectF> = emptyList(),
    /** Первая строка карточки начинается ниже камеры, даже если фон её обнимает. */
    val bodyTop: Float = card.top,
    val headerHeight: Float = 0f,
    /** Standalone stopwatch/countdown dial, measured with the same hit-test layout. */
    val clockDial: RectF? = null,
    /** Dedicated visual row, never overlaps controls or header. */
    val hero: RectF? = null,
) {
    fun sliderAt(
        x: Float,
        y: Float,
    ): SliderZone? =
        mediaSeek?.takeIf { it.touchBounds.contains(x, y) }
            ?: sliders.firstOrNull { it.touchBounds.contains(x, y) }

    fun chipAt(
        x: Float,
        y: Float,
    ): ChipZone? = chips.firstOrNull { it.rect.contains(x, y) }

    fun isInsideCard(
        x: Float,
        y: Float,
    ): Boolean = card.contains(x, y)

    /** Номер строки результатов под пальцем или `null`, если промах. */
    fun searchRowAt(
        x: Float,
        y: Float,
    ): Int? = searchResults.indexOfFirst { it.contains(x, y) }.takeIf { it >= 0 }
}

/** Дорожка слайдера: [track] — нарисованная полоса, [touchBounds] — зона попадания пальцем. */
data class SliderZone(
    val id: String,
    val track: RectF,
    val touchBounds: RectF,
) {
    /** Доля 0...1 по координате X внутри дорожки. */
    fun fractionAt(x: Float): Float =
        if (track.width() <= 0f) 0f else ((x - track.left) / track.width()).coerceIn(0f, 1f)
}

/** Чип карточки («Без звука», «Вибрация», «Вывод» — 04 §2). */
data class ChipZone(
    val id: String,
    val rect: RectF,
)
