package dev.kapsula.island.service.sources

import dev.kapsula.island.core.model.AlertCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BatteryTrackerTest {

    @Test
    fun `первый снимок только синхронизирует состояние`() {
        val tracker = BatteryTracker()

        assertTrue(tracker.onSnapshot(level = 50, plugged = 0).isEmpty())
        // Тот же снимок повторно — тоже без событий.
        assertTrue(tracker.onSnapshot(level = 50, plugged = 0).isEmpty())
    }

    @Test
    fun `подключение питания даёт событие о начале зарядки`() {
        val tracker = BatteryTracker()
        tracker.onSnapshot(level = 40, plugged = 0)

        val signals = tracker.onSnapshot(level = 40, plugged = PLUGGED_AC)

        assertEquals(1, signals.size)
        assertEquals(AlertCatalog.CHARGING_STARTED.kind, signals.first().kind)
        assertEquals("40 %", signals.first().value)
    }

    @Test
    fun `отключение питания даёт событие об остановке зарядки`() {
        val tracker = BatteryTracker()
        tracker.onSnapshot(level = 80, plugged = PLUGGED_AC)

        val signals = tracker.onSnapshot(level = 80, plugged = 0)

        assertEquals(listOf(AlertCatalog.CHARGING_STOPPED.kind), signals.map { it.kind })
    }

    @Test
    fun `заряд до сотни во время зарядки даёт событие о полной батарее`() {
        val tracker = BatteryTracker()
        tracker.onSnapshot(level = 99, plugged = PLUGGED_AC)

        val signals = tracker.onSnapshot(level = 100, plugged = PLUGGED_AC)

        assertEquals(listOf(AlertCatalog.BATTERY_FULL.kind), signals.map { it.kind })
    }

    @Test
    fun `разряд ниже порога без питания даёт событие о низком заряде`() {
        val tracker = BatteryTracker()
        tracker.onSnapshot(level = 20, plugged = 0)

        val signals = tracker.onSnapshot(level = 15, plugged = 0)

        assertEquals(listOf(AlertCatalog.BATTERY_LOW.kind), signals.map { it.kind })
    }

    @Test
    fun `зарядка на низком уровне не считается низким зарядом`() {
        val tracker = BatteryTracker()
        tracker.onSnapshot(level = 20, plugged = PLUGGED_AC)

        val signals = tracker.onSnapshot(level = 14, plugged = PLUGGED_AC)

        assertTrue(signals.none { it.kind == AlertCatalog.BATTERY_LOW.kind })
    }

    @Test
    fun `проценты считаются от максимума`() {
        assertEquals("50 %", percentOf(50, 100))
        assertEquals("0 %", percentOf(0, 100))
        assertEquals("7 %", percentOf(1, 15))
        assertEquals("3", percentOf(3, 0))
    }

    private companion object {
        const val PLUGGED_AC = 1
    }
}
