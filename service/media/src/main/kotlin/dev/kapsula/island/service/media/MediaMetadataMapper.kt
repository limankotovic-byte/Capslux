package dev.kapsula.island.service.media

/**
 * Ключи `MediaMetadata`, которые нужны острову (06 §3.4).
 * Читаются через лямбду [readKey], чтобы маппер не зависел от android.os.Bundle и тестировался.
 */
class MediaMetadataMapper(private val readKey: (String) -> Any?) {

    fun toMediaInfo(packageName: String): MediaInfo = MediaInfo(
        packageName = packageName,
        title = string(KEY_TITLE),
        artist = string(KEY_ARTIST).ifEmpty { string(KEY_ALBUM_ARTIST) },
        album = string(KEY_ALBUM),
        artworkUri = artworkUri(),
        durationMs = long(KEY_DURATION),
        positionMs = long(KEY_POSITION),
    )

    private fun string(key: String): String = readKey(key)?.toString().orEmpty()

    private fun long(key: String): Long = (readKey(key) as? Long) ?: 0L

    /** Обложка берётся из URI (ART_URI/ALBUM_ART_URI) — её загружает [ArtworkLoader]. */
    private fun artworkUri(): String? = listOf(KEY_ART_URI, KEY_ALBUM_ART_URI, KEY_DISPLAY_ICON_URI)
        .firstNotNullOfOrNull { readKey(it)?.toString()?.takeIf(String::isNotBlank) }

    companion object {
        const val KEY_TITLE = "android.media.metadata.TITLE"
        const val KEY_ARTIST = "android.media.metadata.ARTIST"
        const val KEY_ALBUM_ARTIST = "android.media.metadata.ALBUM_ARTIST"
        const val KEY_ALBUM = "android.media.metadata.ALBUM"
        const val KEY_ART_URI = "android.media.metadata.ART_URI"
        const val KEY_ALBUM_ART_URI = "android.media.metadata.ALBUM_ART_URI"
        const val KEY_DISPLAY_ICON_URI = "android.media.metadata.DISPLAY_ICON_URI"
        const val KEY_DURATION = "android.media.metadata.DURATION"
        const val KEY_POSITION = "android.media.metadata.POSITION"
    }
}
