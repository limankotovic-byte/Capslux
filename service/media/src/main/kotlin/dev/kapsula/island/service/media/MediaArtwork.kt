package dev.kapsula.island.service.media

import android.graphics.Bitmap

/**
 * Обложка текущего трека в памяти: одна картинка, без дискового кэша (06 §3.4).
 * Оверлей запрашивает её по URI, чтобы модель событий не зависела от Android-типов.
 */
object MediaArtwork {

    @Volatile
    private var uri: String? = null

    @Volatile
    private var bitmap: Bitmap? = null

    fun update(uri: String?, bitmap: Bitmap?) {
        this.uri = uri
        this.bitmap = bitmap
    }

    fun bitmapFor(uri: String?): Bitmap? = if (uri != null && uri == this.uri) bitmap else null

    fun clear() = update(null, null)
}
