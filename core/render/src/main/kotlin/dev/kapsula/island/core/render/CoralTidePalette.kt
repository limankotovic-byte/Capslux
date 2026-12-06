package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.CoralTideColors as C
import dev.kapsula.island.core.model.FontConfig
import dev.kapsula.island.core.model.IslandAppearance

/** Warm coral and cool marine tones with readable pearl glyphs. */
internal object CoralTidePalette {
    const val CARD_CORNER_FRACTION = 0.86f
    private val cool = ToneColors(NeonTone.BLUE, 0xFFDCF9F1.toInt(), C.TIDE.toInt(), 0xFF218F83.toInt())
    private val mint = ToneColors(NeonTone.MINT, 0xFFE4FFF2.toInt(), 0xFF9DEACF.toInt(), 0xFF329D79.toInt())
    private val warm = ToneColors(NeonTone.VIOLET, 0xFFFFE2D9.toInt(), C.CORAL.toInt(), 0xFFC45F59.toInt())
    private val red = ToneColors(NeonTone.RED, 0xFFFFE3DE.toInt(), 0xFFFFA099.toInt(), 0xFFD75F56.toInt())

    fun colors(tone: NeonTone): ToneColors = when (tone) {
        NeonTone.BLUE -> cool
        NeonTone.MINT -> mint
        NeonTone.VIOLET -> warm
        NeonTone.RED -> red
    }

    fun style(font: FontConfig) = IslandRenderStyle(
        surfaceColor = C.DEEP.toInt(),
        outlineColor = C.TIDE.toInt(),
        outlineWidthDp = 1f,
        textPrimaryColor = C.PEARL.toInt(),
        textSecondaryColor = C.MUTED.toInt(),
        accentColor = C.CORAL.toInt(),
        pillTextSp = font.sizeSp.toFloat(),
        typefaceFamily = font.family,
        appearance = IslandAppearance.CORAL_TIDE,
    )
}
