package dev.kapsula.island.service.media

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.util.Log

/**
 * Управление активной медиа-сессией по требованию (жесты и чипы карточки, S4).
 *
 * Не держит подписку и не публикует события — берёт текущую сессию на момент вызова.
 * Доступ к сессиям есть только у включённого прослушивателя уведомлений, поэтому
 * компонент собирается по имени класса без зависимости от модуля `service:listener`.
 */
class MediaControls(context: Context) {

    enum class Control { PLAY_PAUSE, NEXT, PREVIOUS }

    private val manager: MediaSessionManager? = context.getSystemService(MediaSessionManager::class.java)
    private val listenerComponent: ComponentName = ComponentName(context, LISTENER_CLASS)

    /** Нет ли активной сессии: карточка и жесты в этом случае ничего не делают. */
    fun hasSession(): Boolean = session() != null

    fun isPlaying(): Boolean = session()?.playbackState?.state == PlaybackState.STATE_PLAYING

    fun control(action: Control): Boolean {
        val controller = session() ?: return false
        val transport = controller.transportControls
        return runCatching {
            when (action) {
                Control.PLAY_PAUSE ->
                    if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                        transport.pause()
                    } else {
                        transport.play()
                    }

                Control.NEXT -> transport.skipToNext()
                Control.PREVIOUS -> transport.skipToPrevious()
            }
            true
        }.onFailure { Log.w(TAG, "медиа-действие недоступно: ${it.message}") }.getOrDefault(false)
    }

    /** Перемотка на долю трека 0...1 (слайдер прогресса в карточке). */
    @Suppress("ReturnCount")
    fun seekToFraction(fraction: Float): Boolean {
        val controller = session() ?: return false
        val state = controller.playbackState ?: return false
        if ((state.actions and PlaybackState.ACTION_SEEK_TO) == 0L || !fraction.isFinite()) return false
        val duration = controller.metadata
            ?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION)
            ?.takeIf { it > 0L } ?: return false
        return runCatching {
            controller.transportControls.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
            true
        }.getOrDefault(false)
    }

    /** Перемотка на [deltaMs] от текущей позиции (жесты «вперёд/назад»). */
    fun seekRelative(deltaMs: Long): Boolean {
        val controller = session()
        val state = controller?.playbackState
        val seekable = state != null && (state.actions and PlaybackState.ACTION_SEEK_TO) != 0L
        return if (!seekable || controller == null || state == null) {
            false
        } else {
            val current = state.position.coerceAtLeast(0L)
            val duration = controller.metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION)
                ?.takeIf { it > 0L }
            val next = (current + deltaMs).coerceAtLeast(0L)
            val target = if (duration != null) next.coerceAtMost(duration) else next
            runCatching {
                controller.transportControls.seekTo(target)
                true
            }.getOrDefault(false)
        }
    }

    /** Prefer the playing session so the scrubber never seeks an unrelated paused player. */
    private fun session(): MediaController? = runCatching {
        val sessions = manager?.getActiveSessions(listenerComponent).orEmpty()
        sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull { it.playbackState?.state != PlaybackState.STATE_STOPPED }
            ?: sessions.firstOrNull()
    }.onFailure { Log.w(TAG, "медиа-сессии недоступны: ${it.message}") }.getOrNull()

    private companion object {
        const val TAG = "KapsulaMediaControls"
        const val LISTENER_CLASS = "dev.kapsula.island.service.listener.KapsulaNotificationListener"
    }
}
