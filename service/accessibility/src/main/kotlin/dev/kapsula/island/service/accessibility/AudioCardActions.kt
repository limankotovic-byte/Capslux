package dev.kapsula.island.service.accessibility

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlin.math.roundToInt

/**
 * Звук для карточки острова (04 §2): доли дорожек, переключение режима звонка
 * и системная панель вывода.
 *
 * Громкость меняется через [AudioManager.adjustStreamVolume], а не `setStreamVolume`:
 * ColorOS отклоняет прямой вызов для сторонних приложений
 * («do not have setStreamVolume Permission»), а пошаговый `adjust` разрешён
 * и на AOSP, и на OEM-прошивках.
 *
 * Режим звонка читается не только из `AudioManager.ringerMode`: сразу после
 * `setRingerMode` геттер отдаёт прежнее значение (в `dumpsys audio` видно
 * «internal = VIBRATE, external = SILENT»), из-за чего чипы «Без звука»
 * и «Вибрация» показывали одно и то же. Поэтому источник истины — широковещательное
 * [AudioManager.RINGER_MODE_CHANGED_ACTION], а до его прихода показываем выбранное.
 */
internal class AudioCardActions(
    context: Context,
    /** Карточка должна перечитаться: режим звонка и громкость изменились. */
    private val onChanged: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val audio: AudioManager? = appContext.getSystemService(AudioManager::class.java)

    private val mainHandler = Handler(Looper.getMainLooper())

    /** Последний подтверждённый системой режим звонка. */
    private var knownMode: Int? = null

    /** Режим, который мы только что попросили: показываем его до подтверждения. */
    private var pendingMode: Int? = null

    private var listening = false

    private val modeReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                receiverContext: Context,
                intent: Intent,
            ) {
                val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, NO_MODE)
                if (mode == NO_MODE) return
                knownMode = mode
                pendingMode = null
                onChanged()
            }
        }

    private val clearPending = Runnable { pendingMode = null }

    val isAvailable: Boolean get() = audio != null

    /** Текущий режим звонка: сначала наше намерение, потом подтверждение системы. */
    val ringerMode: Int
        get() = pendingMode ?: knownMode ?: audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL

    fun start() {
        val manager = audio ?: return
        if (listening) return
        knownMode = runCatching { manager.ringerMode }.getOrNull()
        listening =
            runCatching {
                appContext.registerReceiver(modeReceiver, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION))
            }.isSuccess
    }

    /** Громкость потока долями 0...1 для дорожки слайдера. */
    fun fraction(stream: Int): Float {
        val manager = audio ?: return 0f
        val max = manager.getStreamMaxVolume(stream).coerceAtLeast(1)
        return manager.getStreamVolume(stream).toFloat() / max
    }

    /** Ставит громкость потока долями, шагая `adjustStreamVolume` до цели. */
    fun setFraction(
        stream: Int,
        value: Float,
    ) {
        val manager = audio ?: return
        val max = manager.getStreamMaxVolume(stream).coerceAtLeast(1)
        val target = (value.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        var current = manager.getStreamVolume(stream)
        var guard = 0
        while (current != target && guard++ <= max) {
            val direction =
                if (target > current) {
                    AudioManager.ADJUST_RAISE
                } else {
                    AudioManager.ADJUST_LOWER
                }
            manager.adjustStreamVolume(stream, direction, 0)
            val next = manager.getStreamVolume(stream)
            if (next == current) break
            current = next
        }
    }

    /** Чип режима: нажатие на уже включённый режим возвращает обычный. */
    fun toggleRinger(target: Int) {
        if (audio == null) return
        val next = if (ringerMode == target) AudioManager.RINGER_MODE_NORMAL else target
        setRinger(next)
    }

    /**
     * Режим звонка меняется только с доступом к политике уведомлений (07 §1);
     * без него открываем системный экран доступа и не трогаем карточку.
     */
    private fun setRinger(next: Int) {
        val manager = audio ?: return
        val policy = appContext.getSystemService(NotificationManager::class.java)
        if (policy?.isNotificationPolicyAccessGranted != true) {
            openPolicySettings()
            return
        }
        manager.ringerMode = next
        pendingMode = next
        knownMode = next
        mainHandler.removeCallbacks(clearPending)
        mainHandler.postDelayed(clearPending, PENDING_TIMEOUT_MS)
        onChanged()
    }

    private fun openPolicySettings() {
        runCatching {
            val intent =
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        }
    }

    fun release() {
        mainHandler.removeCallbacks(clearPending)
        if (!listening) return
        listening = false
        runCatching { appContext.unregisterReceiver(modeReceiver) }
    }

    private companion object {
        const val NO_MODE = -1

        /** Если система так и не прислала событие, наше значение остаётся верным. */
        const val PENDING_TIMEOUT_MS = 600L
    }
}
