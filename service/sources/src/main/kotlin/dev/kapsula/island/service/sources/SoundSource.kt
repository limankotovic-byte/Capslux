package dev.kapsula.island.service.sources

import android.app.NotificationManager
import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/**
 * Звук (05 §1): громкость, режим звонка, «не беспокоить».
 * Будильник приходит из прослушивателя уведомлений (категория ALARM), см. `service/listener`.
 *
 * Громкость слушаем вещанием системы (в SDK имена скрыты, значения стабильные):
 * `EXTRA_VOLUME_STREAM_TYPE` позволяет отличить медиа-громкость от звонковой.
 */
class SoundSource(
    private val context: Context,
    private val publisher: AlertPublisher,
) : EventSource {

    override val id: String = "sound"

    private var lastVolume = UNKNOWN_VOLUME

    /**
     * Громкость: системное вещание `VOLUME_CHANGED_ACTION` приложениям на Android 13 не
     * доставляется, поэтому следим за настройками системы и сравниваем уровень медиапотока —
     * так работают и те ROM, где ключ громкости называется иначе (`volume_music_speaker` и пр.).
     */
    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            publishVolumeIfChanged()
        }
    }

    /** Дублирующий путь: там, где вещание доставляется приложениям, работает быстрее observer-а. */
    private val volumeReceiver = ActionReceiver(context, listOf(VOLUME_CHANGED_ACTION)) { intent ->
        val stream = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
        if (stream != AudioManager.STREAM_MUSIC) return@ActionReceiver
        publishVolumeIfChanged()
    }

    private fun publishVolumeIfChanged() {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (current == lastVolume) return
        lastVolume = current
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        publisher.publish(kind = Signals.volumeChanged.kind, value = percentOf(current, max))
    }

    private var ringerInitialized = false

    private val ringerReceiver = ActionReceiver(context, listOf(AudioManager.RINGER_MODE_CHANGED_ACTION)) { intent ->
        val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
        // Первая доставка — текущий режим при подписке, а не смена.
        if (ringerInitialized) {
            publisher.publish(kind = Signals.ringerChanged.kind, value = ringerLabel(context, mode))
        }
        ringerInitialized = true
    }

    private val dndReceiver = ActionReceiver(
        context,
        listOf(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED),
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return@ActionReceiver
        publisher.publish(
            kind = Signals.dndChanged.kind,
            value = dndLabel(context, manager.currentInterruptionFilter),
        )
    }

    override fun start() {
        // Первое чтение — текущий уровень, а не «изменение»: иначе любая правка системных
        // настроек сразу после запуска показывала бы остров с громкостью (04 §4.4).
        lastVolume = currentVolume()
        runCatching {
            context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver)
        }.onFailure { logSourceFailure(TAG, "наблюдение за громкостью недоступно", it) }
        volumeReceiver.register()
        ringerReceiver.register()
        runCatching { dndReceiver.register() }
            .onFailure { logSourceFailure(TAG, "«не беспокоить» требует разрешения", it) }
    }

    private fun currentVolume(): Int {
        val audio = context.getSystemService(AudioManager::class.java) ?: return UNKNOWN_VOLUME
        return runCatching { audio.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(UNKNOWN_VOLUME)
    }

    override fun stop() {
        runCatching { context.contentResolver.unregisterContentObserver(volumeObserver) }
        volumeReceiver.unregister()
        ringerReceiver.unregister()
        dndReceiver.unregister()
    }

    private fun ringerLabel(context: Context, mode: Int): String = when (mode) {
        AudioManager.RINGER_MODE_SILENT -> context.getString(R.string.sources_ringer_silent)
        AudioManager.RINGER_MODE_VIBRATE -> context.getString(R.string.sources_ringer_vibrate)
        else -> context.getString(R.string.sources_ringer_normal)
    }

    private fun dndLabel(context: Context, filter: Int): String = when (filter) {
        NotificationManager.INTERRUPTION_FILTER_ALL -> context.getString(R.string.sources_dnd_off)
        NotificationManager.INTERRUPTION_FILTER_NONE -> context.getString(R.string.sources_dnd_total_silence)
        NotificationManager.INTERRUPTION_FILTER_ALARMS -> context.getString(R.string.sources_dnd_alarms_only)
        else -> context.getString(R.string.sources_dnd_priority_only)
    }

    private companion object {
        const val TAG = "KapsulaSoundSource"
        const val UNKNOWN_VOLUME = -1
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
    }
}
