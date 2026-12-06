package dev.kapsula.island.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

/** One preset controls the application and island. LIQUID_GLASS is the persisted Titanium Mist key. */
@Serializable(with = ThemePresetSerializer::class)
enum class ThemePreset(
    val islandAppearance: IslandAppearance,
) {
    CLASSIC(IslandAppearance.CLASSIC_DARK),
    LAVANDA(IslandAppearance.LAVANDA),
    DYNAMIC(IslandAppearance.DYNAMIC),
    QUANTUM_NIGHT(IslandAppearance.NEON),
    LIQUID_GLASS(IslandAppearance.LIQUID_GLASS),
    CORAL_TIDE(IslandAppearance.CORAL_TIDE),
    ECLIPSE_BLOOM(IslandAppearance.ECLIPSE_BLOOM),
    VELVET_COSMOS(IslandAppearance.VELVET_COSMOS),
    SOLAR_DRIFT(IslandAppearance.SOLAR_DRIFT),
    NEBULA_GENESIS(IslandAppearance.NEBULA_GENESIS),
    OBSIDIAN_FLAME(IslandAppearance.OBSIDIAN_FLAME),
    CRIMSON_NOVA(IslandAppearance.CRIMSON_NOVA),
    BORDEAUX_PORCELAIN(IslandAppearance.BORDEAUX_PORCELAIN),
    POLAR_REEF(IslandAppearance.POLAR_REEF),
    PRISM_OVERDRIVE(IslandAppearance.PRISM_OVERDRIVE),
    MATCHA_ATELIER(IslandAppearance.MATCHA_ATELIER),
    SCARLET_ALLOY(IslandAppearance.SCARLET_ALLOY),
    OPAL_AURA(IslandAppearance.OPAL_AURA),
    AMBER_TERMINAL(IslandAppearance.AMBER_TERMINAL),
    PAPER_CIRCUIT(IslandAppearance.PAPER_CIRCUIT),
    KINTSUGI(IslandAppearance.KINTSUGI),
    MOCHI_CLAY(IslandAppearance.MOCHI_CLAY),
    POP_FICTION(IslandAppearance.POP_FICTION),
    THERMAL_FLUX(IslandAppearance.THERMAL_FLUX),
    COPPER_RELIC(IslandAppearance.COPPER_RELIC),
    HOLOGRAPHIC_CHROME(IslandAppearance.HOLOGRAPHIC_CHROME),
    CATHEDRAL_GLASS(IslandAppearance.CATHEDRAL_GLASS),
    BIOLUMINESCENCE(IslandAppearance.BIOLUMINESCENCE),
    LAVA_LOUNGE(IslandAppearance.LAVA_LOUNGE),
    MIDNIGHT_BLOOM(IslandAppearance.MIDNIGHT_BLOOM),
    SAKURA_REVERIE(IslandAppearance.SAKURA_REVERIE),
    MIDNIGHT_SNOWFALL(IslandAppearance.MIDNIGHT_SNOWFALL),
    RAIN_VEIL(IslandAppearance.RAIN_VEIL),
    MOLTEN_RIFT(IslandAppearance.MOLTEN_RIFT),
    ABYSSAL_BLOOM(IslandAppearance.ABYSSAL_BLOOM),
    FRACTAL_ELEGANCE(IslandAppearance.FRACTAL_ELEGANCE),
    EMERALD_REGALIA(IslandAppearance.EMERALD_REGALIA),
    AMETHYST_DIAMOND(IslandAppearance.AMETHYST_DIAMOND),
    AQUARELLE_ATELIER(IslandAppearance.AQUARELLE_ATELIER),
    MIDNIGHT_PURR(IslandAppearance.MIDNIGHT_PURR),
    SUMI_NOIR(IslandAppearance.SUMI_NOIR),
    BAUHAUS_1923(IslandAppearance.BAUHAUS_1923),
    PAPER_DIMENSION(IslandAppearance.PAPER_DIMENSION),
    ;

    /** Retain old serialized identifiers without offering retired visual themes. */
    val retired: Boolean get() = this == EMERALD_REGALIA || this == AMETHYST_DIAMOND

    fun canonical(): ThemePreset = if (retired) BIOLUMINESCENCE else this
}

