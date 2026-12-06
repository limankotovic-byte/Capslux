package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MoltenMotionTest {
    @Test
    fun `molten is a distinct thematic living material`() {
        val preset = ThemePreset.MOLTEN_RIFT
        assertEquals(ThemeCollection.THEMATIC, ThemeCollection.forPreset(preset))
        assertEquals(StudioMaterial.MOLTEN, DualToneTheme.forPreset(preset)?.studio)
        assertTrue(StudioMaterial.MOLTEN.livingScene)
        val settings = SettingsSchema.DEFAULTS.withThemePreset(preset)
        assertEquals(preset, settings.resolvedPreset())
        assertEquals(IslandAppearance.MOLTEN_RIFT, settings.style.appearance)
        assertEquals(ThemePreset.BIOLUMINESCENCE, SettingsSchema.DEFAULTS.resolvedPreset())
    }

    @Test
    fun `motion is bounded and static has no embers`() {
        assertEquals(0, MoltenMotion.emberCount(SceneMotion.STATIC))
        assertTrue(MoltenMotion.emberCount(SceneMotion.ECO) < MoltenMotion.emberCount(SceneMotion.FULL))
        for (time in listOf(-1L, 0L, 5600L, Long.MAX_VALUE)) {
            val phase = MoltenMotion.phase(time, 8, 5600L)
            assertTrue(phase >= 0f && phase < 1f)
            assertTrue(MoltenMotion.heat(phase) in 0f..1f)
        }
    }
}
