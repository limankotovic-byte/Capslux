package dev.kapsula.island.core.model

/**
 * Каталог всех оповещений из `05` §1 (шесть групп) плюс медиа-строка (05 §2).
 * Названия и идентификаторы — наши собственные; в оригинале структура групп та же,
 * но ни один файл, строка или ресурс оттуда не переносится.
 *
 * Тексты здесь — английские значения по умолчанию (как и остальные строки приложения);
 * локализация переносит их в ресурсы на этапе S6.
 */
object AlertCatalog {
    /** Длительность показа по умолчанию, если у алерта не задано иное (05 §1). */
    const val DEFAULT_DURATION_MS: Long = 3_000L

    /** Отдельные длительности из каталога оригинала: «4 с» у четырёх алертов (05 §1). */
    private const val LONG_DURATION_MS: Long = 4_000L

    val CHARGING_STARTED =
        AlertDescriptor(
            kind = IslandKind("charging_started"),
            group = AlertGroup.BATTERY,
            title = "Charging started",
            defaultDurationMs = LONG_DURATION_MS,
            defaultEnabled = true,
        )
    val CHARGING_STOPPED =
        AlertDescriptor(
            kind = IslandKind("charging_stopped"),
            group = AlertGroup.BATTERY,
            title = "Charging stopped",
        )
    val BATTERY_FULL =
        AlertDescriptor(
            kind = IslandKind("battery_full"),
            group = AlertGroup.BATTERY,
            title = "Battery full",
        )
    val BATTERY_LOW =
        AlertDescriptor(
            kind = IslandKind("battery_low"),
            group = AlertGroup.BATTERY,
            title = "Battery low",
        )
    val POWER_SAVE_CHANGED =
        AlertDescriptor(
            kind = IslandKind("power_save_changed"),
            group = AlertGroup.BATTERY,
            title = "Power saving",
        )

    val WIFI_CONNECTED =
        AlertDescriptor(
            kind = IslandKind("wifi_connected"),
            group = AlertGroup.NETWORK,
            title = "Wi-Fi connected",
            defaultDurationMs = LONG_DURATION_MS,
            // Location is only needed for the optional SSID, not connectivity.
            defaultEnabled = true,
        )
    val WIFI_DISCONNECTED =
        AlertDescriptor(
            kind = IslandKind("wifi_disconnected"),
            group = AlertGroup.NETWORK,
            title = "Wi-Fi disconnected",
        )
    val AIRPLANE_ENABLED =
        AlertDescriptor(
            kind = IslandKind("airplane_enabled"),
            group = AlertGroup.NETWORK,
            title = "Airplane mode on",
        )
    val AIRPLANE_DISABLED =
        AlertDescriptor(
            kind = IslandKind("airplane_disabled"),
            group = AlertGroup.NETWORK,
            title = "Airplane mode off",
        )
    val HOTSPOT_ENABLED =
        AlertDescriptor(
            kind = IslandKind("hotspot_enabled"),
            group = AlertGroup.NETWORK,
            title = "Hotspot on",
        )
    val HOTSPOT_DISABLED =
        AlertDescriptor(
            kind = IslandKind("hotspot_disabled"),
            group = AlertGroup.NETWORK,
            title = "Hotspot off",
        )
    val VPN_CONNECTED =
        AlertDescriptor(
            kind = IslandKind("vpn_connected"),
            group = AlertGroup.NETWORK,
            title = "VPN connected",
        )
    val VPN_DISCONNECTED =
        AlertDescriptor(
            kind = IslandKind("vpn_disconnected"),
            group = AlertGroup.NETWORK,
            title = "VPN disconnected",
        )
    val NO_SIGNAL =
        AlertDescriptor(
            kind = IslandKind("no_signal"),
            group = AlertGroup.NETWORK,
            title = "No signal",
            permission = AlertPermission.PHONE_STATE,
        )

    val NFC_ENABLED =
        AlertDescriptor(
            kind = IslandKind("nfc_enabled"),
            group = AlertGroup.NETWORK,
            title = "NFC on",
        )

