package dev.kapsula.island.core.model

/** Разрешённые к показу параметры алерта: дефолты каталога + пользовательские правки (06 §4). */
data class ResolvedAlert(
    val descriptor: AlertDescriptor,
    val enabled: Boolean,
    val durationMs: Long,
    val side: IslandSide?,
    val accentColorArgb: Long?,
)

/**
 * Сводит каталог и пользовательские настройки: включён ли алерт, сколько показывать,
 * на какой стороне и с каким акцентом. Чистая логика — покрыта юнит-тестами.
 */
object AlertResolver {
    fun resolve(
        kind: IslandKind,
        settings: KapsulaSettings,
    ): ResolvedAlert? {
        val descriptor = AlertCatalog.find(kind) ?: return null
        val config = settings.alerts.firstOrNull { it.kind == kind }
        return ResolvedAlert(
            descriptor = descriptor,
            enabled = config?.enabled ?: descriptor.defaultEnabled,
            durationMs = config?.durationMs ?: descriptor.defaultDurationMs,
            side = config?.side,
            accentColorArgb = config?.accentColorArgb,
        )
    }

    /** Настройки алерта по умолчанию (для редактора и сброса). */
    fun defaultConfig(descriptor: AlertDescriptor): AlertConfig =
        AlertConfig(
            kind = descriptor.kind,
            enabled = descriptor.defaultEnabled,
            durationMs = descriptor.defaultDurationMs,
        )
}
