package dev.kapsula.island.service.actions

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.PowerManager
import java.util.Calendar

/**
 * Читает состояние телефона для условий правил (05 §4.1, P-8): зарядка, экономия,
 * режим звонка, экран, наушники, уровень батареи и время суток.
 * Пакет переднего плана приходит извне — его знает только служба доступности.
 */
internal class DeviceStateReader(private val context: Context) {

    private val power: PowerManager? = context.getSystemService(PowerManager::class.java)
    private val audio: AudioManager? = context.getSystemService(AudioManager::class.java)

    fun read(foregroundPackage: String?): RuleContext {
        val battery = batterySnapshot()
        return RuleContext(
            foregroundPackage = foregroundPackage,
            minutesOfDay = minutesOfDay(),
            charging = battery.charging,
            powerSave = power?.isPowerSaveMode == true,
            silent = audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL,
            screenOff = power?.isInteractive == false,
            headphones = hasHeadphones(),
            batteryLow = battery.percent in 0..BATTERY_LOW_PERCENT,
        )
    }

    /** Состояние питания из липкого вещания батареи: без подписки, только снимок. */
    private fun batterySnapshot(): BatterySnapshot {
        val intent: Intent? =
            runCatching {
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
        if (intent == null) return BatterySnapshot(charging = false, percent = UNKNOWN_PERCENT)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, UNKNOWN_PERCENT)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, FULL_PERCENT).coerceAtLeast(1)
        val percent =
            if (level == UNKNOWN_PERCENT) UNKNOWN_PERCENT else level * FULL_PERCENT / scale
        val charging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatterySnapshot(charging = charging, percent = percent)
    }

    /** Наушники — любое подключённое устройство вывода, кроме динамика и телефона. */
    private fun hasHeadphones(): Boolean {
        val manager = audio ?: return false
        return manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { device ->
            when (device.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                -> true

                else -> false
            }
        }
    }

    private fun minutesOfDay(): Int {
        val now = Calendar.getInstance()
        return now.get(Calendar.HOUR_OF_DAY) * MINUTES_PER_HOUR + now.get(Calendar.MINUTE)
    }

    private data class BatterySnapshot(
        val charging: Boolean,
        val percent: Int,
    )

    private companion object {
        const val MINUTES_PER_HOUR = 60
        const val FULL_PERCENT = 100
        const val UNKNOWN_PERCENT = -1
        const val BATTERY_LOW_PERCENT = 25
    }
}
