package dev.kapsula.island.core.model

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppearanceProfileTest {
    @Test
    fun `new installations use bioluminescence`() {
        assertEquals(ThemePreset.BIOLUMINESCENCE, SettingsSchema.DEFAULTS.resolvedPreset())
        assertEquals(IslandAppearance.BIOLUMINESCENCE, SettingsSchema.DEFAULTS.style.appearance)
        assertEquals(HaloPaletteMode.THEME, SettingsSchema.DEFAULTS.halo.paletteMode)
        assertTrue(SettingsSchema.DEFAULTS.style.material.systemBlurEnabled)
        assertEquals(18, SettingsSchema.DEFAULTS.style.material.systemBlurRadiusDp)
        assertEquals(60, SettingsSchema.DEFAULTS.style.theme.opacityPercent)
        assertEquals(88, SettingsSchema.DEFAULTS.style.theme.glowPercent)
    }

    @Test
    fun `legacy liquid selection keeps its slot but disables optics`() {
        val shape = PillStyle(cornerRadius = 37)
        val old =
            KapsulaSettings(
                theme = ThemeConfig(material = GlassMaterialConfig(enabled = true, systemBlurEnabled = true)),
                style = StyleConfig(collapsed = shape, appearance = IslandAppearance.LIQUID_GLASS),
            )
        val migrated = old.synchronizeAppearance()
        assertEquals(ThemePreset.LIQUID_GLASS, migrated.theme.preset)
        assertEquals(shape, migrated.style.collapsed)
        assertFalse(migrated.style.material.enabled)
        assertTrue(migrated.style.material.systemBlurEnabled)
        assertEquals(migrated, migrated.synchronizeAppearance())
    }

    @Test
    fun `classic is graphite regardless of previous palette`() {
        val old = KapsulaSettings(theme = ThemeConfig(paletteId = KapsulaPalettes.OCEAN.id, dynamicColor = true))
        val classic = old.withThemePreset(ThemePreset.CLASSIC)
        assertEquals(DualToneTheme.CLASSIC.palette, classic.theme.resolvedPalette())
        assertEquals(KapsulaPalettes.DEFAULT_ID, classic.theme.paletteId)
        assertFalse(classic.theme.dynamicColor)
    }

    @Test
    fun `system blur is independent across all presets`() {
        val initial =
            KapsulaSettings().withGlassMaterial(
                GlassMaterialConfig(enabled = true, systemBlurEnabled = true, systemBlurRadiusDp = 99),
            )
        ThemePreset.entries.filterNot { it.retired }.forEach { preset ->
            val settings = initial.withThemePreset(preset)
            assertEquals(preset, settings.resolvedPreset())
            assertFalse(settings.style.material.enabled)
            assertTrue(settings.style.material.systemBlurEnabled)
            assertEquals(36, settings.style.material.systemBlurRadiusDp)
        }
    }

    @Test
    fun `dual tone presets synchronize island and halo colors`() {
        DualToneTheme.selectable.forEach { theme ->
            val preset = ThemePreset.entries.first { it.islandAppearance == theme.appearance }
            val settings = SettingsSchema.DEFAULTS.withThemePreset(preset)
            assertEquals(theme.appearance, settings.style.appearance)
            assertEquals(theme.primary, settings.theme.resolvedPalette().accent)
            assertEquals(theme.secondary, settings.theme.resolvedPalette().mid)
            assertEquals(settings, settings.synchronizeAppearance())
        }
    }

    @Test
    fun `new spectral presets survive serialization and preserve all accents`() {
        val themes = listOf(DualToneTheme.NEBULA_GENESIS, DualToneTheme.OBSIDIAN_FLAME, DualToneTheme.CRIMSON_NOVA)
        assertEquals(listOf(4, 3, 3), themes.map { it.rimColors.size })
        themes.forEach { theme ->
            val preset = ThemePreset.entries.first { it.islandAppearance == theme.appearance }
            val settings = SettingsSchema.DEFAULTS.withThemePreset(preset)
            val restored =
                Json.decodeFromString(
                    KapsulaSettings.serializer(),
                    Json.encodeToString(KapsulaSettings.serializer(), settings),
                )
            assertEquals(preset, restored.resolvedPreset())
            assertEquals(theme.rimColors, DualToneTheme.forPreset(restored.resolvedPreset())?.rimColors)
            assertEquals(settings, restored.synchronizeAppearance())
        }
    }

    @Test
    fun `reset effects preserves preset and unrelated settings`() {
        val selected = SettingsSchema.DEFAULTS.withThemePreset(ThemePreset.DYNAMIC)
        val changed = selected.withGlassMaterial(GlassMaterialConfig(systemBlurEnabled = false))
        assertEquals(selected, changed.resetCardEffects())
        assertTrue(selected.theme.dynamicColor)
        val legacy = KapsulaSettings(theme = ThemeConfig(preset = ThemePreset.CLASSIC))
        assertEquals(ThemePreset.LAVANDA, legacy.synchronizeAppearance().resolvedPreset())
    }

    @Test
    fun `all studio themes restore their distinctive material and halo palette`() {
        val themes = DualToneTheme.selectable.filter { it.studio != null }
        assertEquals(29, themes.size)
        assertEquals(29, themes.map { it.studio }.distinct().size)
        assertEquals(StudioGroup.entries.toSet(), themes.map { it.studio!!.group }.toSet())
        themes.forEach { theme ->
            val studio = requireNotNull(theme.studio)
            assertTrue(studio.swatches.size in 2..4)
            // Molten and Fractal use dedicated native painters instead of generic motifs.
            if (!studio.gemstone &&
                !studio.artPrint && studio !in
                setOf(StudioMaterial.MOLTEN, StudioMaterial.FRACTAL, StudioMaterial.AQUARELLE, StudioMaterial.PURR)
            ) {
                assertTrue(studio.lines.isNotEmpty() || studio.dots.isNotEmpty() || studio.patches.isNotEmpty())
            }
            val preset = ThemePreset.entries.first { it.islandAppearance == theme.appearance }
            val selected = KapsulaSettings().withThemePreset(preset)
            val encoded = Json.encodeToString(KapsulaSettings.serializer(), selected)
            val restored = Json.decodeFromString(KapsulaSettings.serializer(), encoded)
            assertEquals(preset, restored.resolvedPreset())
            assertEquals(theme.palette, restored.theme.resolvedPalette())
            assertEquals(theme.palette, KapsulaPalettes.byId(theme.id))
            assertEquals(HaloPaletteMode.THEME, restored.halo.paletteMode)
        }
    }

    @Test
    fun `retired gemstone themes migrate without resetting unrelated preferences`() {
        listOf(ThemePreset.EMERALD_REGALIA, ThemePreset.AMETHYST_DIAMOND).forEach { retired ->
            val old =
                KapsulaSettings(
                    theme = ThemeConfig(preset = retired),
                    style = StyleConfig(appearance = retired.islandAppearance),
                )
            val migrated = old.synchronizeAppearance()
            assertEquals(ThemePreset.BIOLUMINESCENCE, migrated.resolvedPreset())
            assertEquals(IslandAppearance.BIOLUMINESCENCE, migrated.style.appearance)
            assertEquals(old.island, migrated.island)
            assertEquals(old.halo, migrated.halo)
        }
    }

    @Test
    fun `studio selection preserves explicit halo colors`() {
        val halo = HaloConfig(paletteMode = HaloPaletteMode.SOLID, useCurrentTheme = false)
        val selected = KapsulaSettings(halo = halo).withThemePreset(ThemePreset.MIDNIGHT_BLOOM)
        assertEquals(halo, selected.halo)
    }

    @Test
    fun `material inputs are bounded`() {
        val config = GlassMaterialConfig(opacityPercent = -1, refractionPercent = 120).normalized()
        assertEquals(30, config.opacityPercent)
        assertEquals(100, config.refractionPercent)
    }
}
