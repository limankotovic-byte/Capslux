package dev.kapsula.island.service.sources

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import dev.kapsula.island.core.common.log.KapsulaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext

/**
 * Скриншоты (05 §1): наблюдение за медиатекой. Без разрешения на чтение изображений
 * источник не стартует — алерт остаётся в состоянии «нужно разрешение» (07 §1, UI на S3).
 *
 * Вместе с событием готовится превью снимка и его URI: карточка показывает сам снимок
 * и действия «Поделиться / Копировать / Изменить / Удалить» (05 §2).
 */
class ScreenshotSource(
    private val context: Context,
    private val publisher: AlertPublisher,
) : EventSource {

    override val id: String = "screenshot"

    private var observer: ContentObserver? = null
    private var scope: CoroutineScope? = null
    private var pending: Job? = null
    @Volatile private var lastPublished: Uri? = null
    private var startedAtSeconds: Long = 0L

    override fun start() {
        if (!hasPermission() || observer != null) return
        startedAtSeconds = System.currentTimeMillis() / MILLIS_PER_SECOND
        lastPublished = null
        val workScope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scope = it }
        val contentObserver =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(
                    selfChange: Boolean,
                    uri: Uri?,
                ) {
                    // MediaStore may notify for insertion, thumbnail and final metadata.
                    // Wait for the write burst to settle before showing our own overlay.
                    pending?.cancel()
                    pending = workScope.launch {
                        delay(CAPTURE_SETTLE_MS)
                        publishLatest()
                    }
                }
            }
        runCatching {
            context.contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                contentObserver,
            )
            observer = contentObserver
        }.onFailure { logSourceFailure(TAG, "наблюдение за скриншотами недоступно", it) }
    }

    override fun stop() {
        observer?.let { runCatching { context.contentResolver.unregisterContentObserver(it) } }
        observer = null
        pending?.cancel()
        pending = null
        scope?.cancel()
        scope = null
        ScreenshotArtwork.clear()
    }

    /** Последний снимок: событие публикуется только после того, как превью готово. */
    private suspend fun publishLatest() {
        val latest = latestScreenshot() ?: return
        if (latest.first == lastPublished) return
        val bitmap = loadPreview(latest.first)
        currentCoroutineContext().ensureActive()
        publishIfFresh(latest, bitmap)
    }

    /** Повторная проверка после приостановки: снимок мог быть опубликован другим вызовом. */
    private fun publishIfFresh(latest: Pair<Uri, String>, bitmap: Bitmap?) {
        if (latest.first == lastPublished) return
        lastPublished = latest.first
        ScreenshotArtwork.update(latest.first.toString(), bitmap)
        publisher.publish(
            kind = Signals.screenshot.kind,
            value = latest.second,
            artworkUri = latest.first.toString(),
        )
    }

    private fun latestScreenshot(): Pair<Uri, String>? =
        runCatching {
            val queryArgs =
                android.os.Bundle().apply {
                    putStringArray(
                        android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.Images.Media.DATE_ADDED),
                    )
                    putInt(
                        android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION,
                        android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING,
                    )
                    putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, QUERY_LIMIT)
                }
            context.contentResolver
                .query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(
                        MediaStore.Images.Media._ID,
                        MediaStore.Images.Media.DISPLAY_NAME,
                        MediaStore.Images.Media.RELATIVE_PATH,
                        MediaStore.Images.Media.DATE_ADDED,
                        MediaStore.Images.Media.IS_PENDING,
                    ),
                    queryArgs,
                    null,
                )?.use { cursor ->
                    val now = System.currentTimeMillis() / MILLIS_PER_SECOND
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(COLUMN_ID)
                        val name = cursor.getString(COLUMN_NAME).orEmpty()
                        val path = cursor.getString(COLUMN_PATH).orEmpty()
                        val dateAdded = cursor.getLong(COLUMN_DATE_ADDED)
                        // Ignore unfinished files, old screenshots and ordinary photos.
                        val irrelevant = listOf(
                            cursor.getInt(COLUMN_PENDING) != 0,
                            dateAdded < startedAtSeconds,
                            now - dateAdded > FRESH_CAPTURE_SECONDS,
                            dateAdded > now + 1L,
                        ).any { it }
                        if (irrelevant) continue
                        val candidate =
                            ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id) to name
                        if (isScreenshot(name, path)) return@use candidate
                    }
                    null
                }
        }.getOrNull()

    /** Превью не больше 320 px: карточка маленькая, полноразмерный снимок не нужен. */
    private fun loadPreview(uri: Uri): Bitmap? =
        runCatching {
            context.contentResolver.loadThumbnail(uri, Size(PREVIEW_PX, PREVIEW_PX), null)
        }.getOrElse { failure ->
            KapsulaLog.w(TAG, "превью скриншота не загрузилось", failure)
            decodeSampled(uri)
        }

    private fun decodeSampled(uri: Uri): Bitmap? =
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val sample = (bounds.outWidth / PREVIEW_PX).coerceAtLeast(1)
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
        }.getOrNull()

    private fun isScreenshot(
        name: String,
        path: String,
    ): Boolean =
        SCREENSHOT_HINTS.any { hint ->
            name.contains(hint, ignoreCase = true) || path.contains(hint, ignoreCase = true)
        }

    private fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "KapsulaScreenshotSource"
        const val QUERY_LIMIT = 20
        const val PREVIEW_PX = 320
        const val CAPTURE_SETTLE_MS = 1_500L
        const val FRESH_CAPTURE_SECONDS = 15L
        const val MILLIS_PER_SECOND = 1000L

        /** Индексы колонок из порядкового списка ниже (см. `query`). */
        const val COLUMN_ID = 0
        const val COLUMN_NAME = 1
        const val COLUMN_PATH = 2
        const val COLUMN_DATE_ADDED = 3
        const val COLUMN_PENDING = 4

        val SCREENSHOT_HINTS = listOf("screenshot", "screen_shot", "screenshots", "скриншот")
    }
}