    val NFC_DISABLED =
        AlertDescriptor(
            kind = IslandKind("nfc_disabled"),
            group = AlertGroup.NETWORK,
            title = "NFC off",
        )

    val LOCATION_ENABLED =
        AlertDescriptor(
            kind = IslandKind("location_enabled"),
            group = AlertGroup.PRIVACY,
            title = "Location on",
        )

    val LOCATION_DISABLED =
        AlertDescriptor(
            kind = IslandKind("location_disabled"),
            group = AlertGroup.PRIVACY,
            title = "Location off",
        )

    val MOBILE_DATA_ENABLED =
        AlertDescriptor(
            kind = IslandKind("mobile_data_enabled"),
            group = AlertGroup.NETWORK,
            title = "Mobile data on",
            permission = AlertPermission.PHONE_STATE,
        )

    val MOBILE_DATA_DISABLED =
        AlertDescriptor(
            kind = IslandKind("mobile_data_disabled"),
            group = AlertGroup.NETWORK,
            title = "Mobile data off",
            permission = AlertPermission.PHONE_STATE,
        )

    val BLUETOOTH_CONNECTED =
        AlertDescriptor(
            kind = IslandKind("bluetooth_connected"),
            group = AlertGroup.BLUETOOTH_USB,
            title = "Bluetooth connected",
            permission = AlertPermission.BLUETOOTH_CONNECT,
        )
    val BLUETOOTH_DISCONNECTED =
        AlertDescriptor(
            kind = IslandKind("bluetooth_disconnected"),
            group = AlertGroup.BLUETOOTH_USB,
            title = "Bluetooth disconnected",
            permission = AlertPermission.BLUETOOTH_CONNECT,
        )
    val USB_CONNECTED =
        AlertDescriptor(
            kind = IslandKind("usb_connected"),
            group = AlertGroup.BLUETOOTH_USB,
            title = "USB connected",
        )
    val USB_DISCONNECTED =
        AlertDescriptor(
            kind = IslandKind("usb_disconnected"),
            group = AlertGroup.BLUETOOTH_USB,
            title = "USB disconnected",
        )
    val USB_MODE_CHANGED =
        AlertDescriptor(
            kind = IslandKind("usb_mode_changed"),
            group = AlertGroup.BLUETOOTH_USB,
            title = "USB mode changed",
        )

    val VOLUME_CHANGED =
        AlertDescriptor(
            kind = IslandKind("volume_changed"),
            group = AlertGroup.SOUND_SCREEN,
            title = "Volume",
            defaultDurationMs = LONG_DURATION_MS,
            defaultEnabled = true,
        )
    val RINGER_CHANGED =
        AlertDescriptor(
            kind = IslandKind("ringer_changed"),
            group = AlertGroup.SOUND_SCREEN,
            title = "Ringer mode",
        )
    val DND_CHANGED =
        AlertDescriptor(
            kind = IslandKind("dnd_changed"),
            group = AlertGroup.SOUND_SCREEN,
            title = "Do not disturb",
            permission = AlertPermission.NOTIFICATION_POLICY,
        )
    val ALARM_RINGING =
        AlertDescriptor(
            kind = IslandKind("alarm_ringing"),
            group = AlertGroup.SOUND_SCREEN,
            title = "Alarm",
        )
    val FLASHLIGHT_ON =
        AlertDescriptor(
            kind = IslandKind("flashlight_on"),
            group = AlertGroup.SOUND_SCREEN,
            title = "Flashlight",
            defaultDurationMs = LONG_DURATION_MS,
            defaultEnabled = true,
        )
    val BRIGHTNESS_CHANGED =
        AlertDescriptor(
            kind = IslandKind("brightness_changed"),
            group = AlertGroup.SOUND_SCREEN,
            title = "Brightness",
            // Reading Settings.System does not require write access.
        )
    val ROTATION_LOCKED =
        AlertDescriptor(
            kind = IslandKind("rotation_locked"),
            group = AlertGroup.SOUND_SCREEN,
            title = "Rotation lock",
            // Reading Settings.System does not require write access.
        )

