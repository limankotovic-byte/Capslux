package dev.kapsula.island.service.sources

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.os.Build
import android.util.Log

/**
 * Bluetooth и USB (05 §1): подключение/отключение устройств и смена режима USB.
 * Имя Bluetooth-устройства доступно только с разрешением BLUETOOTH_CONNECT (07 §1).
 */
class BluetoothUsbSource(
    private val context: Context,
    private val publisher: AlertPublisher,
    private val suppressConnection: (BluetoothDevice) -> Boolean = { false },
) : EventSource {

    override val id: String = "bluetooth_usb"

    private var usbModeInitialized = false
    private var lastUsbMode = ""
    private val audioProfiles = mutableMapOf<BluetoothDevice, MutableSet<String>>()
    private val pendingAudio = mutableMapOf<Pair<BluetoothDevice, String>, Any>()

    private val receiver = ActionReceiver(context, BLUETOOTH_USB_ACTIONS) { intent ->
        handle(intent)
    }

    override fun start() {
        receiver.register()
    }

    override fun stop() {
        receiver.unregister()
        audioProfiles.clear()
        pendingAudio.clear()
    }

    private fun handle(intent: Intent) {
        when (intent.action) {
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> handleAudio(intent)

            BluetoothDevice.ACTION_ACL_CONNECTED,
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleTransport(intent)

            UsbManager.ACTION_USB_DEVICE_ATTACHED ->
                publisher.publish(kind = Signals.usbConnected.kind)

            UsbManager.ACTION_USB_DEVICE_DETACHED ->
                publisher.publish(kind = Signals.usbDisconnected.kind)

            USB_STATE_ACTION -> {
                // Система отдаёт текущий режим при подписке — показываем только смену.
                val mode = usbFunctions(intent)
                if (usbModeInitialized && mode != lastUsbMode) {
                    publisher.publish(kind = Signals.usbModeChanged.kind, value = mode)
                }
                lastUsbMode = mode
                usbModeInitialized = true
            }
        }
    }

    private fun handleTransport(intent: Intent) {
        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        if (!hasBluetoothPermission() || device == null) return
        if (isTransportNoise(intent, device)) return
        val signal = if (intent.action == BluetoothDevice.ACTION_ACL_CONNECTED) {
            Signals.bluetoothConnected
        } else {
            Signals.bluetoothDisconnected
        }
        publisher.publish(kind = signal.kind, value = deviceName(intent))
    }

    /** Служебные ACL-события: подавленные, LE-транспорт и подключения аудио-профиля. */
    private fun isTransportNoise(intent: Intent, device: BluetoothDevice): Boolean {
        val suppressed = suppressConnection(device)
        val lowEnergy = intent.getIntExtra(BluetoothDevice.EXTRA_TRANSPORT, -1) == BluetoothDevice.TRANSPORT_LE
        if (suppressed || lowEnergy) return true
        // Audio devices are reported by their actual audio profile, not transient ACL links.
        val audio = runCatching { device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO }
            .getOrDefault(false)
        return audio || device in audioProfiles
    }

    private fun handleAudio(intent: Intent) {
        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        val profile = intent.action
        if (!hasBluetoothPermission() || device == null || profile == null) return
        if (suppressConnection(device)) return
        when (intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)) {
            BluetoothProfile.STATE_CONNECTED -> {
                verifyAudioConnection(device, profile, deviceName(intent))
            }
            BluetoothProfile.STATE_DISCONNECTED -> {
                pendingAudio.remove(device to profile)
                val active = audioProfiles[device]
                if (active != null && active.remove(profile) && active.isEmpty()) {
                    audioProfiles.remove(device)
                    publisher.publish(kind = Signals.bluetoothDisconnected.kind, value = deviceName(intent))
                }
            }
        }
    }

    /** An old bonded name or even a delayed broadcast is not proof of a live profile. */
    @android.annotation.SuppressLint("MissingPermission")
    private fun verifyAudioConnection(device: BluetoothDevice, action: String, name: String) {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return
        val profile = if (action == BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED) BluetoothProfile.A2DP
            else BluetoothProfile.HEADSET
        val key = device to action
        if (audioProfiles[device]?.contains(action) == true || key in pendingAudio) return
        val token = Any()
        pendingAudio[key] = token
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profileId: Int, proxy: BluetoothProfile) {
                try {
                    val eligible = pendingAudio[key] === token && hasBluetoothPermission() &&
                        !suppressConnection(device)
                    val connected = proxy.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED
                    if (eligible && connected) {
                        val active = audioProfiles.getOrPut(device) { mutableSetOf() }
                        val first = active.isEmpty()
                        active.add(action)
                        if (first) publisher.publish(kind = Signals.bluetoothConnected.kind, value = name)
                    }
                } catch (_: SecurityException) {
                    // Permission revoked while resolving profile.
                } finally {
                    if (pendingAudio[key] === token) pendingAudio.remove(key)
                    adapter.closeProfileProxy(profileId, proxy)
                }
            }

            override fun onServiceDisconnected(profileId: Int) {
                if (pendingAudio[key] === token) pendingAudio.remove(key)
            }
        }
        if (!runCatching { adapter.getProfileProxy(context, listener, profile) }.getOrDefault(false)) {
            pendingAudio.remove(key)
        }
    }

    private fun deviceName(intent: Intent): String {
        if (!hasBluetoothPermission()) return ""
        return runCatching {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)?.name.orEmpty()
        }.getOrDefault("")
    }

    private fun hasBluetoothPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** Режим USB по extras системного вещания `ACTION_USB_STATE`. */
    private fun usbFunctions(intent: Intent): String {
        val functions = USB_FUNCTION_RES.filterKeys { key -> intent.getBooleanExtra(key, false) }
        val labels = functions.values.map { res -> context.getString(res) }
        return labels.joinToString(", ").ifEmpty { context.getString(R.string.sources_state_disconnected) }
    }

    private companion object {
        const val TAG = "KapsulaBluetoothUsb"

        /** Скрытая константа UsbManager.ACTION_USB_STATE — имя стабильное. */
        const val USB_STATE_ACTION = "android.hardware.usb.action.USB_STATE"

        val BLUETOOTH_USB_ACTIONS = listOf(
            BluetoothDevice.ACTION_ACL_CONNECTED,
            BluetoothDevice.ACTION_ACL_DISCONNECTED,
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
            UsbManager.ACTION_USB_DEVICE_ATTACHED,
            UsbManager.ACTION_USB_DEVICE_DETACHED,
            USB_STATE_ACTION,
        )

        /** Ключи extras системного вещания USB (в SDK — скрытые константы, имена стабильные). */
        val USB_FUNCTION_RES = linkedMapOf(
            "mtp" to R.string.sources_usb_mode_file_transfer,
            "ptp" to R.string.sources_usb_mode_photo_transfer,
            "rndis" to R.string.sources_usb_mode_tethering,
            "midi" to R.string.sources_usb_mode_midi,
            "accessory" to R.string.sources_usb_mode_accessory,
            "audio_source" to R.string.sources_usb_mode_audio_source,
            "ncm" to R.string.sources_usb_mode_network,
        )
    }
}

/** Логирование ошибок источника без падения службы. */
internal fun logSourceFailure(tag: String, message: String, throwable: Throwable) {
    Log.w(tag, "$message: ${throwable.javaClass.simpleName}")
}
