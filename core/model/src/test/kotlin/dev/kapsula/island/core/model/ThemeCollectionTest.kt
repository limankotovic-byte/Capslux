package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ThemeCollectionTest {
    @Test
    fun `every selectable theme appears once in the four visual collections`() {
        val all = ThemeCollection.entries.flatMap { it.presets }
        val selectable = ThemePreset.entries.filterNot { it.retired }
        assertEquals(selectable.size, all.size)
        assertEquals(selectable.toSet(), all.toSet())
        assertEquals(listOf(14, 13, 8, 6), ThemeCollection.entries.map { it.presets.size })
        ThemeCollection.entries.forEach { collection ->
            assertTrue(collection.cover in collection.presets)
            collection.presets.forEach { assertEquals(collection, ThemeCollection.forPreset(it)) }
        }
    }

    @Test
    fun `standard starts with dynamic and classic and includes former unusual themes`() {
        assertEquals(listOf(ThemePreset.DYNAMIC, ThemePreset.CLASSIC), ThemeCollection.STANDARD.presets.take(2))
        listOf(
            ThemePreset.ECLIPSE_BLOOM,
            ThemePreset.VELVET_COSMOS,
            ThemePreset.SOLAR_DRIFT,
            ThemePreset.NEBULA_GENESIS,
            ThemePreset.OBSIDIAN_FLAME,
            ThemePreset.CRIMSON_NOVA,
            ThemePreset.BORDEAUX_PORCELAIN,
        ).forEach { assertEquals(ThemeCollection.STANDARD, ThemeCollection.forPreset(it)) }
        assertEquals(ThemeCollection.ART_HOUSE, ThemeCollection.forPreset(ThemePreset.AMBER_TERMINAL))
    }

    @Test
    fun `approved materials are in the premium showcase`() {
        assertEquals(ThemePreset.MIDNIGHT_BLOOM, ThemeCollection.PREMIUM.presets.first())
        listOf(
            ThemePreset.HOLOGRAPHIC_CHROME,
            ThemePreset.THERMAL_FLUX,
            ThemePreset.PRISM_OVERDRIVE,
            ThemePreset.KINTSUGI,
            ThemePreset.CATHEDRAL_GLASS,
            ThemePreset.LAVA_LOUNGE,
            ThemePreset.POLAR_REEF,
            ThemePreset.BIOLUMINESCENCE,
            ThemePreset.MIDNIGHT_BLOOM,
        ).forEach {
            assertEquals(ThemeCollection.PREMIUM, ThemeCollection.forPreset(it))
        }
        assertEquals(ThemeCollection.ART_HOUSE, ThemeCollection.forPreset(ThemePreset.MOCHI_CLAY))
        assertEquals(ThemeCollection.ART_HOUSE, ThemeCollection.forPreset(ThemePreset.AQUARELLE_ATELIER))
        assertTrue(!StudioMaterial.AQUARELLE.livingScene)
        assertEquals(ThemeCollection.ART_HOUSE, ThemeCollection.forPreset(ThemePreset.SUMI_NOIR))
        assertEquals(ThemeCollection.ART_HOUSE, ThemeCollection.forPreset(ThemePreset.BAUHAUS_1923))
        assertTrue(!StudioMaterial.SUMI.livingScene && !StudioMaterial.BAUHAUS.livingScene)
        assertEquals(ThemeCollection.ART_HOUSE, ThemeCollection.forPreset(ThemePreset.PAPER_DIMENSION))
        assertTrue(!StudioMaterial.PAPER_CUT.livingScene)
        assertEquals(ThemeCollection.THEMATIC, ThemeCollection.forPreset(ThemePreset.MIDNIGHT_PURR))
        assertTrue(StudioMaterial.PURR.livingScene)
        assertEquals(ThemeCollection.STANDARD, ThemeCollection.forPreset(ThemePreset.MATCHA_ATELIER))
    }
}
