package dev.kapsula.island.core.model

/** Разрешение, без которого алерт работает в урезанном виде или не работает (07 §1). */
enum class AlertPermission {
    FINE_LOCATION,
    BLUETOOTH_CONNECT,
    NOTIFICATION_POLICY,
    READ_MEDIA_IMAGES,
    PHONE_STATE,
}

/**
 * Описание одного оповещения каталога (05 §1). Каталог — данные, кода на алерт нет:
 * источники событий (модуль `sources`) присылают [IslandKind], а показ настраивается через
 * [AlertConfig]. Лимита слотов нет ни в модели, ни в движке (F-11).
 */
data class AlertDescriptor(
    val kind: IslandKind,
    val group: AlertGroup,
    val title: String,
    val defaultSubtitle: String = "",
    val defaultDurationMs: Long = AlertCatalog.DEFAULT_DURATION_MS,
    val permission: AlertPermission? = null,
    /** Долгое событие (медиа, live) — не скрывается по таймеру. */
    val sticky: Boolean = false,
    /** В оригинале по умолчанию были включены четыре алерта (05 §1); остальные — по желанию. */
    val defaultEnabled: Boolean = false,
)
