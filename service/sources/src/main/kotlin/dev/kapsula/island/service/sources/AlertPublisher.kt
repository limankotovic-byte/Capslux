package dev.kapsula.island.service.sources

import dev.kapsula.island.core.model.AlertResolver
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.common.log.KapsulaLog

/**
 * Публикация события алерта с учётом настроек: выключенные оповещения не показываются,
 * длительность/акцент берутся из конфигурации, «долгие» события не скрываются таймером.
 *
 * Название по умолчанию приходит из [defaultTitle] (в приложении — локализованное
 * через `AlertTitles`); если провайдера нет или он вернул null, берётся английское имя
 * из каталога. Явный [publish] title источника всегда сильнее.
 */
class AlertPublisher(
    private val settingsProvider: () -> KapsulaSettings,
    private val defaultTitle: (IslandKind) -> String?,
) {

    /** Публикатор без локализации: название по умолчанию — английское имя из каталога. */
    constructor(settingsProvider: () -> KapsulaSettings) : this(settingsProvider, { null })

    /** @return true, если событие было опубликовано (алерт включён). */
    fun publish(
        kind: IslandKind,
        title: String? = null,
        subtitle: String = "",
        value: String = "",
        sticky: Boolean = false,
        artworkUri: String? = null,
        active: Boolean? = null,
    ): Boolean {
        val resolved = AlertResolver.resolve(kind, settingsProvider())
        if (resolved == null || !resolved.enabled) return false
        KapsulaLog.d("$TAG.${resolved.descriptor.kind.id}", "published")
        IslandEventBus.publish(
            IslandEvent(
                kind = kind,
                title = title ?: defaultTitle(kind) ?: resolved.descriptor.title,
                subtitle = subtitle.ifEmpty { resolved.descriptor.defaultSubtitle },
                value = value,
                accentColorArgb = resolved.accentColorArgb,
                durationMs = resolved.durationMs,
                sticky = resolved.descriptor.sticky || sticky,
                artworkUri = artworkUri,
                active = active,
            ),
        )
        return true
    }

    private companion object {
        const val TAG = "KapsulaEvents"
    }
}
