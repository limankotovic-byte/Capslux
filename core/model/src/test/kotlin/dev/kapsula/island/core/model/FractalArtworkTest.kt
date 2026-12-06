package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.hypot

class FractalArtworkTest {
    @Test
    fun `spirals stay finite and contained`() {
        val curves = FractalArtwork.curves
        assertEquals(28, curves.size)
        assertTrue(curves.all { it.colorIndex in 0..3 && it.points.size == 121 })
        assertTrue(curves.flatMap { it.points }.all { hypot(it.x, it.y) <= 1.001f })
        val arm = curves.first().points
        assertTrue(hypot(arm.first().x, arm.first().y) < hypot(arm.last().x, arm.last().y))
    }

    @Test
    fun `fractal is premium and does not start a living scene`() {
        val preset = ThemePreset.FRACTAL_ELEGANCE
        assertEquals(ThemeCollection.PREMIUM, ThemeCollection.forPreset(preset))
        assertEquals(StudioMaterial.FRACTAL, DualToneTheme.forPreset(preset)?.studio)
        assertFalse(StudioMaterial.FRACTAL.livingScene)
        assertEquals(preset, SettingsSchema.DEFAULTS.withThemePreset(preset).resolvedPreset())
        assertEquals(ThemePreset.BIOLUMINESCENCE, SettingsSchema.DEFAULTS.resolvedPreset())
    }
}
