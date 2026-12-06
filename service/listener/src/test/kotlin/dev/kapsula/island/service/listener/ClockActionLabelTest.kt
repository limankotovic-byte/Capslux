package dev.kapsula.island.service.listener

import dev.kapsula.island.core.model.NotificationCommand
import dev.kapsula.island.core.model.OngoingClockMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ClockActionLabelTest {
    @Test
    fun `OEM clock labels are recognized only in clock context`() {
        val cases = mapOf(
            "Продолжить секундомер" to NotificationCommand.RESUME,
            "Возобновление" to NotificationCommand.RESUME,
            "Запустить таймер" to NotificationCommand.RESUME,
            "Отменить отсчёт" to NotificationCommand.CANCEL,
            "Сброс секундомера" to NotificationCommand.RESET,
            "Зафиксировать круг" to NotificationCommand.LAP,
            "Добавить минуту" to NotificationCommand.ADD_MINUTE,
        )
        cases.forEach { (label, expected) ->
            assertEquals(expected, NotificationActionExecutor.labelCommand(label, OngoingClockMode.STOPWATCH), label)
            assertNull(NotificationActionExecutor.labelCommand(label), label)
        }
        assertNull(NotificationActionExecutor.labelCommand("Unknown control", OngoingClockMode.COUNTDOWN))
    }

    @Test
    fun `localized clock labels map to real provider commands`() {
        val cases = mapOf(
            "ПАУЗА" to NotificationCommand.PAUSE,
            "Продолжить отсчёт" to NotificationCommand.RESUME,
            "Пуск" to NotificationCommand.RESUME,
            "Continue timer" to NotificationCommand.RESUME,
            "Продовжити" to NotificationCommand.RESUME,
            "Обнулить" to NotificationCommand.RESET,
            "Отменить таймер" to NotificationCommand.CANCEL,
            "Круг" to NotificationCommand.LAP,
            "+ 1 мин." to NotificationCommand.ADD_MINUTE,
        )
        cases.forEach { (label, expected) ->
            assertEquals(expected, NotificationActionExecutor.labelCommand(label), label)
        }
        assertNull(NotificationActionExecutor.labelCommand("Unknown control"))
    }
}
