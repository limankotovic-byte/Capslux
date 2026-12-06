package dev.kapsula.island.core.platform

import android.content.Context
import androidx.annotation.StringRes
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.IslandKind

/**
 * Переводимые названия оповещений (S6). [AlertCatalog] остаётся данными с английскими
 * значениями по умолчанию, а интерфейс показывает строки из ресурсов этого модуля.
 *
 * Ключ ресурса — `alerts_title_<id оповещения>`; тем же правилом пользуется модуль
 * `service:sources`, которому ресурсы этого модуля недоступны на этапе компиляции
 * (см. `AlertTitleRes` там). Новое оповещение требует строки в `values/` и `values-ru/`
 * и записи в [Titles].
 */
object AlertTitles {

    /** Ресурс названия оповещения; null — такого вида нет в каталоге. */
    @StringRes
    fun titleRes(kind: IslandKind): Int? = Titles[kind.id]

    /**
     * Название оповещения на языке интерфейса. Для вида вне каталога — английское имя
     * из каталога (если он там есть) либо сам идентификатор.
     */
    fun title(
        context: Context,
        kind: IslandKind,
    ): String = titleRes(kind)?.let(context::getString) ?: AlertCatalog.find(kind)?.title ?: kind.id

    /** Соответствие «вид оповещения → строка»; порядок — как в [AlertCatalog.ALL]. */
    private val Titles: Map<String, Int> =
        mapOf(
            "charging_started" to R.string.alerts_title_charging_started,
            "charging_stopped" to R.string.alerts_title_charging_stopped,
            "battery_full" to R.string.alerts_title_battery_full,
            "battery_low" to R.string.alerts_title_battery_low,
            "power_save_changed" to R.string.alerts_title_power_save_changed,
            "wifi_connected" to R.string.alerts_title_wifi_connected,
            "wifi_disconnected" to R.string.alerts_title_wifi_disconnected,
            "airplane_enabled" to R.string.alerts_title_airplane_enabled,
            "airplane_disabled" to R.string.alerts_title_airplane_disabled,
            "hotspot_enabled" to R.string.alerts_title_hotspot_enabled,
            "hotspot_disabled" to R.string.alerts_title_hotspot_disabled,
            "vpn_connected" to R.string.alerts_title_vpn_connected,
            "vpn_disconnected" to R.string.alerts_title_vpn_disconnected,
            "no_signal" to R.string.alerts_title_no_signal,
            "nfc_enabled" to R.string.alerts_title_nfc_enabled,
            "nfc_disabled" to R.string.alerts_title_nfc_disabled,
            "location_enabled" to R.string.alerts_title_location_enabled,
            "location_disabled" to R.string.alerts_title_location_disabled,
            "mobile_data_enabled" to R.string.alerts_title_mobile_data_enabled,
            "mobile_data_disabled" to R.string.alerts_title_mobile_data_disabled,
            "bluetooth_connected" to R.string.alerts_title_bluetooth_connected,
            "bluetooth_disconnected" to R.string.alerts_title_bluetooth_disconnected,
            "usb_connected" to R.string.alerts_title_usb_connected,
            "usb_disconnected" to R.string.alerts_title_usb_disconnected,
            "usb_mode_changed" to R.string.alerts_title_usb_mode_changed,
            "volume_changed" to R.string.alerts_title_volume_changed,
            "ringer_changed" to R.string.alerts_title_ringer_changed,
            "dnd_changed" to R.string.alerts_title_dnd_changed,
            "alarm_ringing" to R.string.alerts_title_alarm_ringing,
            "flashlight_on" to R.string.alerts_title_flashlight_on,
            "brightness_changed" to R.string.alerts_title_brightness_changed,
            "rotation_locked" to R.string.alerts_title_rotation_locked,
            "screenshot_taken" to R.string.alerts_title_screenshot_taken,
            "screen_recording" to R.string.alerts_title_screen_recording,
            "privacy_sensors" to R.string.alerts_title_privacy_sensors,
            "camera_active" to R.string.alerts_title_camera_active,
            "camera_inactive" to R.string.alerts_title_camera_inactive,
            "location_active" to R.string.alerts_title_location_active,
            "app_installed" to R.string.alerts_title_app_installed,
            "app_removed" to R.string.alerts_title_app_removed,
            "media" to R.string.alerts_title_media,
        )
}
