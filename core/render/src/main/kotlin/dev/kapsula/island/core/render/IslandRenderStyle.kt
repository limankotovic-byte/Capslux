package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.model.FillStyle
import dev.kapsula.island.core.model.FontConfig
import dev.kapsula.island.core.model.GlassMaterialConfig
import dev.kapsula.island.core.model.IslandAppearance
import dev.kapsula.island.core.model.OutlineStyle
import dev.kapsula.island.core.model.PillStyle
import dev.kapsula.island.core.model.StyleConfig
import dev.kapsula.island.core.model.IslandThemeOptions

/**
 * Оформление, с которым рендерится остров: цвета и метрики.
 *
 * По умолчанию совпадает с токенами ядра — оверлей до правок пользователя выглядит
 * ровно так же, как на S1. Настройки «Форма» и «Шрифт» (02 §4.2–4.3) перекрывают
 * отдельные поля через [fromSettings].
 */
data class IslandRenderStyle(
    val surfaceColor: Int = IslandTokens.SURFACE,
    val outlineColor: Int = IslandTokens.OUTLINE,
    val outlineWidthDp: Float = IslandTokens.OUTLINE_WIDTH_DP,
    val textPrimaryColor: Int = IslandTokens.TEXT_PRIMARY,
    val textSecondaryColor: Int = IslandTokens.TEXT_SECONDARY,
    val accentColor: Int = IslandTokens.ACCENT,
    /** Доля скругления от полувысоты: 1 — полная пилюля, 0 — прямоугольник. */
    val cornerRadiusFraction: Float = 1f,
    /** Интенсивность тени 0...1 (02 §4.2: «Интенсивность тени» 28 %). */
    val shadowIntensity: Float = 0f,
    val titleSp: Float = IslandTokens.TITLE_SP,
    val subtitleSp: Float = IslandTokens.SUBTITLE_SP,
    val valueSp: Float = IslandTokens.VALUE_SP,
    val pillTextSp: Float = IslandTokens.PILL_TEXT_SP,
    /** Семейство шрифта; null — системное. */
    val typefaceFamily: String? = null,
    val appearance: IslandAppearance = IslandAppearance.CLASSIC,
    /** Прозрачность корпуса темы: 1 — как в палитре, 0.3 — почти прозрачный. */
    val themeOpacity: Float = 1f,
    /** Плотность матовости стекла 0...1: сколько фона скрывает стекло. */
    val frost: Float = 0f,
    /** Яркость кромки и блика темы 0...1. */
    val glow: Float = 1f,
    val material: GlassMaterialConfig = GlassMaterialConfig(),
    val runtimeColors: ThemeColors? = null,
    val sceneMotion: SceneMotion = SceneMotion.STATIC,
) {
    /** Тема рисует остров сама, настройки «Классики» при этом сохраняются. */
    val isThemed: Boolean get() = appearance != IslandAppearance.CLASSIC || material.enabled

    val dualTone: ThemeColors? get() = runtimeColors ?: DualToneTheme.forAppearance(appearance)

    val isCoral: Boolean get() = appearance == IslandAppearance.CORAL_TIDE

    val isNeon: Boolean get() = appearance == IslandAppearance.NEON

    val isLiquidGlass: Boolean get() = appearance == IslandAppearance.LIQUID_GLASS ||
        (appearance == IslandAppearance.CLASSIC && material.enabled)

    companion object {
        val Default: IslandRenderStyle = IslandRenderStyle()

        /** Разбирает цвет с «прозрачностью» в процентах: 94 → альфа 94 % от исходной. */
        fun applyOpacity(
            color: Long,
            opacityPercent: Int?,
        ): Int {
            val base = (color and ARGB_MASK).toInt()
            if (opacityPercent == null) return base
            val clamped = opacityPercent.coerceIn(0, PERCENT_MAX)
            val baseAlpha = (base ushr ALPHA_SHIFT) and CHANNEL_MASK
            val alpha = baseAlpha * clamped / PERCENT_MAX
            return (alpha shl ALPHA_SHIFT) or (base and RGB_MASK)
        }

        /** Стиль капсулы/карточки из настроек «Форма» (02 §4.2). */
        fun fromSettings(
            style: PillStyle,
            font: FontConfig,
            base: IslandRenderStyle = Default,
        ): IslandRenderStyle {
            val surface =
                applyOpacity(
                    color = style.fill.colorArgb?.toArgbLong() ?: IslandTokens.SURFACE_SOLID.toArgbLong(),
                    opacityPercent = style.fill.opacityPercent ?: FillStyle.DEFAULT_OPACITY_PERCENT,
                )
            val outline =
                applyOpacity(
                    color = style.outline.colorArgb?.toArgbLong() ?: IslandTokens.OUTLINE_SOLID.toArgbLong(),
                    opacityPercent = style.outline.opacityPercent ?: OutlineStyle.DEFAULT_OPACITY_PERCENT,
                )
            return base.copy(
                surfaceColor = surface,
                outlineColor = outline,
                outlineWidthDp = style.outline.widthDp ?: base.outlineWidthDp,
                cornerRadiusFraction =
                    style.cornerRadius
                        ?.let { (it / PERCENT_SCALE).coerceIn(0f, 1f) }
                        ?: base.cornerRadiusFraction,
                shadowIntensity =
                    style.shadowIntensity
                        ?.let { (it / PERCENT_SCALE).coerceIn(0f, 1f) }
                        ?: base.shadowIntensity,
                pillTextSp = font.sizeSp.toFloat(),
                typefaceFamily = font.family,
            )
        }

        /** Стили обоих состояний острова из настроек (02 §4.2: свернутый/развернутый). */
        @Suppress("MagicNumber")
        fun pairFromSettings(
            config: StyleConfig,
            font: FontConfig,
            runtimeColors: ThemeColors? = null,
            sceneMotion: SceneMotion = SceneMotion.STATIC,
        ): Pair<IslandRenderStyle, IslandRenderStyle> {
            if (config.appearance == IslandAppearance.CLASSIC) {
                val material = config.material.normalized()
                return fromSettings(config.collapsed, font).copy(material = material) to
                    fromSettings(config.expanded, font).copy(material = material)
            }
            val dual = runtimeColors?.takeIf { it.appearance == config.appearance }
                ?: DualToneTheme.forAppearance(config.appearance)
            val themed = dual?.let { DualToneRenderPalette.style(it, font) } ?:
                defaultThemedStyle(config.appearance, font)
            val corner = cornerFraction(dual, config.appearance)
            val tuned =
                themed.copy(
                    cornerRadiusFraction = dual?.studio?.pillRoundness ?: themed.cornerRadiusFraction,
                    themeOpacity = config.theme.opacityPercent
                        .coerceIn(IslandThemeOptions.MIN_OPACITY_PERCENT, PERCENT_MAX) / PERCENT_SCALE,
                    frost = if (config.theme.blur) {
                        config.theme.frostPercent
                            .coerceIn(IslandThemeOptions.MIN_FROST_PERCENT, PERCENT_MAX) / PERCENT_SCALE
                    } else {
                        0f
                    },
                    glow = config.theme.glowPercent.coerceIn(0, PERCENT_MAX) / PERCENT_SCALE,
                    material = config.material.normalized(),
                    sceneMotion = sceneMotion,
                )
            val collapsed = if (dual?.studio == dev.kapsula.island.core.model.StudioMaterial.SUMI) {
                tuned.copy(textPrimaryColor = 0xFFF6E7D0.toInt(), textSecondaryColor = 0xFFE6C7A5.toInt())
            } else tuned
            return collapsed to tuned.copy(cornerRadiusFraction = corner)
        }

        /** Базовый стиль темы, когда нет сохранённых цветов оформления. */
        private fun defaultThemedStyle(appearance: IslandAppearance, font: FontConfig): IslandRenderStyle =
            when (appearance) {
                IslandAppearance.LIQUID_GLASS -> LiquidGlassPalette.style(font)
                IslandAppearance.CORAL_TIDE -> CoralTidePalette.style(font)
                else -> NeonPalette.style(font)
            }

        /** Скругление карточки: значение студии имеет приоритет над долей палитры. */
        private fun cornerFraction(dual: ThemeColors?, appearance: IslandAppearance): Float {
            if (dual == null) {
                return when (appearance) {
                    IslandAppearance.LIQUID_GLASS -> LiquidGlassPalette.CARD_CORNER_FRACTION
                    IslandAppearance.CORAL_TIDE -> CoralTidePalette.CARD_CORNER_FRACTION
                    else -> NeonPalette.CARD_CORNER_FRACTION
                }
            }
            return dual.studio?.let {
                (it.cardRadiusDp / IslandTokens.CARD_MAX_RADIUS_DP).coerceIn(0f, 1f)
            } ?: DualToneRenderPalette.CARD_CORNER_FRACTION
        }
    }
}

