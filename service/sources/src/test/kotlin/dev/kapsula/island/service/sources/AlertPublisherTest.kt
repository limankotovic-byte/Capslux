package dev.kapsula.island.service.sources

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
}
