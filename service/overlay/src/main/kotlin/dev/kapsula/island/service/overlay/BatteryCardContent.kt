package dev.kapsula.island.service.overlay

import android.content.Context
import dev.kapsula.island.core.model.ChargeRate
import dev.kapsula.island.core.model.EnergyHaloState
import dev.kapsula.island.core.render.IslandContent
import kotlin.math.roundToInt

internal object BatteryCardContent {
    fun isBatteryCard(value: IslandContent): Boolean = when (value.kind?.id) {
        "charging_started", "charging_stopped", "battery_full", "battery_low" -> true
        else -> false
    }

    fun update(
        context: Context,
        value: IslandContent,
        energy: EnergyHaloState?,
        expanded: Boolean,
    ): IslandContent {
        val expandedBattery = isBatteryCard(value) && expanded
        val level = energy?.progress
        return when {
            !expandedBattery || energy == null -> value
            else -> value.copy(
                title = if (energy.plugged) batteryTitle(context, energy) else value.title,
                value = level?.let { "${(it * PERCENT_SCALE).roundToInt()}%" }.orEmpty(),
                chargeLevel = level,
                chargingVisual = energy.charging,
            )
        }
    }

    private fun batteryTitle(context: Context, energy: EnergyHaloState): String {
        val id = when {
            energy.full -> R.string.overlay_charge_full
            !energy.charging -> R.string.overlay_charge_paused
            energy.chargeRate == ChargeRate.FAST -> R.string.overlay_charge_fast
            energy.chargeRate == ChargeRate.SLOW -> R.string.overlay_charge_slow
            else -> R.string.overlay_charge_normal
        }
        return context.getString(id)
    }

    private const val PERCENT_SCALE = 100f
}
