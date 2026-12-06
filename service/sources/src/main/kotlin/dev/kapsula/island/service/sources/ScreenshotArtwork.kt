package dev.kapsula.island.service.sources

import android.graphics.Bitmap

/**
 * Превью последнего скриншота в памяти (05 §2): карточка показывает снимок и действия
 * с ним. Как и обложка медиа, картинка живёт только в памяти и никуда не сохраняется.
 */
object ScreenshotArtwork {

    @Volatile
    private var uri: String? = null

    @Volatile
    private var bitmap: Bitmap? = null

    fun update(
        uri: String?,
        bitmap: Bitmap?,
    ) {
        this.uri = uri
        this.bitmap = bitmap
    }

    fun bitmapFor(uri: String?): Bitmap? = if (uri != null && uri == this.uri) bitmap else null

    fun lastUri(): String? = uri

    fun clear() = update(null, null)
}
