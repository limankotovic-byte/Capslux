package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AlertCatalogTest {
    @Test
    fun `каталог содержит 40 оповещений (F-05)`() {
        assertEquals(EXPECTED_ALERTS, AlertCatalog.NOTIFICATION_ALERTS.size)
    }

    @Test
    fun `медиа-строка живёт вне основных оповещений и включена`() {
        assertTrue(AlertCatalog.ALL.contains(AlertCatalog.MEDIA))
        assertTrue(AlertCatalog.MEDIA.sticky)
        assertTrue(AlertCatalog.MEDIA.defaultEnabled)
        assertTrue(AlertCatalog.NOTIFICATION_ALERTS.none { it.group == AlertGroup.MEDIA })
    }

    @Test
    fun `идентификаторы уникальны и непусты`() {
        val ids = AlertCatalog.ALL.map { it.kind.id }
        assertEquals(ids.size, ids.distinct().size)
        assertTrue(ids.none(String::isBlank))
        assertEquals(
            AlertCatalog.ALL.size,
            AlertCatalog.ALL
                .map { it.title }
                .distinct()
                .size,
        )
    }

    @Test
    fun `шесть групп заполнены в ожидаемом размере (05 §1)`() {
        val expected =
            mapOf(
                AlertGroup.BATTERY to 5,
                AlertGroup.NETWORK to 13,
                AlertGroup.BLUETOOTH_USB to 5,
                AlertGroup.SOUND_SCREEN to 7,
                AlertGroup.PRIVACY to 8,
                AlertGroup.APPS to 2,
            )
        expected.forEach { (group, size) ->
            assertEquals(size, AlertCatalog.byGroup(group).size, "группа $group")
        }
        assertEquals(EXPECTED_ALERTS, expected.values.sum())
    }

    @Test
    fun `по умолчанию включены четыре оповещения, как в оригинале (05 §1)`() {
        val enabled = AlertCatalog.NOTIFICATION_ALERTS.filter(AlertDescriptor::defaultEnabled)

        assertEquals(4, enabled.size)
        assertTrue(enabled.any { it.kind == AlertCatalog.CHARGING_STARTED.kind })
        assertTrue(enabled.any { it.kind == AlertCatalog.WIFI_CONNECTED.kind })
        assertTrue(enabled.any { it.kind == AlertCatalog.VOLUME_CHANGED.kind })
        assertTrue(enabled.any { it.kind == AlertCatalog.FLASHLIGHT_ON.kind })
    }

    @Test
    fun `длительность четыре секунды у четырёх алертов каталога`() {
        val long = AlertCatalog.NOTIFICATION_ALERTS.filter { it.defaultDurationMs == 4_000L }

        assertEquals(4, long.size)
        assertEquals(3_000L, AlertCatalog.DEFAULT_DURATION_MS)
    }

    @Test
    fun `поиск по идентификатору находит описание и не находит чужих`() {
        assertNotNull(AlertCatalog.find(AlertCatalog.BATTERY_LOW.kind))
        assertNull(AlertCatalog.find(IslandKind("unknown_kind")))
    }

    @Test
    fun `passive screen and Wi-Fi alerts do not require optional permissions`() {
        assertNull(AlertCatalog.BRIGHTNESS_CHANGED.permission)
        assertNull(AlertCatalog.ROTATION_LOCKED.permission)
        assertNull(AlertCatalog.WIFI_CONNECTED.permission)
        assertNull(AlertCatalog.WIFI_DISCONNECTED.permission)
        assertNull(AlertCatalog.NFC_ENABLED.permission)
        assertNull(AlertCatalog.LOCATION_ENABLED.permission)
        assertEquals(AlertPermission.PHONE_STATE, AlertCatalog.MOBILE_DATA_ENABLED.permission)
        assertEquals(AlertPermission.FINE_LOCATION, AlertCatalog.LOCATION_ACTIVE.permission)
    }

    private companion object {
        const val EXPECTED_ALERTS = 40
    }
}
