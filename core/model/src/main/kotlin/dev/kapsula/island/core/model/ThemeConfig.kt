package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Светлая или тёмная схема (08 §2: сегменты «Светлая / Тёмная / Системная»). */
@Serializable
enum class DarkMode { LIGHT, DARK, SYSTEM }

@Serializable
enum class SceneMotion { STATIC, ECO, FULL }

/**
 * Оформление приложения (09 Этап 3, 02 §6): палитра из восьми, режим светлый/тёмный,
 * динамическая тема из обоев и своя палитра, собранная из одного цвета пользователя.
 *
 * [paletteId] — идентификатор палитры ([KapsulaPalettes]); «своя» палитра задаётся
 * [customAccentArgb], из которого строятся остальные ступени рампы.
 */
@Serializable
data class ThemeConfig(
    val paletteId: String = KapsulaPalettes.DEFAULT_ID,
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val customAccentArgb: Long? = null,
    /** Null identifies a legacy setting; the repository resolves it against the island. */
    val preset: ThemePreset? = null,
    val material: GlassMaterialConfig? = null,
    val sceneMotion: SceneMotion = SceneMotion.ECO,
) {
    fun resolvedPreset(): ThemePreset =
        preset?.canonical() ?: when {
            dynamicColor -> ThemePreset.DYNAMIC
            paletteId == KapsulaPalettes.NEON.id -> ThemePreset.QUANTUM_NIGHT
            else -> ThemePreset.LAVANDA
        }

    fun resolvedMaterial(): GlassMaterialConfig = (material ?: GlassMaterialConfig()).normalized()

    /** Палитра для пресета: длинный перечислительный when по каталогу тем, реальных ветвлений нет. */
    @Suppress("CyclomaticComplexMethod")
    fun resolvedPalette(): KapsulaPalette =
        when (resolvedPreset()) {
            ThemePreset.QUANTUM_NIGHT -> KapsulaPalettes.NEON
            ThemePreset.LIQUID_GLASS -> KapsulaPalettes.LIQUID_GLASS
            ThemePreset.CORAL_TIDE -> KapsulaPalettes.CORAL_TIDE
            ThemePreset.ECLIPSE_BLOOM -> KapsulaPalettes.ECLIPSE_BLOOM
            ThemePreset.VELVET_COSMOS -> KapsulaPalettes.VELVET_COSMOS
            ThemePreset.SOLAR_DRIFT -> KapsulaPalettes.SOLAR_DRIFT
            ThemePreset.NEBULA_GENESIS -> KapsulaPalettes.NEBULA_GENESIS
            ThemePreset.OBSIDIAN_FLAME -> KapsulaPalettes.OBSIDIAN_FLAME
            ThemePreset.CRIMSON_NOVA -> KapsulaPalettes.CRIMSON_NOVA
            ThemePreset.CLASSIC -> DualToneTheme.CLASSIC.palette
            ThemePreset.LAVANDA -> DualToneTheme.LAVANDA.palette
            ThemePreset.DYNAMIC -> DualToneTheme.DYNAMIC.palette
            ThemePreset.BORDEAUX_PORCELAIN -> DualToneTheme.BORDEAUX_PORCELAIN.palette
            ThemePreset.POLAR_REEF -> DualToneTheme.POLAR_REEF.palette
            ThemePreset.PRISM_OVERDRIVE -> DualToneTheme.PRISM_OVERDRIVE.palette
            ThemePreset.MATCHA_ATELIER -> DualToneTheme.MATCHA_ATELIER.palette
            ThemePreset.SCARLET_ALLOY -> DualToneTheme.SCARLET_ALLOY.palette
            ThemePreset.OPAL_AURA -> DualToneTheme.OPAL_AURA.palette
            ThemePreset.AMBER_TERMINAL -> DualToneTheme.AMBER_TERMINAL.palette
            ThemePreset.PAPER_CIRCUIT -> DualToneTheme.PAPER_CIRCUIT.palette
            ThemePreset.KINTSUGI -> DualToneTheme.KINTSUGI.palette
            ThemePreset.MOCHI_CLAY -> DualToneTheme.MOCHI_CLAY.palette
            ThemePreset.POP_FICTION -> DualToneTheme.POP_FICTION.palette
            ThemePreset.THERMAL_FLUX -> DualToneTheme.THERMAL_FLUX.palette
            ThemePreset.COPPER_RELIC -> DualToneTheme.COPPER_RELIC.palette
            ThemePreset.HOLOGRAPHIC_CHROME -> DualToneTheme.HOLOGRAPHIC_CHROME.palette
            ThemePreset.CATHEDRAL_GLASS -> DualToneTheme.CATHEDRAL_GLASS.palette
            ThemePreset.BIOLUMINESCENCE -> DualToneTheme.BIOLUMINESCENCE.palette
            ThemePreset.LAVA_LOUNGE -> DualToneTheme.LAVA_LOUNGE.palette
            ThemePreset.MIDNIGHT_BLOOM -> DualToneTheme.MIDNIGHT_BLOOM.palette
            ThemePreset.SAKURA_REVERIE -> DualToneTheme.SAKURA_REVERIE.palette
            ThemePreset.MIDNIGHT_SNOWFALL -> DualToneTheme.MIDNIGHT_SNOWFALL.palette
            ThemePreset.RAIN_VEIL -> DualToneTheme.RAIN_VEIL.palette
            ThemePreset.MOLTEN_RIFT -> DualToneTheme.MOLTEN_RIFT.palette
            ThemePreset.ABYSSAL_BLOOM -> DualToneTheme.ABYSSAL_BLOOM.palette
            ThemePreset.FRACTAL_ELEGANCE -> DualToneTheme.FRACTAL_ELEGANCE.palette
            ThemePreset.EMERALD_REGALIA -> DualToneTheme.EMERALD_REGALIA.palette
            ThemePreset.AMETHYST_DIAMOND -> DualToneTheme.AMETHYST_DIAMOND.palette
            ThemePreset.AQUARELLE_ATELIER -> DualToneTheme.AQUARELLE_ATELIER.palette
            ThemePreset.MIDNIGHT_PURR -> DualToneTheme.MIDNIGHT_PURR.palette
            ThemePreset.SUMI_NOIR -> DualToneTheme.SUMI_NOIR.palette
            ThemePreset.BAUHAUS_1923 -> DualToneTheme.BAUHAUS_1923.palette
            ThemePreset.PAPER_DIMENSION -> DualToneTheme.PAPER_DIMENSION.palette
        }
}