    val SCREENSHOT_TAKEN =
        AlertDescriptor(
            kind = IslandKind("screenshot_taken"),
            group = AlertGroup.PRIVACY,
            title = "Screenshot taken",
            permission = AlertPermission.READ_MEDIA_IMAGES,
        )
    val SCREEN_RECORDING =
        AlertDescriptor(
            kind = IslandKind("screen_recording"),
            group = AlertGroup.PRIVACY,
            title = "Screen recording",
        )
    val CAMERA_ACTIVE =
        AlertDescriptor(
            kind = IslandKind("camera_active"),
            group = AlertGroup.PRIVACY,
            title = "Camera active",
        )

    val CAMERA_INACTIVE =
        AlertDescriptor(
            kind = IslandKind("camera_inactive"),
            group = AlertGroup.PRIVACY,
            title = "Camera inactive",
        )

    val PRIVACY_SENSORS =
        AlertDescriptor(
            kind = IslandKind("privacy_sensors"),
            group = AlertGroup.PRIVACY,
            title = "Camera or microphone in use",
        )
    val LOCATION_ACTIVE =
        AlertDescriptor(
            kind = IslandKind("location_active"),
            group = AlertGroup.PRIVACY,
            title = "Location in use",
            permission = AlertPermission.FINE_LOCATION,
        )

    val APP_INSTALLED =
        AlertDescriptor(
            kind = IslandKind("app_installed"),
            group = AlertGroup.APPS,
            title = "App installed",
        )
    val APP_REMOVED =
        AlertDescriptor(
            kind = IslandKind("app_removed"),
            group = AlertGroup.APPS,
            title = "App removed",
        )

    /** Медиа-строка каталога (05 §2): долгое событие, управление воспроизведением. */
    val MEDIA =
        AlertDescriptor(
            kind = IslandKind("media"),
            group = AlertGroup.MEDIA,
            title = "Media",
            sticky = true,
            defaultEnabled = true,
        )

    /** Все строки каталога + медиа; лимита нет (F-11). */
    val ALL: List<AlertDescriptor> =
        listOf(
            CHARGING_STARTED,
            CHARGING_STOPPED,
            BATTERY_FULL,
            BATTERY_LOW,
            POWER_SAVE_CHANGED,
            WIFI_CONNECTED,
            WIFI_DISCONNECTED,
            AIRPLANE_ENABLED,
            AIRPLANE_DISABLED,
            HOTSPOT_ENABLED,
            HOTSPOT_DISABLED,
            VPN_CONNECTED,
            VPN_DISCONNECTED,
            NO_SIGNAL,
            NFC_ENABLED,
            NFC_DISABLED,
            MOBILE_DATA_ENABLED,
            MOBILE_DATA_DISABLED,
            BLUETOOTH_CONNECTED,
            BLUETOOTH_DISCONNECTED,
            USB_CONNECTED,
            USB_DISCONNECTED,
            USB_MODE_CHANGED,
            VOLUME_CHANGED,
            RINGER_CHANGED,
            DND_CHANGED,
            ALARM_RINGING,
            FLASHLIGHT_ON,
            BRIGHTNESS_CHANGED,
            ROTATION_LOCKED,
            SCREENSHOT_TAKEN,
            SCREEN_RECORDING,
            PRIVACY_SENSORS,
            CAMERA_ACTIVE,
            CAMERA_INACTIVE,
            LOCATION_ACTIVE,
            LOCATION_ENABLED,
            LOCATION_DISABLED,
            APP_INSTALLED,
            APP_REMOVED,
            MEDIA,
        )

    /** Только строки каталога оповещений, без медиа-строки. */
    val NOTIFICATION_ALERTS: List<AlertDescriptor> = ALL.filter { it.group != AlertGroup.MEDIA }

    private val byKind: Map<IslandKind, AlertDescriptor> = ALL.associateBy { it.kind }

    fun find(kind: IslandKind): AlertDescriptor? = byKind[kind]

    fun byGroup(group: AlertGroup): List<AlertDescriptor> = ALL.filter { it.group == group }
}
