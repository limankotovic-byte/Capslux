package dev.kapsula.island.service.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Загрузка обложки (06 §3.4): один запрос в память, без дискового кэша и без облака;
 * только http(s), таймаут 5 с, чтение не более 2 МБ. Результат кладётся в [onLoaded].
 */
class ArtworkLoader(
    private val onLoaded: (String, Bitmap?) -> Unit,
) {
    private val executor = Executors.newSingleThreadExecutor()

    private var currentUri: String? = null
    private var currentBitmap: Bitmap? = null

    /** Уже загруженная обложка для URI (или null, если ещё грузится/недоступна). */
    fun cached(uri: String?): Bitmap? =
        if (uri != null && uri == currentUri) currentBitmap else null

    fun load(uri: String?) {
        when {
            uri.isNullOrBlank() -> clear()
            uri == currentUri -> Unit
            !isHttpUri(uri) -> clear()
            else -> download(uri)
        }
    }

    private fun isHttpUri(uri: String): Boolean =
        uri.startsWith("https://") || uri.startsWith("http://")

    private fun download(uri: String) {
        currentUri = uri
        currentBitmap = null
        executor.execute {
            val bitmap = runCatching { fetch(uri) }
                .onFailure { Log.w(TAG, "обложка недоступна: ${it.message}") }
                .getOrNull()
            if (uri == currentUri) {
                currentBitmap = bitmap
                onLoaded(uri, bitmap)
            }
        }
    }

    fun clear() {
        currentUri = null
        currentBitmap = null
    }

    fun shutdown() {
        clear()
        executor.shutdownNow()
    }

    private fun fetch(uri: String): Bitmap? {
        val connection = (URL(uri).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
        }
        return connection.inputStream.use { stream -> decodeLimited(stream) }
    }

    /** Читает не больше [MAX_BYTES], затем декодирует — защита от огромных картинок. */
    private fun decodeLimited(stream: InputStream): Bitmap? {
        val bytes = ByteArray(MAX_BYTES)
        var total = 0
        while (total < MAX_BYTES) {
            val read = stream.read(bytes, total, CHUNK_BYTES)
            if (read <= 0) break
            total += read.coerceAtMost(MAX_BYTES - total)
        }
        return if (total <= 0) null else BitmapFactory.decodeByteArray(bytes, 0, total)
    }

    private companion object {
        const val TAG = "KapsulaArtwork"
        const val TIMEOUT_MS = 5_000
        const val MAX_BYTES = 2 * 1024 * 1024
        const val CHUNK_BYTES = 64 * 1024
    }
}