private const val ARGB_MASK = 0xFFFFFFFFL
private const val CHANNEL_MASK = 0xFF
private const val RGB_MASK = 0x00FFFFFF
private const val ALPHA_SHIFT = 24
private const val PERCENT_MAX = 100
private const val PERCENT_SCALE = 100f

/** Минимум цветов кромки, чтобы появился средний и четвёртый цвет. */
private const val MIN_THREE_COLORS = 3
private const val MIN_FOUR_COLORS = 4

private fun Long.toArgbLong(): Long = this and ARGB_MASK

private fun Int.toArgbLong(): Long = this.toLong() and ARGB_MASK

/** Shell colors never inherit a task's Halo palette, even during a shared contour transition. */
@Suppress("MagicNumber")
fun IslandRenderStyle.shellRimColors(): List<Int> = when {
    dualTone != null -> requireNotNull(dualTone).let { theme ->
        if (theme.studio?.flat == true) listOf(theme.primary.toInt())
        else theme.rimColors.map { it.toInt() }
    }
    isLiquidGlass -> listOf(0xFFB7D9D4.toInt(), 0xFF63747B.toInt(), 0xFF9AA7AD.toInt())
    isCoral -> listOf(0xFFFF857D.toInt(), 0xFF558B80.toInt(), 0xFF65DCC7.toInt())
    isNeon -> listOf(0xFF32E4FF.toInt(), 0xFF5A6BFF.toInt(), 0xFFA85CFF.toInt())
    else -> listOf(outlineColor)
}

/** Copy geometry/timing only; strip source-specific color and decoration from a shell rail. */
fun HaloVisual.withShellPalette(style: IslandRenderStyle): HaloVisual {
    val colors = style.shellRimColors()
    return copy(
        primaryColor = colors.first(),
        secondaryColor = colors.last(),
        middleColor = colors.getOrNull(1)?.takeIf { colors.size >= MIN_THREE_COLORS },
        fourthColor = colors.getOrNull(2)?.takeIf { colors.size >= MIN_FOUR_COLORS },
        activityColors = emptyList(),
        noticeDots = emptyList(),
        studio = null,
        colorMotion = dev.kapsula.island.core.model.HaloColorMotion.STATIC,
        wavePhase = null,
    )
}
