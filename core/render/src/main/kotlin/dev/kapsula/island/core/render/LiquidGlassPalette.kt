package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.FontConfig
import dev.kapsula.island.core.model.IslandAppearance

/**
 * Тема «Стекло» (Liquid Glass): нейтральное матовое стекло без цветного свечения —
 * тёмная дымка, белая кромка, широкий блик. Плотность матовости и прозрачность
 * задаются настройками темы.
 */
internal object LiquidGlassPalette {
    const val CARD_CORNER_FRACTION = 0.85f

    private val BLUE = ToneColors(NeonTone.BLUE, 0xFFE8EDF0.toInt(), 0xFFB7D9D4.toInt(), 0xFF7A9699.toInt())
    private val MINT = ToneColors(NeonTone.MINT, 0xFFE6FFF8.toInt(), 0xFF6FF0D4.toInt(), 0xFF14AE93.toInt())

    fun colors(tone: NeonTone): ToneColors = if (tone == NeonTone.MINT) MINT else BLUE

    fun style(font: FontConfig): IslandRenderStyle =
        IslandRenderStyle(
            /** Matte titanium surface; Android blur is a separate setting. */
            surfaceColor = 0xFF303A42.toInt(),
            outlineColor = 0xFFB7D9D4.toInt(),
            outlineWidthDp = 1f,
            textPrimaryColor = 0xFFF4FBFF.toInt(),
            textSecondaryColor = 0xFFD2DBE3.toInt(),
            accentColor = 0xFFB7D9D4.toInt(),
            pillTextSp = font.sizeSp.toFloat(),
            typefaceFamily = font.family,
            appearance = IslandAppearance.LIQUID_GLASS,
        )
}
