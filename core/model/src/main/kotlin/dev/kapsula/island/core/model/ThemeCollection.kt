package dev.kapsula.island.core.model

/** Gallery collections are presentation-only. StudioGroup still describes rendering materials.
 * Premium is an artistic category, not a purchase or entitlement.
 */
enum class ThemeCollection(
    val cover: ThemePreset,
    val presets: List<ThemePreset>,
) {
    STANDARD(
        ThemePreset.QUANTUM_NIGHT,
        listOf(
            ThemePreset.DYNAMIC,
            ThemePreset.CLASSIC,
            ThemePreset.LAVANDA,
            ThemePreset.QUANTUM_NIGHT,
            ThemePreset.LIQUID_GLASS,
            ThemePreset.CORAL_TIDE,
            ThemePreset.MATCHA_ATELIER,
            ThemePreset.ECLIPSE_BLOOM,
            ThemePreset.VELVET_COSMOS,
            ThemePreset.SOLAR_DRIFT,
            ThemePreset.NEBULA_GENESIS,
            ThemePreset.OBSIDIAN_FLAME,
            ThemePreset.CRIMSON_NOVA,
            ThemePreset.BORDEAUX_PORCELAIN,
        ),
    ),
    PREMIUM(
        ThemePreset.MIDNIGHT_BLOOM,
        listOf(
            ThemePreset.MIDNIGHT_BLOOM,
            ThemePreset.HOLOGRAPHIC_CHROME,
            ThemePreset.THERMAL_FLUX,
            ThemePreset.PRISM_OVERDRIVE,
            ThemePreset.POLAR_REEF,
            ThemePreset.SCARLET_ALLOY,
            ThemePreset.OPAL_AURA,
            ThemePreset.KINTSUGI,
            ThemePreset.COPPER_RELIC,
            ThemePreset.CATHEDRAL_GLASS,
            ThemePreset.BIOLUMINESCENCE,
            ThemePreset.LAVA_LOUNGE,
            ThemePreset.FRACTAL_ELEGANCE,
        ),
    ),
    ART_HOUSE(
        ThemePreset.MOCHI_CLAY,
        listOf(
            ThemePreset.MOCHI_CLAY,
            ThemePreset.PAPER_CIRCUIT,
            ThemePreset.POP_FICTION,
            ThemePreset.AMBER_TERMINAL,
            ThemePreset.AQUARELLE_ATELIER,
            ThemePreset.SUMI_NOIR,
            ThemePreset.BAUHAUS_1923,
            ThemePreset.PAPER_DIMENSION,
        ),
    ),
    THEMATIC(
        ThemePreset.SAKURA_REVERIE,
        listOf(
            ThemePreset.SAKURA_REVERIE,
            ThemePreset.MIDNIGHT_SNOWFALL,
            ThemePreset.RAIN_VEIL,
            ThemePreset.MOLTEN_RIFT,
            ThemePreset.ABYSSAL_BLOOM,
            ThemePreset.MIDNIGHT_PURR,
        ),
    ),
    ;

    companion object {
        fun forPreset(preset: ThemePreset): ThemeCollection = entries.first { preset.canonical() in it.presets }
    }
}
