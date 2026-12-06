package dev.kapsula.island.service.sources

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.model.ChargeRate
import dev.kapsula.island.core.model.EnergyHaloState

/**
 * Батарея и питание (05 §1, группа «Батарея и питание»):
 * зарядка началась/остановлена, батарея заряжена, низкий заряд, энергосбережение.
 */
class BatterySource(
    private val context: Context,
    private val publisher: AlertPublisher,
) : EventSource {

    override val id: String = "battery"

    private val tracker = BatteryTracker()

    private val batteryReceiver = ActionReceiver(context, listOf(Intent.ACTION_BATTERY_CHANGED)) { intent ->
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, DEFAULT_LEVEL)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        observeEnergy(intent, plugged != 0)
        tracker.onSnapshot(level = level, plugged = plugged).forEach { signal ->
            publisher.publish(kind = signal.kind, value = signal.value)
        }
    }

    private val powerSaveReceiver = ActionReceiver(context, listOf(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)) {
        val on = powerSaveEnabled()
        publisher.publish(kind = Signals.powerSave.kind, value = context.getString(if (on) ON else OFF))
    }

    override fun start() {
        batteryReceiver.register()
        powerSaveReceiver.register()
    }

    override fun stop() {
        batteryReceiver.unregister()
        powerSaveReceiver.unregister()
        HaloEventStore.setEnergy(null)
    }

    private fun observeEnergy(intent: Intent, plugged: Boolean) {
        val previous = HaloEventStore.flow.value.energy
        val continuing = previous?.takeIf { it.plugged == plugged }
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        HaloEventStore.setEnergy(
            EnergyHaloState(
                level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
                plugged = plugged,
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING,
                full = status == BatteryManager.BATTERY_STATUS_FULL,
                startedAt = continuing?.startedAt ?: SystemClock.elapsedRealtime(),
                recovered = continuing?.recovered ?: (previous == null && plugged),
                chargeRate = if (status == BatteryManager.BATTERY_STATUS_CHARGING) {
                    chargeRate(intent)
                } else {
                    ChargeRate.UNKNOWN
                },
            ),
        )
    }

    private fun chargeRate(intent: Intent): ChargeRate {
        val battery = context.getSystemService(BatteryManager::class.java) ?: return ChargeRate.UNKNOWN
        val current = runCatching { battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) }
            .getOrDefault(Int.MIN_VALUE)
        return ChargeRate.estimate(current, intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1))
    }

    private fun powerSaveEnabled(): Boolean {
        val manager = context.getSystemService(PowerManager::class.java) ?: return false
        return manager.isPowerSaveMode
    }

    private companion object {
        const val DEFAULT_LEVEL = 50

        /** Идентификаторы строк состояния: значение события переводится в месте публикации. */
        val ON = R.string.sources_state_on
        val OFF = R.string.sources_state_off
    }
}
