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
    private var enabled = false
    private var cached: MediaInfo? = null
    private var trackId = ""

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (enabled) start() else detach()
    }

    private val presentation = MediaPresentation()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
        if (enabled) bind(sessions.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            refresh()
        }

        override fun onExtrasChanged(extras: android.os.Bundle?) {
            refresh()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrent()
        }
    }

    private fun start() {
        runCatching {
            val sessionManager = manager ?: return
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            bind(sessionManager.getActiveSessions(listenerComponent).orEmpty())
        }.onFailure { Log.w(TAG, "медиа-сессии недоступны: ${it.javaClass.simpleName}") }
    }

    fun stop() {
        enabled = false
        detach()
        artworkLoader.shutdown()
    }

    private fun detach() {
        runCatching { manager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        controllers.forEach { runCatching { it.unregisterCallback(controllerCallback) } }
        controllers = emptyList()
        clear()
    }

    /** Перечитать текущую сессию (после изменения уведомлений). */
    fun refresh() {
        cached = null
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
        cached = null
        controllers = sessions
        sessions.forEach { runCatching { it.registerCallback(controllerCallback) } }
        publishCurrent()
    }

    private fun publishCurrent() {
        if (enabled) publishSelected()
    }

    private fun publishSelected() {
        val controller = currentController()
        val playback = controller?.playbackState
        if (controller == null || playback?.state == PlaybackState.STATE_STOPPED) return clear()
        if (controller.sessionToken != selectedSession) cached = null
        selectedSession = controller.sessionToken
        val base = cached ?: readTrack(controller)?.also { cached = it } ?: return clear()
        val uri = base.artworkUri
        artworkLoader.load(uri)
        val info = base.copy(
            positionMs = extrapolatedPosition(playback).coerceIn(0L, base.durationMs.coerceAtLeast(0L)),
            playing = playback?.state == PlaybackState.STATE_PLAYING,
        )
        val event = mediaEvent(info, playback, uri, trackId)
        publishHalo(controller, playback, info.durationMs, trackId, event)
        IslandEventBus.publish(event)
    }

    private fun readTrack(controller: MediaController): MediaInfo? {
        val metadata = controller.metadata ?: return null
        val info = MediaMetadataMapper(metadataReader(metadata)).toMediaInfo(controller.packageName)
        trackId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty().ifBlank { info.title }
        if (MediaArtwork.bitmapFor(info.artworkUri) == null) MediaArtwork.clear()
        return info.takeIf { it.title.isNotEmpty() }?.copy(lyrics = MediaLyrics.read(metadata, controller))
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
        durationMs: Long,
        trackId: String,
        event: IslandEvent,
    ) {
        val now = SystemClock.elapsedRealtime()
        val duration = durationMs.takeIf { it > 0L }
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
        cached = null
        artworkLoader.clear()
        MediaArtwork.clear()
        IslandEventBus.clear(MEDIA_KIND)
    }

    companion object {
        private const val TAG = "KapsulaMediaSource"

        val MEDIA_KIND: IslandKind = IslandKind("media")

    }
}
