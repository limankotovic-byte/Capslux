package dev.kapsula.island.service.sources

import android.app.AppOpsManager
import android.content.Context
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import dev.kapsula.island.core.model.AlertCatalog
import java.util.concurrent.Executor

/**
 * Конфиденциальность (05 §1): активные камера/микрофон, геолокация, запись экрана.
 * Camera availability is a public signal, not a proof of capture or the identity of its owner.
 * AppOps is retained for other privacy operations. No frames or audio are captured.
 */
class PrivacySource(
    private val context: Context,
    private val publisher: AlertPublisher,
) : EventSource {

    override val id: String = "privacy"

    private var manager: AppOpsManager? = null
    private var cameraManager: CameraManager? = null
    private val handler = Handler(Looper.getMainLooper())
    private val cameraStates = mutableMapOf<String, Boolean>()
    private var lastBusy: Boolean? = null
    private val cameraPublish = Runnable {
        if (cameraStates.isNotEmpty()) {
            val busy = cameraStates.values.any { it }
            val previous = lastBusy
            lastBusy = busy
            if (previous != null && previous != busy) {
                publisher.publish(
                    kind = if (busy) AlertCatalog.CAMERA_ACTIVE.kind else AlertCatalog.CAMERA_INACTIVE.kind,
                    active = busy,
                )
            }
        }
    }
    private val availability = object : CameraManager.AvailabilityCallback() {
        override fun onCameraAvailable(cameraId: String) = cameraChanged(cameraId, false)
        override fun onCameraUnavailable(cameraId: String) = cameraChanged(cameraId, true)
    }

    private fun cameraChanged(id: String, busy: Boolean) {
        cameraStates[id] = busy
        handler.removeCallbacks(cameraPublish)
        handler.postDelayed(cameraPublish, CAMERA_SETTLE_MS)
    }

    private fun watchCamera() {
        runCatching {
            val camera = context.getSystemService(CameraManager::class.java) ?: return
            camera.registerAvailabilityCallback(availability, handler)
            cameraManager = camera
        }.onFailure { logSourceFailure(TAG, "наблюдение за камерой недоступно", it) }
    }
    private var listener: AppOpsManager.OnOpActiveChangedListener? = null

    private val activeListener = AppOpsManager.OnOpActiveChangedListener { op, _, packageName, active ->
        when (op) {
            OP_CAMERA -> publishSensor(active, packageName, context.getString(R.string.sources_sensor_camera))
            OP_MICROPHONE -> publishSensor(active, packageName, context.getString(R.string.sources_sensor_microphone))
            OP_LOCATION -> if (active) publisher.publish(kind = Signals.locationActive.kind, value = packageName)
            OP_PROJECT_MEDIA -> if (active) {
                publisher.publish(kind = Signals.screenRecording.kind)
            }
        }
    }

    override fun start() {
        watchCamera()
        runCatching {
            val appOps = context.getSystemService(AppOpsManager::class.java) ?: return
            appOps.startWatchingActive(WATCHED_OPS, executor(), activeListener)
            manager = appOps
            listener = activeListener
        }.onFailure { logSourceFailure(TAG, "наблюдение за датчиками недоступно", it) }
    }

    override fun stop() {
        listener?.let { callback -> manager?.let { runCatching { it.stopWatchingActive(callback) } } }
        listener = null
        manager = null
        cameraManager?.let { runCatching { it.unregisterAvailabilityCallback(availability) } }
        cameraManager = null
        handler.removeCallbacks(cameraPublish)
        cameraStates.clear()
        lastBusy = null
    }

    private fun publishSensor(
        active: Boolean,
        packageName: String,
        sensor: String,
    ) {
        if (!active) return
        publisher.publish(kind = Signals.privacySensors.kind, subtitle = sensor, value = packageName)
    }

    private fun executor(): Executor = context.mainExecutor

    private companion object {
        const val TAG = "KapsulaPrivacySource"
        const val CAMERA_SETTLE_MS = 180L

        /** Публичные имена операций AppOps; `project_media` — запись экрана (имя стабильное). */
        const val OP_CAMERA = "android:camera"
        const val OP_MICROPHONE = "android:record_audio"
        const val OP_LOCATION = "android:fine_location"
        const val OP_PROJECT_MEDIA = "android:project_media"

        val WATCHED_OPS = arrayOf(OP_CAMERA, OP_MICROPHONE, OP_LOCATION, OP_PROJECT_MEDIA)
    }
}