/**
 * Неизвестный пресет из другой сборки читается как QUANTUM_NIGHT — совместимый
 * резервный пресет: сохранённые настройки остаются пригодными, а тему можно
 * выбрать заново в интерфейсе.
 */
object ThemePresetSerializer :
    KSerializer<ThemePreset> by FallbackEnumSerializer(
        serialName = "ThemePreset",
        entries = ThemePreset.entries,
        fallback = ThemePreset.QUANTUM_NIGHT,
    )

/** Legacy optical fields remain readable in backups; only Android blur is active. */
@Serializable
data class GlassMaterialConfig(
    val enabled: Boolean = false,
    val opacityPercent: Int = 72,
    val frostPercent: Int = 15,
    val refractionPercent: Int = 65,
    val dispersionPercent: Int = 12,
    val highlightsPercent: Int = 80,
    /** Opt-in compositor blur for the external overlay, independent of the theme. */
    val systemBlurEnabled: Boolean = false,
    val systemBlurRadiusDp: Int = 18,
) {
    fun normalized(): GlassMaterialConfig {
        if (!enabled && isInRange()) return this
        return copy(
            enabled = false,
            opacityPercent = opacityPercent.coerceIn(MIN_OPACITY_PERCENT, PERCENT_MAX),
            frostPercent = frostPercent.coerceIn(0, PERCENT_MAX),
            refractionPercent = refractionPercent.coerceIn(0, PERCENT_MAX),
            dispersionPercent = dispersionPercent.coerceIn(0, PERCENT_MAX),
            highlightsPercent = highlightsPercent.coerceIn(0, PERCENT_MAX),
            systemBlurRadiusDp = systemBlurRadiusDp.coerceIn(0, MAX_BLUR_RADIUS_DP),
        )
    }

    /** Все поля уже в допустимых границах — нормализация ничего не изменит. */
    private fun isInRange(): Boolean =
        opacityPercent in MIN_OPACITY_PERCENT..PERCENT_MAX &&
            frostPercent in 0..PERCENT_MAX &&
            refractionPercent in 0..PERCENT_MAX &&
            dispersionPercent in 0..PERCENT_MAX &&
            highlightsPercent in 0..PERCENT_MAX &&
            systemBlurRadiusDp in 0..MAX_BLUR_RADIUS_DP

    companion object {
        val Clear = GlassMaterialConfig()

        private const val PERCENT_MAX = 100

        /** Материал не может стать полностью прозрачным: под капсулой должен читаться фон. */
        private const val MIN_OPACITY_PERCENT = 30
        private const val MAX_BLUR_RADIUS_DP = 36
    }
}

/**
 * Legacy files lacked an explicit preset. Keep the existing island's non-classic
 * appearance first, otherwise promote the old Neon app palette. No other settings reset.
 */
fun KapsulaSettings.resolvedPreset(): ThemePreset =
    when {
        theme.preset == ThemePreset.CLASSIC && style.appearance == IslandAppearance.CLASSIC -> ThemePreset.LAVANDA
        theme.preset != null -> theme.preset.canonical()
        theme.dynamicColor -> ThemePreset.DYNAMIC
        else -> APPEARANCE_PRESETS[style.appearance]?.canonical() ?: legacyPalettePreset()
    }

