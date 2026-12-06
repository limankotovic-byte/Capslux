package dev.kapsula.island.service.sources

import kotlin.math.roundToInt

/**
 * Батарея как чистая машина состояний: на вход — снимки состояния, на выход — сигналы.
 * Android-обвязка (`BatterySource`) только кормит её событиями системы.
 */
class BatteryTracker {

    private var initialized = false
    private var level = 0
    private var plugged = 0

    /** Первый снимок лишь синхронизирует состояние — событий не даёт. */
    fun onSnapshot(level: Int, plugged: Int): List<AlertSignal> {
        val wasInitialized = initialized
        val previousLevel = this.level
        val previousPlugged = this.plugged
        this.level = level
        this.plugged = plugged
        initialized = true
        if (!wasInitialized) return emptyList()

        val signals = mutableListOf<AlertSignal>()
        if (plugged != 0 && previousPlugged == 0) {
            signals += Signals.chargingStarted.copy(value = levelPercent(level))
        }
        if (plugged == 0 && previousPlugged != 0) {
            signals += Signals.chargingStopped.copy(value = levelPercent(level))
        }
        if (plugged != 0 && level >= FULL_LEVEL && previousLevel < FULL_LEVEL) {
            signals += Signals.batteryFull.copy(value = levelPercent(level))
        }
        if (plugged == 0 && level <= LOW_LEVEL && previousLevel > LOW_LEVEL) {
            signals += Signals.batteryLow.copy(value = levelPercent(level))
        }
        return signals
    }

    private fun levelPercent(level: Int): String = "$level %"

    private companion object {
        const val FULL_LEVEL = 100
        const val LOW_LEVEL = 15
    }
}

private const val PERCENT_BASE = 100f

/** Проценты для значения в капсуле. */
internal fun percentOf(value: Int, max: Int): String =
    if (max <= 0) "$value" else "${(value.toFloat() / max * PERCENT_BASE).roundToInt()} %"
