package dev.kapsula.island.service.sources

import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AlertResolver
import android.Manifest
import android.content.pm.PackageManager
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.util.Log
import dev.kapsula.island.core.platform.AlertTitles
import dev.kapsula.island.core.model.KapsulaSettings

/**
 * Реестр источников событий (06 §3.6): собирает все модуль `sources` и управляет их жизненным
 * циклом вместе с оверлей-ядром. Медиа и уведомления приходят из `service/listener`.
 */
class SourceRegistry(
    private val context: Context,
    suppressBluetoothConnection: (BluetoothDevice) -> Boolean = { false },
    settingsProvider: () -> KapsulaSettings,
) {
    private val publisher = AlertPublisher(settingsProvider) { kind -> AlertTitles.title(context, kind) }

    private val sources: List<EventSource> = listOf(
        BatterySource(context, publisher),
        NetworkSource(context, publisher),
        SystemToggleSource(context, publisher),
        BluetoothUsbSource(context, publisher, suppressBluetoothConnection),
        SoundSource(context, publisher),
        ScreenSource(context, publisher),
        PrivacySource(context, publisher),
        ScreenshotSource(context, publisher),
        AppChangeSource(context, publisher),
    )

    private val active = mutableSetOf<EventSource>()
    private var phonePermission = false
    private var lastDemand: Demand? = null

    private data class Demand(
        val enabled: Boolean,
        val halo: Boolean,
        val alerts: List<dev.kapsula.island.core.model.AlertConfig>,
        val images: Boolean,
        val phone: Boolean,
    )

    fun sync(settings: KapsulaSettings) {
        val phone = granted(Manifest.permission.READ_PHONE_STATE)
        val images = granted(Manifest.permission.READ_MEDIA_IMAGES) && !IslandEventBus.locked.value
        val demand = Demand(settings.island.enabled, settings.halo.enabled, settings.alerts, images, phone)
        if (lastDemand == demand) return
        val wanted = sourceDemand(settings, images)
        sources.forEach { source ->
            val restart = phone != phonePermission && source.id in PHONE_SOURCES
            if (source in active && (restart || source.id !in wanted)) stop(source)
            if (source !in active && source.id in wanted) start(source)
        }
        lastDemand = demand.takeIf { active.size == wanted.size }
        phonePermission = phone
        IslandEventBus.activeSources = active.map { it.id }
    }

    private fun granted(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun start(source: EventSource) {
        runCatching { source.start() }
            .onSuccess { active.add(source) }
            .onFailure {
                stop(source)
                Log.w(TAG, "${source.id}: ${it.javaClass.simpleName}")
            }
    }

    private fun stop(source: EventSource) {
        runCatching { source.stop() }
        active.remove(source)
    }

    fun stop() {
        lastDemand = null
        active.toList().forEach(::stop)
        IslandEventBus.activeSources = emptyList()
    }

    private companion object {
        const val TAG = "KapsulaSourceRegistry"
        val PHONE_SOURCES = setOf("system_toggles", "network")
    }
}

// Rules read device state on demand. Battery and VPN also feed non-alert consumers.
internal fun sourceDemand(settings: KapsulaSettings, images: Boolean): Set<String> {
    if (!settings.island.enabled) return emptySet()
    return with(AlertCatalog) {
        val consumers = mapOf(
            "battery" to listOf(CHARGING_STARTED, CHARGING_STOPPED, BATTERY_FULL, BATTERY_LOW, POWER_SAVE_CHANGED),
            "network" to listOf(WIFI_CONNECTED, WIFI_DISCONNECTED, AIRPLANE_ENABLED, AIRPLANE_DISABLED,
                HOTSPOT_ENABLED, HOTSPOT_DISABLED, VPN_CONNECTED, VPN_DISCONNECTED, NO_SIGNAL),
            "system_toggles" to listOf(NFC_ENABLED, NFC_DISABLED, MOBILE_DATA_ENABLED, MOBILE_DATA_DISABLED,
                LOCATION_ENABLED, LOCATION_DISABLED),
            "bluetooth_usb" to listOf(BLUETOOTH_CONNECTED, BLUETOOTH_DISCONNECTED, USB_CONNECTED,
                USB_DISCONNECTED, USB_MODE_CHANGED),
            "sound" to listOf(VOLUME_CHANGED, RINGER_CHANGED, DND_CHANGED),
            "screen" to listOf(FLASHLIGHT_ON, BRIGHTNESS_CHANGED, ROTATION_LOCKED),
            "privacy" to listOf(CAMERA_ACTIVE, CAMERA_INACTIVE, PRIVACY_SENSORS, LOCATION_ACTIVE, SCREEN_RECORDING),
            "screenshot" to listOf(SCREENSHOT_TAKEN),
            "apps" to listOf(APP_INSTALLED, APP_REMOVED),
        )
        consumers.filter { (id, alerts) ->
            (id != "screenshot" || images) &&
                ((id == "battery" && settings.halo.enabled) || id == "network" ||
                    alerts.any { AlertResolver.resolve(it.kind, settings)?.enabled == true })
        }.keys
    }
}
