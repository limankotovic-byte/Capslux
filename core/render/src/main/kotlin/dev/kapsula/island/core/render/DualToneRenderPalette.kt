package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.model.FontConfig

@Suppress("MagicNumber")
internal object DualToneRenderPalette {
    const val CARD_CORNER_FRACTION = 0.86f

    fun colors(theme: ThemeColors, tone: NeonTone): ToneColors {
        val primary = theme.primary.toInt()
        val secondary = theme.secondary.toInt()
        val action = theme.actionAccent.toInt()
        return when (tone) {
            NeonTone.BLUE -> ToneColors(tone, primary, primary, primary)
            NeonTone.MINT -> ToneColors(tone, action, action, action)
            NeonTone.VIOLET -> ToneColors(tone, secondary, secondary, secondary)
            NeonTone.RED -> ToneColors(tone, 0xFFFFB2BA.toInt(), 0xFFFF8091.toInt(), 0xFFB94358.toInt())
        }
    }

    fun style(theme: ThemeColors, font: FontConfig) = IslandRenderStyle(
        surfaceColor = theme.surface.toInt(),
        outlineColor = theme.primary.toInt(),
        outlineWidthDp = 1f,
        textPrimaryColor = theme.ink.toInt(),
        textSecondaryColor = theme.muted.toInt(),
        accentColor = theme.secondary.toInt(),
        pillTextSp = font.sizeSp.toFloat(),
        typefaceFamily = font.family,
        appearance = theme.appearance,
        runtimeColors = theme,
    )
}

/** Per-renderer instances, never share mutable Canvas paints across overlay and previews. */
internal class ThemePainterCache {
    private val neon by lazy(LazyThreadSafetyMode.NONE) { NeonPainter() }
    private val titanium by lazy(LazyThreadSafetyMode.NONE) { NeonPainter(NeonPainter.Skin.GLASS) }
    private val coral by lazy(LazyThreadSafetyMode.NONE) { NeonPainter(NeonPainter.Skin.CORAL) }
    private val dual = mutableMapOf<ThemeColors, NeonPainter>()

    fun painter(style: IslandRenderStyle): NeonPainter {
        style.dualTone?.let { colors ->
            dual.keys.removeAll { it.appearance == colors.appearance && it != colors }
            return dual.getOrPut(colors) { NeonPainter(dual = colors) }.also { it.sceneMotion = style.sceneMotion }
        }
        return when {
            style.isCoral -> coral
            style.isLiquidGlass -> titanium
            else -> neon
        }
    }
}
