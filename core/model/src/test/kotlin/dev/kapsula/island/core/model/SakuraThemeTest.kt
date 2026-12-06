package dev.kapsula.island.core.model

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SakuraThemeTest {
    @Test
    fun `sakura and motion mode round trip without changing island settings`() {
        val old = SettingsSchema.DEFAULTS
        val new =
            old
                .withThemePreset(ThemePreset.SAKURA_REVERIE)
                .let { it.copy(theme = it.theme.copy(sceneMotion = SceneMotion.FULL)) }
        val restored =
            Json.decodeFromString(
                KapsulaSettings.serializer(),
                Json.encodeToString(KapsulaSettings.serializer(), new),
            )
        assertEquals(ThemePreset.SAKURA_REVERIE, restored.resolvedPreset())
        assertEquals(ThemeCollection.THEMATIC, ThemeCollection.forPreset(restored.resolvedPreset()))
        assertEquals(SceneMotion.FULL, restored.theme.sceneMotion)
        assertEquals(old.island, restored.island)
        assertEquals(DualToneTheme.SAKURA_REVERIE.palette, restored.theme.resolvedPalette())
    }
}
