package dev.kapsula.island.service.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.util.Log
import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.LyricLine
import dev.kapsula.island.core.model.MusicHaloState

/**
 * Медиа-источник (06 §3.4): читает активные медиа-сессии, отдаёт название/исполнителя/обложку/
 * прогресс на остров и управляет воспроизведением. Работает только когда включён наш
 * прослушиватель уведомлений — другого доступа к сессиям у приложения нет.
 */
@Suppress("TooManyFunctions") // Одна выбранная сессия для медиапилюли, управления и Halo.
class MediaSource(
    context: Context,
    private val listenerComponent: ComponentName,
) {
    private val context: Context = context.applicationContext

    private val manager: MediaSessionManager? = context.getSystemService(MediaSessionManager::class.java)

    private val artworkLoader = ArtworkLoader { uri, bitmap ->
        MediaArtwork.update(uri, bitmap)
        publishCurrent()
    }

    private var controllers: List<MediaController> = emptyList()
    private var selectedSession: android.media.session.MediaSession.Token? = null
    private var lastUri: String? = null
    private val presentation = MediaPresentation()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
        bind(sessions.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishCurrent()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrent()
        }
    }

    fun start() {
        runCatching {
            val sessionManager = manager ?: return
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            bind(sessionManager.getActiveSessions(listenerComponent).orEmpty())
        }.onFailure { Log.w(TAG, "медиа-сессии недоступны: ${it.message}") }
    }

    fun stop() {
        runCatching { manager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        controllers.forEach { runCatching { it.unregisterCallback(controllerCallback) } }
        controllers = emptyList()
        artworkLoader.shutdown()
        clear()
    }

    /** Перечитать текущую сессию (после изменения уведомлений). */
    fun refresh() {
        publishCurrent()
    }

    /** Управление воспроизведением (жесты подключаются на S4). */
    enum class Control { PLAY_PAUSE, NEXT, PREVIOUS }

    fun control(action: Control) {
        val controller = currentController() ?: return
        val transport = controller.transportControls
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
    }

    fun seekTo(positionMs: Long) {
        currentController()?.transportControls?.seekTo(positionMs)
    }

    private fun bind(sessions: List<MediaController>) {
        controllers.forEach { runCatching { it.unregisterCallback(controllerCallback) } }
        controllers = sessions
        sessions.forEach { runCatching { it.registerCallback(controllerCallback) } }
        publishCurrent()
    }

    private fun publishCurrent() {
        val controller = currentController()
        val metadata = controller?.metadata
        if (controller == null || metadata == null || controller.playbackState?.state == PlaybackState.STATE_STOPPED) {
            KapsulaLog.d(TAG, "media: сессий нет (controllers=${controllers.size})")
            clear()
            return
        }
        selectedSession = controller.sessionToken
        val playback = controller.playbackState
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val extrapolated = extrapolatedPosition(playback)
        val info = MediaMetadataMapper(metadataReader(metadata))
            .toMediaInfo(controller.packageName ?: "")
            .copy(
                positionMs = extrapolated.coerceIn(0L, duration),
                playing = playback?.state == PlaybackState.STATE_PLAYING,
                artwork = MediaArtwork.bitmapFor(artworkUriOf(metadata)),
                lyrics = MediaLyrics.read(metadata, controller),
            )
        if (info.title.isEmpty()) {
            KapsulaLog.d(TAG, "media: пустое название (${controller.packageName})")
            clear()
            return
        }
        val uri = artworkUriOf(metadata)
        if (uri != lastUri) {
            lastUri = uri
            MediaArtwork.clear()
            artworkLoader.load(uri)
        }
        val trackId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty().ifBlank { info.title }
        val event = mediaEvent(info, playback, uri, trackId)
        publishHalo(controller, playback, metadata, trackId, event)
        IslandEventBus.publish(event)
    }

    private fun extrapolatedPosition(playback: PlaybackState?): Long {
        val base = playback?.position ?: 0L
        if (playback?.state != PlaybackState.STATE_PLAYING) return base
        val now = SystemClock.elapsedRealtime()
        val lastUpdate = playback.lastPositionUpdateTime.takeIf { it in 1L..now } ?: now
        val elapsed = (now - lastUpdate).coerceAtLeast(0L)
        return base + (elapsed * playback.playbackSpeed).toLong()
    }

    private fun mediaEvent(
        info: MediaInfo,
        playback: PlaybackState?,
        uri: String?,
        trackId: String,
    ): IslandEvent = IslandEvent(
        kind = MEDIA_KIND,
        title = info.title,
        subtitle = info.artist,
        value = context.getString(
            if (info.playing) R.string.media_state_playing else R.string.media_state_paused,
        ),
        sticky = true,
        artworkUri = uri,
        playing = info.playing,
        progress = if (info.hasProgress) info.progress else null,
        mediaPositionMs = info.positionMs.takeIf { info.hasProgress },
        mediaDurationMs = info.durationMs.takeIf { info.hasProgress },
        mediaSeekable = info.hasProgress &&
            (playback?.actions?.and(PlaybackState.ACTION_SEEK_TO) ?: 0L) != 0L,
        mediaPlaybackSpeed = if (info.playing) playback?.playbackSpeed ?: 1f else 0f,
        mediaSnapshotUptimeMs = SystemClock.uptimeMillis(),
        lyrics = info.lyrics?.lines?.map(LyricLine::text).orEmpty(),
        lyricsIndex = info.lyrics?.indexAt(info.positionMs) ?: -1,
        updateOnly = presentation.updateOnly(info.packageName, trackId, info.playing),
    )

    private fun currentController(): MediaController? {
        val previous = controllers.firstOrNull { it.sessionToken == selectedSession }
        return previous?.takeIf { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: previous ?: controllers.firstOrNull()
    }

    private fun publishHalo(
        controller: MediaController,
        playback: PlaybackState?,
        metadata: MediaMetadata,
        trackId: String,
        event: IslandEvent,
    ) {
        val now = SystemClock.elapsedRealtime()
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).takeIf { it > 0L }
        val key = "flow:media:${controller.packageName}:${controller.sessionToken.hashCode()}:$trackId:$duration"
        val started = HaloEventStore.flow.value.music?.takeIf { it.key == key }?.startedAt ?: now
        HaloEventStore.setMusic(
            MusicHaloState(
                key, controller.packageName, event.playing, playback?.position, duration,
                playback?.lastPositionUpdateTime?.takeIf { it > 0L } ?: now,
                playback?.playbackSpeed ?: 0f, started, event,
            ),
        )
    }

    private fun artworkUriOf(metadata: MediaMetadata): String? =
        MediaMetadataMapper(metadataReader(metadata)).toMediaInfo("").artworkUri

    /** `MediaMetadata` не отдаёт значения универсальным get — читаем по типу ключа. */
    private fun metadataReader(metadata: MediaMetadata): (String) -> Any? = { key ->
        when (key) {
            MediaMetadataMapper.KEY_DURATION, MediaMetadataMapper.KEY_POSITION -> metadata.getLong(key)
            else -> metadata.getString(key)
        }
    }

    private fun clear() {
        presentation.clear()
        selectedSession = null
        HaloEventStore.setMusic(null)
        lastUri = null
        MediaArtwork.clear()
        IslandEventBus.clear(MEDIA_KIND)
    }

    companion object {
        private const val TAG = "KapsulaMediaSource"

        /** Core-событие острова: медиа включено всегда (05 §1, вне каталога из 32 строк). */
        val MEDIA_KIND: IslandKind = IslandKind("media")

    }
}
