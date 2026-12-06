package dev.kapsula.island.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SettingsEnumFallbackTest {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    @Test
    fun `тема из другой сборки не ломает чтение настроек`() {
        val decoded =
            json.decodeFromString(
                KapsulaSettings.serializer(),
                storedSettings(appearance = "FUTURE_UNKNOWN_THEME", preset = "FUTURE_UNKNOWN_THEME"),
            )
        assertEquals(IslandAppearance.NEON, decoded.style.appearance)
        assertEquals(ThemePreset.QUANTUM_NIGHT, decoded.theme.preset)
    }

    @Test
    fun `известные значения читаются без подмены`() {
        val decoded =
            json.decodeFromString(
                KapsulaSettings.serializer(),
                storedSettings(appearance = "NEON", preset = "QUANTUM_NIGHT"),
            )
        assertEquals(IslandAppearance.NEON, decoded.style.appearance)
        assertEquals(ThemePreset.QUANTUM_NIGHT, decoded.theme.preset)
    }

    @Test
    fun `после отката оформление приводится к пресету`() {
        val decoded =
            json
                .decodeFromString(
                    KapsulaSettings.serializer(),
                    storedSettings(appearance = "FUTURE_UNKNOWN_THEME", preset = "FUTURE_UNKNOWN_THEME"),
                ).synchronizeAppearance()
        assertEquals(ThemePreset.QUANTUM_NIGHT, decoded.theme.preset)
        assertEquals(IslandAppearance.NEON, decoded.style.appearance)
    }

    @Test
    fun `запись остаётся строкой имени`() {
        val text = json.encodeToString(IslandAppearance.serializer(), IslandAppearance.LAVANDA)
        assertEquals("\"LAVANDA\"", text)
        assertEquals(IslandAppearance.LAVANDA, json.decodeFromString(IslandAppearance.serializer(), text))
    }

    private fun storedSettings(
        appearance: String,
        preset: String,
    ): String {
        val base = json.encodeToJsonElement(KapsulaSettings.serializer(), SettingsSchema.DEFAULTS).jsonObject
        val style = base.getValue("style").jsonObject + ("appearance" to JsonPrimitive(appearance))
        val theme = base.getValue("theme").jsonObject + ("preset" to JsonPrimitive(preset))
        val patched = base + mapOf("style" to JsonObject(style), "theme" to JsonObject(theme))
        return json.encodeToString(JsonObject.serializer(), JsonObject(patched))
    }
}
