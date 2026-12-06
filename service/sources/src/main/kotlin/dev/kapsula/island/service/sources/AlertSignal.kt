package dev.kapsula.island.service.sources

import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.IslandKind

/**
 * Сигнал источника: какое оповещение сработало и что показать.
 * Заголовок не задаётся — [AlertPublisher] берёт локализованное название оповещения
 * (фолбэк — английское имя из каталога).
 */
data class AlertSignal(
    val kind: IslandKind,
    val value: String = "",
    val subtitle: String = "",
)

internal object Signals {
    val chargingStarted = AlertSignal(AlertCatalog.CHARGING_STARTED.kind)
    val chargingStopped = AlertSignal(AlertCatalog.CHARGING_STOPPED.kind)
    val batteryFull = AlertSignal(AlertCatalog.BATTERY_FULL.kind)
    val batteryLow = AlertSignal(AlertCatalog.BATTERY_LOW.kind)
    val powerSave = AlertSignal(AlertCatalog.POWER_SAVE_CHANGED.kind)
    val wifiConnected = AlertSignal(AlertCatalog.WIFI_CONNECTED.kind)
    val wifiDisconnected = AlertSignal(AlertCatalog.WIFI_DISCONNECTED.kind)
    val airplaneEnabled = AlertSignal(AlertCatalog.AIRPLANE_ENABLED.kind)
    val airplaneDisabled = AlertSignal(AlertCatalog.AIRPLANE_DISABLED.kind)
    val hotspotEnabled = AlertSignal(AlertCatalog.HOTSPOT_ENABLED.kind)
    val hotspotDisabled = AlertSignal(AlertCatalog.HOTSPOT_DISABLED.kind)
    val vpnConnected = AlertSignal(AlertCatalog.VPN_CONNECTED.kind)
    val vpnDisconnected = AlertSignal(AlertCatalog.VPN_DISCONNECTED.kind)
    val noSignal = AlertSignal(AlertCatalog.NO_SIGNAL.kind)
    val bluetoothConnected = AlertSignal(AlertCatalog.BLUETOOTH_CONNECTED.kind)
    val bluetoothDisconnected = AlertSignal(AlertCatalog.BLUETOOTH_DISCONNECTED.kind)
    val usbConnected = AlertSignal(AlertCatalog.USB_CONNECTED.kind)
    val usbDisconnected = AlertSignal(AlertCatalog.USB_DISCONNECTED.kind)
    val usbModeChanged = AlertSignal(AlertCatalog.USB_MODE_CHANGED.kind)
    val volumeChanged = AlertSignal(AlertCatalog.VOLUME_CHANGED.kind)
    val ringerChanged = AlertSignal(AlertCatalog.RINGER_CHANGED.kind)
    val dndChanged = AlertSignal(AlertCatalog.DND_CHANGED.kind)
    val alarmRinging = AlertSignal(AlertCatalog.ALARM_RINGING.kind)
    val flashlight = AlertSignal(AlertCatalog.FLASHLIGHT_ON.kind)
    val brightness = AlertSignal(AlertCatalog.BRIGHTNESS_CHANGED.kind)
    val rotationLocked = AlertSignal(AlertCatalog.ROTATION_LOCKED.kind)
    val screenshot = AlertSignal(AlertCatalog.SCREENSHOT_TAKEN.kind)
    val screenRecording = AlertSignal(AlertCatalog.SCREEN_RECORDING.kind)
    val privacySensors = AlertSignal(AlertCatalog.PRIVACY_SENSORS.kind)
    val locationActive = AlertSignal(AlertCatalog.LOCATION_ACTIVE.kind)
    val appInstalled = AlertSignal(AlertCatalog.APP_INSTALLED.kind)
    val appRemoved = AlertSignal(AlertCatalog.APP_REMOVED.kind)
}
