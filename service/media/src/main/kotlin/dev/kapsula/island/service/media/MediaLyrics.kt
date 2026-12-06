package dev.kapsula.island.service.media

import android.media.MediaMetadata
import android.media.session.MediaController
import dev.kapsula.island.core.model.Lyrics
import dev.kapsula.island.core.model.LyricsParser

/**
 * Лирика из метаданных плеера (05 §2). Плееры кладут её в extras метаданных или
 * extras сессии; читаем только общие ключи, ничего не сохраняем и не отправляем.
 */
internal object MediaLyrics {

    private val KEYS = listOf("lyrics", "LYRICS", "android.media.metadata.LYRICS")

    fun read(
        metadata: MediaMetadata,
        controller: MediaController,
    ): Lyrics? {
        val metadataExtras = metadata.description.extras
        val sessionExtras = runCatching { controller.extras }.getOrNull()
        val raw =
            KEYS.firstNotNullOfOrNull { key ->
                metadataExtras?.getCharSequence(key)?.toString()?.takeIf(String::isNotBlank)
                    ?: sessionExtras?.getCharSequence(key)?.toString()?.takeIf(String::isNotBlank)
            }
        return LyricsParser.parse(raw)
    }
}
