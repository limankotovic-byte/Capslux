package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.FillStyle
import dev.kapsula.island.core.model.FontConfig
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.IslandAppearance
import dev.kapsula.island.core.model.IslandThemeOptions
import dev.kapsula.island.core.model.OutlineStyle
import dev.kapsula.island.core.model.PillStyle
import dev.kapsula.island.core.model.StyleConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IslandRenderStyleTest {

    @Test
    fun `значения по умолчанию повторяют токены 08 §1-4`() {
        val style = IslandRenderStyle.fromSettings(PillStyle(), FontConfig())

        // Контур #D8BDF8 при прозрачности 14 %.
        assertEquals(0xD8BDF8, style.outlineColor and 0xFFFFFF)
        assertEquals(0x23, (style.outlineColor ushr 24) and 0xFF)
        // Фон при непрозрачности 94 %.
        assertEquals(BACKGROUND_ALPHA_AT_94, (style.surfaceColor ushr 24) and 0xFF)
        // Скругление 100 % — полная пилюля, тень 28 %.
        assertEquals(1f, style.cornerRadiusFraction)
        assertEquals(0.28f, style.shadowIntensity, 0.005f)
    }

    @Test
    fun `настройки фона и контура перекрывают токены`() {
        val style =
            IslandRenderStyle.fromSettings(
                PillStyle(
                    fill = FillStyle(colorArgb = 0xAABBCCDD, opacityPercent = 50),
                    cornerRadius = 40,
                    shadowIntensity = 0,
                    outline =
                        OutlineStyle(
                            colorArgb = 0xFF112233,
                            widthDp = 1.5f,
                            opacityPercent = 100,
                        ),
                ),
                FontConfig(family = "serif", sizeSp = 16),
            )

        assertEquals(0x55, (style.surfaceColor ushr 24) and 0xFF)
        assertEquals(0xBBCCDD, style.surfaceColor and 0xFFFFFF)
        assertEquals(0xFF112233.toInt(), style.outlineColor)
        assertEquals(1.5f, style.outlineWidthDp)
        assertEquals(0.4f, style.cornerRadiusFraction, 0.0001f)
        assertEquals(0f, style.shadowIntensity)
        assertEquals(16f, style.pillTextSp)
        assertEquals("serif", style.typefaceFamily)
    }

    @Test
    fun `пара стилей отдаёт свернутое и развернутое состояние`() {
        val (collapsed, expanded) =
            IslandRenderStyle.pairFromSettings(
                StyleConfig(
                    collapsed = PillStyle(cornerRadius = 100),
                    expanded = PillStyle(cornerRadius = 20),
                ),
                FontConfig(),
            )

        assertEquals(1f, collapsed.cornerRadiusFraction)
        assertEquals(0.2f, expanded.cornerRadiusFraction, 0.0001f)
    }

    @Test
    fun `неон меняет оба состояния не затирая классику и шрифт`() {
        val config = StyleConfig(
            collapsed = PillStyle(fill = FillStyle(colorArgb = 0xFFFF0022), cornerRadius = 40),
            expanded = PillStyle(cornerRadius = 20),
        )
        val font = FontConfig(family = "serif", sizeSp = 16)
        val classic = IslandRenderStyle.pairFromSettings(config, font)
        val neonConfig = config.copy(appearance = IslandAppearance.NEON)

        val (pill, card) = IslandRenderStyle.pairFromSettings(neonConfig, font)

        assertTrue(pill.isNeon)
        assertTrue(card.isNeon)
        assertEquals(1f, pill.cornerRadiusFraction)
        assertEquals(NeonPalette.CARD_CORNER_FRACTION, card.cornerRadiusFraction)
        assertNotEquals(classic.first.surfaceColor, pill.surfaceColor)
        assertEquals(classic.first.pillTextSp, pill.pillTextSp)
        assertEquals(classic.second.typefaceFamily, card.typefaceFamily)
        val switchedBack = neonConfig.copy(appearance = IslandAppearance.CLASSIC)
        assertEquals(classic, IslandRenderStyle.pairFromSettings(switchedBack, font))
    }

    @Test
    fun `неоновый акцент различает зарядку и полный заряд`() {
        val charging = IslandContent(kind = AlertCatalog.CHARGING_STARTED.kind)
        val full = charging.copy(kind = AlertCatalog.BATTERY_FULL.kind)

        assertEquals(NeonTone.BLUE, NeonPalette.tone(charging))
        assertEquals(IslandGlyph.BOLT, NeonPalette.glyph(charging))
        assertEquals(NeonTone.MINT, NeonPalette.tone(full))
        assertEquals(IslandGlyph.CHECK, NeonPalette.glyph(full))
        assertEquals(IslandGlyph.DOT, full.glyph)
    }

    @Test
    fun `ликвид-гласс рисует оба состояния темой и не затирает классику`() {
        val config =
            StyleConfig(
                collapsed = PillStyle(fill = FillStyle(colorArgb = 0xFFFF0022), cornerRadius = 40),
                expanded = PillStyle(cornerRadius = 20),
            )
        val font = FontConfig(family = "serif", sizeSp = 16)
        val classic = IslandRenderStyle.pairFromSettings(config, font)
        val glassConfig = config.copy(appearance = IslandAppearance.LIQUID_GLASS)

        val (pill, card) = IslandRenderStyle.pairFromSettings(glassConfig, font)

        assertTrue(pill.isThemed)
        assertTrue(pill.isLiquidGlass)
        assertFalse(pill.isNeon)
        assertEquals(1f, pill.cornerRadiusFraction)
        assertEquals(LiquidGlassPalette.CARD_CORNER_FRACTION, card.cornerRadiusFraction)
        assertNotEquals(classic.first.surfaceColor, pill.surfaceColor)
        // Титан матовый: корпус непрозрачный, а прозрачность задаётся настройкой темы.
        assertEquals(255, (pill.surfaceColor ushr 24) and 0xFF)
        assertEquals(1f, pill.themeOpacity)
        val translucent = glassConfig.copy(theme = IslandThemeOptions(opacityPercent = 55))
        val (veiled, _) = IslandRenderStyle.pairFromSettings(translucent, font)
        assertEquals(0.55f, veiled.themeOpacity, 0.001f)
        assertEquals(classic.first.pillTextSp, pill.pillTextSp)
        assertEquals(classic.second.typefaceFamily, card.typefaceFamily)
        val switchedBack = glassConfig.copy(appearance = IslandAppearance.CLASSIC)
        assertEquals(classic, IslandRenderStyle.pairFromSettings(switchedBack, font))
    }

    @Test
    fun `у каждой темы свои ступени тона`() {
        val neon = NeonPalette.colors(NeonTone.BLUE)
        val glass = LiquidGlassPalette.colors(NeonTone.BLUE)

        assertNotEquals(neon.core, glass.core)
        assertNotEquals(neon.light, glass.light)
        assertEquals(NeonTone.BLUE, glass.kind)
        assertEquals(
            glass,
            IslandRenderStyle.pairFromSettings(
                StyleConfig(appearance = IslandAppearance.LIQUID_GLASS),
                FontConfig(),
            ).first.toneColors(NeonTone.BLUE),
        )
    }

    @Test
    fun `настройки темы задают прозрачность, матовость и свечение`() {
        val config =
            StyleConfig(
                appearance = IslandAppearance.LIQUID_GLASS,
                theme = IslandThemeOptions(opacityPercent = 60, frostPercent = 40, glowPercent = 80, blur = true),
            )
        val (pill, _) = IslandRenderStyle.pairFromSettings(config, FontConfig())

        assertEquals(0.6f, pill.themeOpacity, 0.001f)
        assertEquals(0.4f, pill.frost, 0.001f)
        assertEquals(0.8f, pill.glow, 0.001f)

        val withoutBlur = config.copy(theme = config.theme.copy(blur = false))
        val noBlur = IslandRenderStyle.pairFromSettings(withoutBlur, FontConfig())
        assertEquals(0f, noBlur.first.frost)
    }

    @Test
    fun `music waveform and glyph follow every dual tone theme`() {
        DualToneTheme.entries.forEach { theme ->
            val (pill, card) = IslandRenderStyle.pairFromSettings(
                StyleConfig(appearance = theme.appearance), FontConfig(),
            )
            assertEquals(theme.progressColors.map { it.toInt() }, card.mediaWaveformColors())
            assertEquals(theme.primary.toInt(), pill.mediaGlyphColor())
        }
    }

    private companion object {
        /** 255 × 94 % = 239. */
        const val BACKGROUND_ALPHA_AT_94 = 239
    }
    @Test
    fun `all dual tone themes use their own full card render style`() {
        DualToneTheme.entries.forEach { theme ->
            val (pill, card) = IslandRenderStyle.pairFromSettings(
                StyleConfig(appearance = theme.appearance), FontConfig(),
            )
            assertEquals(theme.appearance, pill.appearance)
            assertEquals(theme.appearance, card.appearance)
            assertEquals(theme.surface.toInt(), card.surfaceColor)
            assertEquals(theme.primary.toInt(), pill.outlineColor)
            assertEquals(theme.secondary.toInt(), card.accentColor)
            assertEquals(theme.primary.toInt(), card.toneColors(NeonTone.BLUE).light)
            assertEquals(theme.secondary.toInt(), card.toneColors(NeonTone.VIOLET).light)
            assertEquals(theme.actionAccent.toInt(), card.toneColors(NeonTone.MINT).light)
            assertTrue(card.isThemed)
        }
    }
}
