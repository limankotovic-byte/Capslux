package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.NotificationCard
import dev.kapsula.island.core.model.OngoingClock

/**
 * Содержимое острова: то, что рисуется в капсуле и карточке.
 * Приходит из событий каталога (S2) или из живого превью настроек (S3).
 */
data class IslandContent(
    val title: String = "",
    val subtitle: String = "",
    val value: String = "",
    /** Акцент алерта (ARGB); null — цвет по умолчанию из токенов. */
    val accentColorArgb: Long? = null,
    /** Обложка медиа (рисуется в раскрытой карточке). */
    val artwork: android.graphics.Bitmap? = null,
    /** Прогресс воспроизведения 0...1; null — полосы прогресса нет. */
    val progress: Float? = null,
    /** Only an eligible media session can make the progress track draggable. */
    val mediaSeekable: Boolean = false,
    val mediaPositionMs: Long? = null,
    val mediaDurationMs: Long? = null,
    val mediaPlaybackSpeed: Float = 0f,
    val mediaSnapshotUptimeMs: Long? = null,
    /** Дорожки-слайдеры раскрытой карточки (04 §2: уровень, вторая дорожка с маркером). */
    val sliders: List<IslandSlider> = emptyList(),
    /** Чипы действий под слайдерами (04 §2: «Без звука», «Вибрация», «Вывод»). */
    val chips: List<IslandChip> = emptyList(),
    /** Шеврон «развернуть ещё» справа от слайдеров (04 §2). */
    val expandable: Boolean = false,
    val controlsExpanded: Boolean = false,
    val controlGrid: Boolean = false,
    /** Режим поиска на раскрытой карточке (05 §4.1, P-6); null — карточка события. */
    val search: SearchContent? = null,
    /** Строки лирики для карточки (05 §2); пусто — лирики нет. */
    val lyricsLines: List<String> = emptyList(),
    /** Индекс звучащей строки; -1 — лирика без синхронизации. */
    val lyricsIndex: Int = -1,
    val glyph: IslandGlyph = IslandGlyph.DOT,
    /** Медиа играет прямо сейчас: компактная капсула показывает эквалайзер. */
    val playing: Boolean = false,
    val chargingVisual: Boolean? = null,
    val chargeLevel: Float? = null,
    val kind: IslandKind? = null,
    val active: Boolean? = null,
    val transfer: FileTransfer? = null,
    val notificationCard: NotificationCard? = null,
    /** One live clock dial for countdown/stopwatch notifications. */
    val clock: OngoingClock? = null,
    val messageBody: String? = null,
    /** Optional read-only, structured metadata; rendered below the header. */
    val details: List<IslandDetail> = emptyList(),
) {
    val compactLabel: String get() {
        if (kind?.id == "message_telegram" || kind?.id == "notification") {
            val body = messageBody?.takeIf { it.isNotBlank() } ?: subtitle
            if (body.isNotBlank() && body != title) return "$title · $body"
        }
        return value.ifBlank { title }
    }

    /** Замена значения слайдера — для живого перетаскивания без пересоздания контента. */
    fun withSliderValue(
        id: String,
        value: Float,
    ): IslandContent = copy(
        sliders = sliders.map { if (it.id == id) it.copy(value = value.coerceIn(0f, 1f)) else it },
    )

    fun withChipSelected(
        id: String,
        selected: Boolean,
    ): IslandContent = copy(
        chips = chips.map { if (it.id == id) it.copy(selected = selected) else it },
    )
}

data class IslandDetail(
    val label: String,
    val value: String,
)

/**
 * Слайдер карточки (04 §2). [secondary] — вторая, тонкая дорожка с маркером
 * (в карточке громкости рядом с уровнем медиа виден уровень звонка).
 */
data class IslandSlider(
    val id: String,
    val value: Float,
    val label: String = "",
)

/** Чип-действие карточки: [selected] подсвечивает включённое состояние. */
data class IslandChip(
    val id: String,
    val label: String,
    val selected: Boolean = false,
    /** Значок вместо текста: кнопки управления музыкой читаются и без подписи. */
    val icon: IslandGlyph? = null,
    val row: Int = 0,
)

/** Идентификаторы чипов карточки громкости и медиа (04 §2). */
object IslandChipIds {
    const val MUTE = "mute"
    const val VIBRATE = "vibrate"
    const val OUTPUT = "output"
    const val PLAY_PAUSE = "play_pause"
    const val NEXT = "next"
    const val PREVIOUS = "previous"
    const val EXPAND_MORE = "expand_more"
    const val TORCH = "torch"
    const val SYSTEM_TOGGLE_SETTINGS = "system_toggle_settings"
    const val WIFI_PANEL = "wifi_panel"
    const val WIFI_SETTINGS = "wifi_settings"
    const val VPN_OPEN = "vpn_open"
    const val VPN_PROBE = "vpn_probe"
    const val NOTIFICATION_OPEN = "notification_open"
    const val NOTIFICATION_READ = "notification_read"
    const val TRANSFER_OPEN = "transfer_open"
    const val TRANSFER_PAUSE = "transfer_pause"
    const val TRANSFER_RESUME = "transfer_resume"
    const val TRANSFER_CANCEL = "transfer_cancel"
    const val ONGOING_STOP = "ongoing_stop"
    const val ONGOING_ADD_MINUTE = "ongoing_add_minute"
    const val ONGOING_LAP = "ongoing_lap"
    const val ONGOING_RESET = "ongoing_reset"
    const val ONGOING_ANSWER = "ongoing_answer"
    const val ONGOING_DECLINE = "ongoing_decline"
    const val ONGOING_END = "ongoing_end"
    const val ONGOING_MUTE = "ongoing_mute"
    const val ONGOING_UNMUTE = "ongoing_unmute"
    // Скриншот-карточка (05 §2): действия с последним снимком экрана.
    const val SHARE = "screenshot_share"
    const val COPY = "screenshot_copy"
    const val EDIT = "screenshot_edit"
    const val DELETE = "screenshot_delete"
}

/**
 * Содержимое карточки поиска (05 §4.1, P-6): только найденные варианты.
 * Текст запроса показывает поле ввода окна оверлея: у него есть курсор и IME,
 * а у канвы — нет.
 */
data class SearchContent(
    /** Совпадения сверху вниз; первое — ближайшее, оно же запускается по «Поиск». */
    val results: List<SearchHit> = emptyList(),
)

/** Найденный вариант: что показать и что запустить по касанию. */
data class SearchHit(
    val id: String,
    val title: String,
    val subtitle: String,
)

/** Идентификаторы слайдеров карточки. */
object IslandSliderIds {
    const val VOLUME = "volume"
    const val RINGER = "ringer"
    const val ALARM = "alarm"
    const val NOTIFICATIONS = "notifications"
    const val MEDIA_PROGRESS = "media_progress"
}
