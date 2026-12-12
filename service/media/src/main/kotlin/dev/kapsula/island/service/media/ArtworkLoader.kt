package dev.kapsula.island.service.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Future
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Загрузка обложки (06 §3.4): один запрос в память, без дискового кэша и без облака;
 * только http(s), таймаут 5 с, чтение не более 2 МБ. Результат кладётся в [onLoaded].
 */
class ArtworkLoader(
    private val onLoaded: (String, Bitmap?) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val executor = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue())
    private var request: Future<*>? = null
    private var generation = 0L
    private var currentUri: String? = null

    // Only the worker does I/O. All selection and delivery belongs to the main thread.
    fun load(uri: String?) {
        if (executor.isShutdown || currentUri == uri) return
        clear()
        if (uri == null || !(uri.startsWith("https://") || uri.startsWith("http://"))) return
        currentUri = uri
        val token = generation
        request = executor.submit {
            val bitmap = runCatching { fetch(uri) }
                .onFailure { Log.w(TAG, it.javaClass.simpleName) }
                .getOrNull()
            main.post {
                if (generation != token) return@post
                if (bitmap == null) currentUri = null else onLoaded(uri, bitmap)
            }
        }
    }

    fun clear() {
        generation++
        currentUri = null
        request?.cancel(true)
        executor.queue.clear()
        request = null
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
        return try {
            if (connection.contentLengthLong > MAX_BYTES) null else connection.inputStream.use(::decodeLimited)
        } finally {
            connection.disconnect()
        }
    }

    private fun decodeLimited(stream: InputStream): Bitmap? {
        val bytes = readArtwork(stream, MAX_BYTES) ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        val longest = maxOf(options.outWidth, options.outHeight)
        require(longest > 0)
        check(!Thread.currentThread().isInterrupted)
        options.inJustDecodeBounds = false
        options.inSampleSize = artworkSample(longest)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private companion object {
        const val TAG = "KapsulaArtwork"
        const val TIMEOUT_MS = 5_000
        const val MAX_BYTES = 2 * 1024 * 1024
    }
}

internal fun artworkSample(longest: Int): Int {
    var sample = 1
    while (longest > MAX_EDGE * sample.toLong()) sample *= 2
    return sample
}

internal fun readArtwork(stream: InputStream, limit: Int): ByteArray? {
    var bytes = ByteArray(minOf(DEFAULT_BUFFER_SIZE, limit))
    var total = 0
    while (total < limit) {
        if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException()
        if (total == bytes.size) bytes = bytes.copyOf(minOf(limit, total * 2))
        val read = stream.read(bytes, total, bytes.size - total)
        if (read <= 0) break
        total += read
    }
    if (total == 0 || (total == limit && stream.read() != -1)) return null
    return if (total == bytes.size) bytes else bytes.copyOf(total)
}

private const val MAX_EDGE = 512
