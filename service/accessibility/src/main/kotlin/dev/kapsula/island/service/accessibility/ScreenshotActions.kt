package dev.kapsula.island.service.accessibility

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.service.sources.ScreenshotArtwork

/**
 * Действия скриншот-карточки (05 §2): поделиться, скопировать, изменить, удалить.
 * Отдельный класс, чтобы контроллер карточки не разрастался, а права доступа
 * к снимку запрашивались у системы в одном месте.
 */
class ScreenshotActions(
    private val context: Context,
) {

    fun share() {
        val uri = uriOrLog("поделиться") ?: return
        val send =
            Intent(Intent.ACTION_SEND)
                .setType(IMAGE_MIME)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser =
            Intent.createChooser(send, context.getString(R.string.accessibility_share_screenshot_title))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }
            .onFailure { KapsulaLog.w(TAG, "не удалось поделиться скриншотом", it) }
    }

    fun copy() {
        val uri = uriOrLog("скопировать") ?: return
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        if (clipboard == null) {
            KapsulaLog.w(TAG, "буфер обмена недоступен")
            return
        }
        runCatching {
            clipboard.setPrimaryClip(
                ClipData.newUri(
                    context.contentResolver,
                    context.getString(R.string.accessibility_screenshot_clip_label),
                    uri,
                ),
            )
        }.onFailure { KapsulaLog.w(TAG, "не удалось скопировать скриншот", it) }
    }

    fun edit() {
        val uri = uriOrLog("изменить") ?: return
        val edit =
            Intent(Intent.ACTION_EDIT)
                .setDataAndType(uri, IMAGE_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(edit) }
            .onFailure {
                // Редактора может не быть — открываем просмотр.
                val view =
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, IMAGE_MIME)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(view) }
                    .onFailure { failure -> KapsulaLog.w(TAG, "не удалось открыть скриншот", failure) }
            }
    }

    fun delete() {
        val uri = uriOrLog("удалить") ?: return
        runCatching { MediaStore.createDeleteRequest(context.contentResolver, listOf(uri)).send() }
            .onFailure { KapsulaLog.w(TAG, "не удалось открыть подтверждение удаления", it) }
    }

    private fun uriOrLog(action: String): Uri? =
        ScreenshotArtwork.lastUri()?.let(Uri::parse).also { uri ->
            if (uri == null) KapsulaLog.w(TAG, "скриншот недоступен: нельзя $action")
        }

    private companion object {
        const val TAG = "KapsulaScreenshotActions"
        const val IMAGE_MIME = "image/*"
    }
}
