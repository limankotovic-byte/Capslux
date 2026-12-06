package dev.kapsula.island.service.media

import android.graphics.Bitmap

/**
 * Short-lived in-process avatar thumbnails for notification cards.
 * Never written to disk, DataStore, backup, or logs.
 */
object NotificationArtwork {
    private const val MAX_ITEMS = 8
    private const val PREFIX = "notification:"
    private val thumbnails = LinkedHashMap<String, Bitmap>(MAX_ITEMS, 0.75f, true)

    @Synchronized
    fun put(notificationKey: String, bitmap: Bitmap): String {
        val key = PREFIX + notificationKey
        thumbnails[key] = bitmap
        while (thumbnails.size > MAX_ITEMS) {
            val oldest = thumbnails.keys.first()
            thumbnails.remove(oldest)
        }
        return key
    }

    @Synchronized
    fun bitmapFor(uri: String): Bitmap? = thumbnails[uri]

    @Synchronized
    fun remove(notificationKey: String) {
        thumbnails.remove(PREFIX + notificationKey)
    }

    @Synchronized
    fun clear() {
        thumbnails.clear()
    }
}
