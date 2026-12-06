package dev.kapsula.island.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

/** Заливка фона капсулы (02 §4.2: «Прозрачность фона»). */
@Serializable
data class FillStyle(
    /** Свой цвет фона; null — почти чёрный полупрозрачный из токенов ядра. */
    val colorArgb: Long? = null,
    /** Непрозрачность фона в процентах (по умолчанию 94 %, 02 §4.2). */
    val opacityPercent: Int? = DEFAULT_OPACITY_PERCENT,
) {
    companion object {
        const val DEFAULT_OPACITY_PERCENT: Int = 94
    }
}

/** Контур капсулы (02 §4.2: блок «КОНТУР»). */
@Serializable
data class OutlineStyle(
    /** Цвет контура; по умолчанию #D8BDF8 из токенов ядра. */
    val colorArgb: Long? = null,
    /** Толщина контура в dp (по умолчанию 0,3 dp, 02 §4.2). */
    val widthDp: Float? = null,
    /** Прозрачность контура в процентах (по умолчанию 14 %, 02 §4.2). */
    val opacityPercent: Int? = null,
) {
    companion object {
        const val DEFAULT_WIDTH_DP: Float = 0.3f
        const val DEFAULT_OPACITY_PERCENT: Int = 14
    }
}

/**
 * Стиль одной из форм капсулы (свернутая/развернутая).
 * Значения по умолчанию — токены из 02 §4.2 (фон 94 %, скругление 100 %, тень 28 %).
 */
@Serializable
data class PillStyle(
    val fill: FillStyle = FillStyle(),
    /** Скругление углов в процентах, 100 — полная пилюля. */
    val cornerRadius: Int? = DEFAULT_CORNER_PERCENT,
    /** Интенсивность тени в процентах. */
    val shadowIntensity: Int? = DEFAULT_SHADOW_PERCENT,
    val outline: OutlineStyle = OutlineStyle(),
) {
    companion object {
        const val DEFAULT_CORNER_PERCENT: Int = 100
        const val DEFAULT_SHADOW_PERCENT: Int = 28
    }
}

/** Тема оверлея, независимо от светлой/тёмной темы приложения. */
@Serializable(with = IslandAppearanceSerializer::class)
enum class IslandAppearance {
    CLASSIC,
    NEON,

    /** Глубокое сапфировое стекло с бликом и холодной кромкой. */
    LIQUID_GLASS,
    CORAL_TIDE,
    ECLIPSE_BLOOM,
    VELVET_COSMOS,
    SOLAR_DRIFT,
    NEBULA_GENESIS,
    OBSIDIAN_FLAME,
    CRIMSON_NOVA,
    CLASSIC_DARK,
    LAVANDA,
    DYNAMIC,
    BORDEAUX_PORCELAIN,
    POLAR_REEF,
    PRISM_OVERDRIVE,
    MATCHA_ATELIER,
    SCARLET_ALLOY,
    OPAL_AURA,
    AMBER_TERMINAL,
    PAPER_CIRCUIT,
    KINTSUGI,
    MOCHI_CLAY,
    POP_FICTION,
    THERMAL_FLUX,
    COPPER_RELIC,
    HOLOGRAPHIC_CHROME,
    CATHEDRAL_GLASS,
    BIOLUMINESCENCE,
    LAVA_LOUNGE,
    MIDNIGHT_BLOOM,
    SAKURA_REVERIE,
    MIDNIGHT_SNOWFALL,
    RAIN_VEIL,
    MOLTEN_RIFT,
    ABYSSAL_BLOOM,
    FRACTAL_ELEGANCE,
    EMERALD_REGALIA,
    AMETHYST_DIAMOND,
    AQUARELLE_ATELIER,
    MIDNIGHT_PURR,
    SUMI_NOIR,
    BAUHAUS_1923,
    PAPER_DIMENSION,
}

/**
 * Неизвестная тема (например, из сборки другой ветки) читается как NEON — резервное
 * значение для совместимости: запуск не падает, а [KapsulaSettings.synchronizeAppearance]
 * дальше приводит оформление к выбранному пресету.
 */
object IslandAppearanceSerializer :
    KSerializer<IslandAppearance> by FallbackEnumSerializer(
        serialName = "IslandAppearance",
        entries = IslandAppearance.entries,
        fallback = IslandAppearance.NEON,
    )

/** Порог и оформление тем «Неон» и «Стекло»: прозрачность, матовость, свечение. */
@Serializable
data class IslandThemeOptions(
    /** Прозрачность корпуса: 30 — почти прозрачный, 100 — как в палитре темы. */
    val opacityPercent: Int = DEFAULT_OPACITY_PERCENT,
    /** Матовость стекла: скрывает фон за карточкой пропорционально значению. */
    val frostPercent: Int = DEFAULT_FROST_PERCENT,
    /** Яркость кромки и блика: 0 — тонкая линия, 100 — полное свечение. */
    val glowPercent: Int = DEFAULT_GLOW_PERCENT,
    /** Размытие фона под островом (матовое стекло). */
    val blur: Boolean = true,
) {
    companion object {
        const val MIN_OPACITY_PERCENT: Int = 30
        const val DEFAULT_OPACITY_PERCENT: Int = 100
        const val DEFAULT_FROST_PERCENT: Int = 45
        const val MIN_FROST_PERCENT: Int = 0
        const val DEFAULT_GLOW_PERCENT: Int = 100
        const val MAX_PERCENT: Int = 100
    }
}

/** Оформление острова и пользовательские параметры классической темы. */
@Serializable
data class StyleConfig(
    val collapsed: PillStyle = PillStyle(),
    val expanded: PillStyle = PillStyle(),
    val appearance: IslandAppearance = IslandAppearance.CLASSIC,
    /** Только для [IslandAppearance.NEON] и [IslandAppearance.LIQUID_GLASS]. */
    val theme: IslandThemeOptions = IslandThemeOptions(),
    /** Compatibility mirror from ThemeConfig; do not edit independently. */
    val material: GlassMaterialConfig = GlassMaterialConfig(),
)
