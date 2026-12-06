package dev.kapsula.island.service.media

import android.graphics.Bitmap
import dev.kapsula.island.core.model.Lyrics

/**
 * Информация о текущем треке (06 §3.4). Собирается из `MediaMetadata` и состояния сессии.
 */
data class MediaInfo(
    val packageName: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUri: String? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val playing: Boolean = false,
    val artwork: Bitmap? = null,
    /** Лирика из метаданных плеера (05 §2). */
    val lyrics: Lyrics? = null,
) {
    val hasProgress: Boolean get() = durationMs > 0L

    val progress: Float
        get() = if (!hasProgress) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

    /** Состояние для журнала; в капсуле показывается переводимая строка из `MediaSource`. */
    val state: String get() = if (playing) "Playing" else "Paused"
}
