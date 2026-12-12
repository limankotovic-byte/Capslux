package dev.kapsula.island.service.sources

import android.content.Context
import android.database.ContentObserver
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log

/**
 * Экран и фонарик (05 §1): фонарик, яркость, блокировка поворота.
 * Чтение настроек экрана не требует доступа к их записи (07 §1).
 */
class ScreenSource(
    private val context: Context,
    private val publisher: AlertPublisher,
) : EventSource {

    override val id: String = "screen"

    private var cameraManager: CameraManager? = null
    private var torchCallback: CameraManager.TorchCallback? = null
    private val torchStates = mutableMapOf<String, Boolean>()

    private val brightnessObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            val brightness = readInt(Settings.System.SCREEN_BRIGHTNESS, DEFAULT_BRIGHTNESS)
            publisher.publish(kind = Signals.brightness.kind, value = percentOf(brightness, MAX_BRIGHTNESS))
        }
    }

    private val rotationObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            val autoRotate = readInt(Settings.System.ACCELEROMETER_ROTATION, 0) == 1
            publisher.publish(
                kind = Signals.rotationLocked.kind,
                value = context.getString(if (autoRotate) OFF else ON),
            )
        }
    }

    override fun start() {
        watchSettings(Settings.System.SCREEN_BRIGHTNESS, brightnessObserver)
        watchSettings(Settings.System.ACCELEROMETER_ROTATION, rotationObserver)
        watchTorch()
    }

    override fun stop() {
        runCatching { context.contentResolver.unregisterContentObserver(brightnessObserver) }
        runCatching { context.contentResolver.unregisterContentObserver(rotationObserver) }
        torchCallback?.let { callback -> cameraManager?.let { runCatching { it.unregisterTorchCallback(callback) } } }
        torchCallback = null
        cameraManager = null
        torchStates.clear()
    }

    private fun watchSettings(key: String, observer: ContentObserver) {
        runCatching {
            context.contentResolver.registerContentObserver(Settings.System.getUriFor(key), false, observer)
        }.onFailure { Log.w(TAG, "наблюдение недоступно: ${it.javaClass.simpleName}") }
    }

    private fun watchTorch() {
        runCatching {
            val manager = context.getSystemService(CameraManager::class.java) ?: return
            val callback = object : CameraManager.TorchCallback() {
                override fun onTorchModeUnavailable(cameraId: String) {
                    // Camera ownership changes are not a user flashlight action.
                    torchStates.remove(cameraId)
                }

                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    val before = torchStates.put(cameraId, enabled)
                    if (before == null || before == enabled) return
                    publisher.publish(
                        kind = Signals.flashlight.kind,
                        value = context.getString(if (enabled) ON else OFF),
                        active = enabled,
                    )
                }
            }
            manager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
            cameraManager = manager
            torchCallback = callback
        }.onFailure { Log.w(TAG, "состояние фонарика недоступно: ${it.javaClass.simpleName}") }
    }

    private fun readInt(key: String, fallback: Int): Int =
        runCatching { Settings.System.getInt(context.contentResolver, key, fallback) }.getOrDefault(fallback)

    private companion object {
        const val TAG = "KapsulaScreenSource"
        const val DEFAULT_BRIGHTNESS = 128
        const val MAX_BRIGHTNESS = 255

        /** Идентификаторы строк состояния: значение события переводится в месте публикации. */
        val ON = R.string.sources_state_on
        val OFF = R.string.sources_state_off
    }
}
