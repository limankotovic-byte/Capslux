package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/**
 * Виджет, который остров показывает на раскрытой карточке (05 §4.1, P-4; F-14).
 * Хранится один id: оригинал тоже держал в prefs `island_widget_ids`, а нам нужен
 * ровно один виджет на карточке.
 */
@Serializable
data class WidgetSettings(
    /** id из `AppWidgetHost.allocateAppWidgetId()` или [NO_WIDGET], если выбора нет. */
    val appWidgetId: Int = NO_WIDGET,
) {
    companion object {
        /** «Виджета нет»: система выдаёт только неотрицательные id, -1 свободна как признак. */
        const val NO_WIDGET: Int = -1
    }
}
