package dev.kapsula.island.service.sources

import dev.kapsula.island.core.model.NotificationCommand
import dev.kapsula.island.core.model.NotificationCommandRequest
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AlertConfig
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.KapsulaSettings
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AlertPublisherTest {

    private val kind = AlertCatalog.BATTERY_LOW.kind

    @Test
    fun `включённый алерт публикует событие с параметрами настроек`() = runTest {
        val received = mutableListOf<IslandEvent>()
        val job = launch { IslandEventBus.events.collect { received += it } }
        testScheduler.advanceUntilIdle() // даём подписке встать до публикации
        val publisher = AlertPublisher {
            KapsulaSettings(alerts = listOf(AlertConfig(kind = kind, enabled = true, durationMs = 5_000L)))
        }

        val published = publisher.publish(kind = kind, value = "12 %")

        testScheduler.advanceUntilIdle()
        assertTrue(published)
        assertEquals(1, received.size)
        assertEquals("Battery low", received.first().title)
        assertEquals("12 %", received.first().value)
        assertEquals(5_000L, received.first().durationMs)
        job.cancel()
    }

    @Test
    fun `выключенный алерт ничего не публикует`() = runTest {
        val received = mutableListOf<IslandEvent>()
        val job = launch { IslandEventBus.events.collect { received += it } }
        testScheduler.advanceUntilIdle()
        val publisher = AlertPublisher {
            KapsulaSettings(alerts = listOf(AlertConfig(kind = kind, enabled = false)))
        }

        val published = publisher.publish(kind = kind)

        testScheduler.advanceUntilIdle()
        assertFalse(published)
        assertTrue(received.isEmpty())
        job.cancel()
    }

    @Test
    fun `неизвестный вид события не публикуется`() {
        val publisher = AlertPublisher { KapsulaSettings() }

        assertFalse(publisher.publish(kind = dev.kapsula.island.core.model.IslandKind("unknown")))
    }

    @Test
    fun slowVisualConsumerCannotLoseCommandsSilently() = runTest {
        val job = launch { IslandEventBus.events.collect { kotlinx.coroutines.delay(1000) } }
        testScheduler.runCurrent()
        val before = IslandEventBus.dropped.get()
        repeat(40) { IslandEventBus.publish(IslandEvent(kind, "test")) }
        assertTrue(IslandEventBus.dropped.get() > before)
        val command = NotificationCommandRequest("test", NotificationCommand.OPEN)
        try {
            assertFalse(IslandEventBus.requestNotificationAction(command))
            IslandEventBus.commandHandler = { it == command }
            assertTrue(IslandEventBus.requestNotificationAction(command))
        } finally {
            IslandEventBus.commandHandler = null
            job.cancel()
        }
    }

    @Test
    fun screenshotNeedsBothPermissionAndConsumer() {
        val alert = AlertConfig(kind = AlertCatalog.SCREENSHOT_TAKEN.kind, enabled = true)
        val settings = KapsulaSettings(alerts = listOf(alert))
        assertFalse("screenshot" in sourceDemand(settings, false))
        assertTrue("screenshot" in sourceDemand(settings, true))
        val disabled = settings.copy(alerts = listOf(alert.copy(enabled = false)))
        assertFalse("screenshot" in sourceDemand(disabled, true))
        assertTrue(sourceDemand(settings.copy(island = settings.island.copy(enabled = false)), true).isEmpty())
    }
}