/** Таблица «зеркало стиля → тема»: тот же порядок проверок, но без цепочки из 14 ветвей. */
private val APPEARANCE_PRESETS =
    mapOf(
        IslandAppearance.CLASSIC_DARK to ThemePreset.CLASSIC,
        IslandAppearance.LAVANDA to ThemePreset.LAVANDA,
        IslandAppearance.DYNAMIC to ThemePreset.DYNAMIC,
        IslandAppearance.ECLIPSE_BLOOM to ThemePreset.ECLIPSE_BLOOM,
        IslandAppearance.VELVET_COSMOS to ThemePreset.VELVET_COSMOS,
        IslandAppearance.SOLAR_DRIFT to ThemePreset.SOLAR_DRIFT,
        IslandAppearance.NEBULA_GENESIS to ThemePreset.NEBULA_GENESIS,
        IslandAppearance.OBSIDIAN_FLAME to ThemePreset.OBSIDIAN_FLAME,
        IslandAppearance.CRIMSON_NOVA to ThemePreset.CRIMSON_NOVA,
        IslandAppearance.CORAL_TIDE to ThemePreset.CORAL_TIDE,
        IslandAppearance.LIQUID_GLASS to ThemePreset.LIQUID_GLASS,
        IslandAppearance.NEON to ThemePreset.QUANTUM_NIGHT,
    ) + ThemePreset.entries.associateBy { it.islandAppearance }

/** Старый файл без пресета: неоновая палитра повышалась до Quantum Night, иначе — Lavanda. */
private fun KapsulaSettings.legacyPalettePreset(): ThemePreset =
    if (theme.paletteId == KapsulaPalettes.NEON.id && !theme.dynamicColor) {
        ThemePreset.QUANTUM_NIGHT
    } else {
        ThemePreset.LAVANDA
    }

/** Theme is authoritative after selection. The legacy style mirror serves old renderer call sites. */
fun KapsulaSettings.synchronizeAppearance(): KapsulaSettings {
    val preset = resolvedPreset()
    val canonical = theme.copy(preset = preset)
    val material = canonical.resolvedMaterial()
    val fixedTheme =
        canonical.copy(
            paletteId = KapsulaPalettes.DEFAULT_ID,
            dynamicColor = preset == ThemePreset.DYNAMIC,
            customAccentArgb = null,
            material = material,
        )
    return copy(
        theme = fixedTheme,
        style = style.copy(appearance = preset.islandAppearance, material = material),
    )
}

fun KapsulaSettings.withThemePreset(preset: ThemePreset): KapsulaSettings {
    // Студийная палитра пресета переводит волновой градиент на тему,
    // пока пользователь не задал собственные цвета слияния.
    val studioPreset = DualToneTheme.forPreset(preset)?.studio != null
    val untouchedHaloPalette = halo.useCurrentTheme && halo.paletteMode == HaloPaletteMode.WAVE_GRADIENT
    val noCustomFusion = halo.fusionPalette == null && halo.customFusionColors.isEmpty()
    return copy(
        style = style.copy(appearance = preset.islandAppearance),
        halo =
            if (studioPreset && untouchedHaloPalette && noCustomFusion) {
                halo.copy(paletteMode = HaloPaletteMode.THEME)
            } else {
                halo
            },
        theme =
            theme.copy(
                preset = preset,
                paletteId = KapsulaPalettes.DEFAULT_ID,
                dynamicColor = preset == ThemePreset.DYNAMIC,
                customAccentArgb = null,
                material = theme.resolvedMaterial(),
            ),
    ).synchronizeAppearance()
}

fun KapsulaSettings.withGlassMaterial(material: GlassMaterialConfig): KapsulaSettings =
    copy(theme = theme.copy(preset = resolvedPreset(), material = material.normalized())).synchronizeAppearance()

/** Shared fresh-install and reset values. */
fun KapsulaSettings.resetCardEffects(): KapsulaSettings =
    withGlassMaterial(GlassMaterialConfig(systemBlurEnabled = true, systemBlurRadiusDp = 18)).let {
        it.copy(style = it.style.copy(theme = IslandThemeOptions(opacityPercent = 60, glowPercent = 88)))
    }
