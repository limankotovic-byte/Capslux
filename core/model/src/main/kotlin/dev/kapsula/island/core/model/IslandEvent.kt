package dev.kapsula.island.core.model

/**
 * Событие острова в рантайме: то, что показывается в капсуле и карточке.
 * Приходит из модуль `sources`, медиа-источника или прослушивателя уведомлений (06 §3.6).
 */
data class IslandEvent(
    val kind: IslandKind,
    val title: String,
    val subtitle: String = "",
    val value: String = "",
    /** Акцент алерта (из настроек или по умолчанию каталога). */
    val accentColorArgb: Long? = null,
    /** Длительность показа; null — взять из настроек алерта. */
    val durationMs: Long? = null,
    /** Событие живёт долго (медиа, таймеры) и не скрывается автоматически (05 §2). */
    val sticky: Boolean = false,
    /** URI обложки медиа — картинку отдаёт медиа-слой, модель остаётся Android-независимой. */
    val artworkUri: String? = null,
    /** Медиа играет прямо сейчас (компактная капсула показывает эквалайзер). */
    val playing: Boolean = false,
    /** Прогресс воспроизведения 0…1 (медиа). */
    val progress: Float? = null,
    /** Media position and duration; never synthesized from stale transfer percentages. */
    val mediaPositionMs: Long? = null,
    val mediaDurationMs: Long? = null,
    val mediaSeekable: Boolean = false,
    val mediaPlaybackSpeed: Float = 0f,
    val mediaSnapshotUptimeMs: Long? = null,
    /** Строки лирики в порядке воспроизведения (05 §2); пусто — лирики нет. */
    val lyrics: List<String> = emptyList(),
    /** Индекс звучащей строки; -1 — лирика без синхронизации. */
    val lyricsIndex: Int = -1,
    /** Обновляет уже видимую карточку, но не показывает новый остров. */
    val updateOnly: Boolean = false,
    /** Подтверждённое источником состояние двоичного переключателя. */
    val active: Boolean? = null,
    val transfer: FileTransfer? = null,
    val notificationCard: NotificationCard? = null,
    /** Provider-owned stopwatch or countdown, never a synthetic timer. */
    val clock: OngoingClock? = null,
)
