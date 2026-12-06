package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AlertResolverTest {
    private val kind = AlertCatalog.CHARGING_STARTED.kind

    @Test
    fun `без настроек берутся значения каталога`() {
        val resolved = AlertResolver.resolve(kind, KapsulaSettings())

        assertTrue(resolved?.enabled ?: false)
        assertEquals(4_000L, resolved?.durationMs)
        assertNull(resolved?.accentColorArgb)
        assertEquals(AlertCatalog.CHARGING_STARTED, resolved?.descriptor)
    }

    @Test
    fun `выключенный по умолчанию алерт не показывается`() {
        val resolved = AlertResolver.resolve(AlertCatalog.BATTERY_LOW.kind, KapsulaSettings())

        assertFalse(resolved?.enabled ?: true)
    }

    @Test
    fun `пользовательская настройка перекрывает каталог`() {
        val settings =
            KapsulaSettings(
                alerts =
                    listOf(
                        AlertConfig(
                            kind = kind,
                            enabled = false,
                            durationMs = 7_000L,
                            side = IslandSide.LEFT,
                            accentColorArgb = 0xFF8AD5A6,
                        ),
                    ),
            )

        val resolved = AlertResolver.resolve(kind, settings)

        assertFalse(resolved?.enabled ?: true)
        assertEquals(7_000L, resolved?.durationMs)
        assertEquals(IslandSide.LEFT, resolved?.side)
        assertEquals(0xFF8AD5A6, resolved?.accentColorArgb)
    }

    @Test
    fun `неизвестный вид события не разрешается`() {
        assertNull(AlertResolver.resolve(IslandKind("nope"), KapsulaSettings()))
    }

    @Test
    fun `конфигурация по умолчанию повторяет каталог`() {
        val config = AlertResolver.defaultConfig(AlertCatalog.VOLUME_CHANGED)

        assertEquals(AlertCatalog.VOLUME_CHANGED.kind, config.kind)
        assertEquals(4_000L, config.durationMs)
        assertTrue(config.enabled)
    }
}
