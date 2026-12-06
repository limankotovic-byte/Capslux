package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.FontConfig
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.IslandAppearance

/** Смысловой тон оформления: обычное событие или «всё хорошо» (ТЗ §4). */
internal enum class NeonTone {
    BLUE,
    MINT,
    VIOLET,
    RED,
}

/** Три ступени одного тона: блик, яркая кромка и глубина свечения. */
internal data class ToneColors(
    val kind: NeonTone,
    val light: Int,
    val bright: Int,
    val core: Int,
)

/**
 * Неоновая тема острова: тёмный корпус с бирюзово-синим свечением.
 * Цвета подобраны по палитре рекламных карточек: #D8F4FF → #5AD6FF → #1E6BFF.
 */
internal object NeonPalette {
    const val CARD_CORNER_FRACTION = 0.8f
    const val BADGE_SIZE_DP = 38f
    const val BADGE_GLYPH_DP = 23f

    private val BLUE = ToneColors(NeonTone.BLUE, 0xFFD8F4FF.toInt(), 0xFF5AD6FF.toInt(), 0xFF1E6BFF.toInt())
    private val MINT = ToneColors(NeonTone.MINT, 0xFFC9FFEF.toInt(), 0xFF55EFCF.toInt(), 0xFF00ADA9.toInt())
    private val VIOLET = ToneColors(NeonTone.VIOLET, 0xFFF3E0FF.toInt(), 0xFFA97AFF.toInt(), 0xFF6A3AEF.toInt())
    private val RED = ToneColors(NeonTone.RED, 0xFFFFE0E9.toInt(), 0xFFFF7097.toInt(), 0xFFCE2358.toInt())

    fun colors(tone: NeonTone): ToneColors = when (tone) {
        NeonTone.BLUE -> BLUE
        NeonTone.MINT -> MINT
        NeonTone.VIOLET -> VIOLET
        NeonTone.RED -> RED
    }

    fun style(font: FontConfig): IslandRenderStyle =
        IslandRenderStyle(
            surfaceColor = 0xFF03070F.toInt(),
            outlineColor = colors(NeonTone.BLUE).bright,
            outlineWidthDp = 1f,
            textPrimaryColor = 0xFFF2FAFF.toInt(),
            textSecondaryColor = 0xFFACC7E0.toInt(),
            accentColor = colors(NeonTone.BLUE).bright,
            pillTextSp = font.sizeSp.toFloat(),
            typefaceFamily = font.family,
            appearance = IslandAppearance.NEON,
        )

    fun tone(content: IslandContent): NeonTone =
        when (content.kind) {
            AlertCatalog.BATTERY_FULL.kind, AlertCatalog.APP_INSTALLED.kind -> NeonTone.MINT
            AlertCatalog.NFC_ENABLED.kind, AlertCatalog.LOCATION_ENABLED.kind,
            AlertCatalog.MOBILE_DATA_ENABLED.kind,
            AlertCatalog.NFC_DISABLED.kind, AlertCatalog.LOCATION_DISABLED.kind,
            AlertCatalog.MOBILE_DATA_DISABLED.kind,
            AlertCatalog.CAMERA_ACTIVE.kind, AlertCatalog.CAMERA_INACTIVE.kind -> NeonTone.VIOLET
            AlertCatalog.CHARGING_STARTED.kind -> NeonTone.BLUE
            IslandKind("ongoing_call"), AlertCatalog.BATTERY_LOW.kind -> NeonTone.RED
            IslandKind("ongoing_timer"), IslandKind("media"),
            AlertCatalog.BLUETOOTH_CONNECTED.kind -> NeonTone.VIOLET
            else -> NeonTone.BLUE
        }

    fun glyph(content: IslandContent): IslandGlyph =
        when (content.kind) {
            AlertCatalog.CHARGING_STARTED.kind -> IslandGlyph.BOLT
            AlertCatalog.BATTERY_FULL.kind, AlertCatalog.APP_INSTALLED.kind -> IslandGlyph.CHECK
            AlertCatalog.HOTSPOT_ENABLED.kind, AlertCatalog.HOTSPOT_DISABLED.kind -> IslandGlyph.HOTSPOT
            AlertCatalog.VPN_CONNECTED.kind, AlertCatalog.VPN_DISCONNECTED.kind -> IslandGlyph.SHIELD
            AlertCatalog.USB_CONNECTED.kind, AlertCatalog.USB_DISCONNECTED.kind,
            AlertCatalog.USB_MODE_CHANGED.kind,
            -> IslandGlyph.USB
            AlertCatalog.FLASHLIGHT_ON.kind -> IslandGlyph.TORCH
            AlertCatalog.BRIGHTNESS_CHANGED.kind -> IslandGlyph.SUN
            AlertCatalog.PRIVACY_SENSORS.kind -> IslandGlyph.CAMERA
            AlertCatalog.LOCATION_ACTIVE.kind -> IslandGlyph.LOCATION
            AlertCatalog.APP_REMOVED.kind -> IslandGlyph.TRASH
            else -> content.glyph
        }
}

/** Цвета тона для выбранной темы: у каждой темы своя ступень яркости. */
internal fun IslandRenderStyle.toneColors(tone: NeonTone): ToneColors =
    dualTone?.let { DualToneRenderPalette.colors(it, tone) } ?: if (isCoral) {
        CoralTidePalette.colors(tone)
    } else if (isLiquidGlass) {
        LiquidGlassPalette.colors(tone)
    } else {
        NeonPalette.colors(tone)
    }
