@file:Suppress("MagicNumber") // Hex-цвета Material-схем — токены дизайн-системы по своей природе.

package dev.kapsula.island.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.model.KapsulaPalette
import dev.kapsula.island.core.model.KapsulaPalettes
import dev.kapsula.island.core.model.ThemeConfig
import dev.kapsula.island.core.model.ThemePreset

internal fun buildScheme(
    theme: ThemeConfig,
    dark: Boolean,
    colors: ThemeColors? = DualToneTheme.forPreset(theme.resolvedPreset()),
): ColorScheme {
    colors?.let { return dualToneScheme(it) }
    return when {
        theme.resolvedPreset() == ThemePreset.QUANTUM_NIGHT -> quantumScheme()
        theme.resolvedPreset() == ThemePreset.LIQUID_GLASS -> titaniumMistScheme()
        theme.resolvedPreset() == ThemePreset.CORAL_TIDE -> coralTideScheme()
        else -> if (dark) darkScheme(KapsulaPalettes.LAVENDER) else lightScheme(KapsulaPalettes.LAVENDER)
    }
}

private fun dualToneScheme(t: ThemeColors): ColorScheme {
    val ink = Color(t.ink)
    val primary = Color(t.primary)
    val secondary = Color(t.secondary)
    val bg = Color(t.background)
    val surface = Color(t.surface)
    val warm = Color(t.warmSurface)
    val cool = Color(t.coolSurface)
    fun onAccent(color: Color): Color = if (t.studio == null) bg else
        if (color.luminance() > .179f) Color(0xFF101014) else Color(0xFFF8F6F2)
    return darkColorScheme(
        primary = primary,
        onPrimary = onAccent(primary),
        primaryContainer = warm,
        onPrimaryContainer = ink,
        secondary = secondary,
        onSecondary = onAccent(secondary),
        secondaryContainer = cool,
        onSecondaryContainer = ink,
        tertiary = Color(t.actionAccent),
        onTertiary = onAccent(Color(t.actionAccent)),
        tertiaryContainer = cool,
        onTertiaryContainer = ink,
        background = bg,
        onBackground = ink,
        surface = bg,
        onSurface = ink,
        surfaceVariant = surface,
        onSurfaceVariant = Color(t.muted),
        surfaceContainerLowest = bg,
        surfaceContainerLow = bg,
        surfaceContainer = surface,
        surfaceContainerHigh = androidx.compose.ui.graphics.lerp(surface, warm, 0.25f),
        surfaceContainerHighest = androidx.compose.ui.graphics.lerp(surface, cool, 0.5f),
        outline = Color(t.muted),
        outlineVariant = androidx.compose.ui.graphics.lerp(surface, primary, 0.30f),
        inverseSurface = ink,
        inverseOnSurface = bg,
        inversePrimary = warm,
        surfaceTint = primary,
    )
}

private fun coralTideScheme() = darkColorScheme(
    primary = CoralColors.Coral,
    onPrimary = Color(0xFF401D1D),
    primaryContainer = CoralColors.Warm,
    onPrimaryContainer = CoralColors.Pearl,
    secondary = CoralColors.Tide,
    onSecondary = Color(0xFF063A32),
    secondaryContainer = CoralColors.Cool,
    onSecondaryContainer = CoralColors.Pearl,
    tertiary = Color(0xFFF7B89B),
    onTertiary = Color(0xFF452517),
    tertiaryContainer = Color(0xFF52352D),
    onTertiaryContainer = CoralColors.Pearl,
    background = CoralColors.Background,
    onBackground = CoralColors.Pearl,
    surface = CoralColors.Background,
    onSurface = CoralColors.Pearl,
    surfaceVariant = CoralColors.Raised,
    onSurfaceVariant = CoralColors.Muted,
    surfaceContainerLowest = CoralColors.Deep,
    surfaceContainerLow = Color(0xFF15262A),
    surfaceContainer = CoralColors.Surface,
    surfaceContainerHigh = CoralColors.Raised,
    surfaceContainerHighest = Color(0xFF304A4A),
    outline = Color(0xFF829E9B),
    outlineVariant = CoralColors.Border,
    inverseSurface = CoralColors.Pearl,
    inverseOnSurface = CoralColors.Deep,
    inversePrimary = Color(0xFF93443F),
    surfaceTint = CoralColors.Tide,
    scrim = Color(0xB0031114),
)

/** Neutral silver optical theme; no permanent blue-violet neon tint. */
private fun titaniumMistScheme() = darkColorScheme(
    primary = Color(0xFFB7D9D4),
    onPrimary = Color(0xFF202B2C),
    primaryContainer = Color(0xFF384849),
    onPrimaryContainer = Color(0xFFF6FAFC),
    secondary = Color(0xFFB9C3C8),
    onSecondary = Color(0xFF1A2933),
    secondaryContainer = Color(0xFF354550),
    onSecondaryContainer = Color(0xFFECF3F7),
    tertiary = Color(0xFFB9D1DA),
    background = Color(0xFF191D22),
    onBackground = Color(0xFFF5F8FA),
    surface = Color(0xFF20252B),
    onSurface = Color(0xFFF5F8FA),
    surfaceVariant = Color(0xFF383F46),
    onSurfaceVariant = Color(0xFFC0CDD5),
    surfaceContainerLowest = Color(0xFF191D22),
    surfaceContainerLow = Color(0xFF202D37),
    surfaceContainer = Color(0xFF30363D),
    surfaceContainerHigh = Color(0xFF3D454C),
    surfaceContainerHighest = Color(0xFF4A555A),
    surfaceTint = Color(0xFFB7D9D4),
    outline = Color(0xFFA0B1B1),
    outlineVariant = Color(0xFF526466),
    inverseSurface = Color(0xFFE8EFF3),
    inverseOnSurface = Color(0xFF20303A),
    scrim = Color(0xB000080F),
)

/** Quantum Night is the renamed Neon app skin; the persisted palette id stays stable. */
private fun quantumScheme() = darkColorScheme(
    primary = QuantumColors.Cyan,
    onPrimary = Color(0xFF071C26),
    primaryContainer = Color(0xFF20354D),
    onPrimaryContainer = QuantumColors.IconInk,
    inversePrimary = Color(0xFF245D86),
    secondary = QuantumColors.Violet,
    onSecondary = Color(0xFF160D30),
    secondaryContainer = Color(0xFF2A2443),
    onSecondaryContainer = Color(0xFFE7DAFF),
    tertiary = Color(0xFFB6A0F8),
    onTertiary = Color(0xFF1D1435),
    tertiaryContainer = Color(0xFF30264B),
    onTertiaryContainer = Color(0xFFE5DCFF),
    background = QuantumColors.Background,
    onBackground = QuantumColors.Text,
    surface = QuantumColors.Background,
    onSurface = QuantumColors.Text,
    surfaceVariant = QuantumColors.Selected,
    onSurfaceVariant = QuantumColors.Muted,
    surfaceContainerLowest = Color(0xFF090C17),
    surfaceContainerLow = Color(0xFF0D111E),
    surfaceContainer = QuantumColors.Surface,
    surfaceContainerHigh = QuantumColors.Raised,
    surfaceContainerHighest = QuantumColors.Selected,
    surfaceTint = QuantumColors.Cyan,
    outline = Color(0xFF6D7B9A),
    outlineVariant = QuantumColors.Border,
    inverseSurface = Color(0xFFE1E8F8),
    inverseOnSurface = Color(0xFF151A29),
    scrim = Color(0xB0000310),
)

private fun darkScheme(palette: KapsulaPalette) =
    darkColorScheme(
        primary = Color(palette.accent),
        onPrimary = Color(palette.container),
        primaryContainer = Color(palette.container),
        onPrimaryContainer = Color(palette.lightest),
        inversePrimary = Color(palette.mid),
        secondary = Color(palette.mid),
        onSecondary = darkTone(palette, SURFACE_BASE, 0.65f),
        secondaryContainer = darkTone(palette, SURFACE_CONTAINER_HIGH, 0.20f),
        onSecondaryContainer = Color(palette.lightest),
        tertiary = Color(palette.accent),
        background = darkTone(palette, SURFACE_BASE, 0.65f),
        onBackground = darkText(palette, ON_SURFACE, 0.55f),
        surface = darkTone(palette, SURFACE_BASE, 0.65f),
        onSurface = darkText(palette, ON_SURFACE, 0.55f),
        surfaceVariant = darkTone(palette, SURFACE_CONTAINER, 0.40f),
        onSurfaceVariant = darkText(palette, ON_SURFACE_VARIANT, 0.18f),
        surfaceContainerLowest = darkTone(palette, SURFACE_BASE_DEEP, 0.76f),
        surfaceContainerLow = darkTone(palette, SURFACE_CONTAINER_LOW, 0.52f),
        surfaceContainer = darkTone(palette, SURFACE_CONTAINER, 0.40f),
        surfaceContainerHigh = darkTone(palette, SURFACE_CONTAINER_HIGH, 0.20f),
        surfaceContainerHighest = darkTone(palette, SURFACE_CONTAINER_HIGHEST, 0.05f),
        outline = Color(palette.mid),
        outlineVariant = Color(if (palette.id == KapsulaPalettes.DEFAULT_ID) OUTLINE_VARIANT else palette.mid),
        inverseSurface = darkTone(palette, SWITCH_THUMB, 0.59f),
        inverseOnSurface = darkText(palette, ON_SURFACE, 0.55f),
        scrim = Color(0x99000000),
    )

private fun darkTone(palette: KapsulaPalette, lavender: Long, shade: Float): Color =
    Color(if (palette.id == KapsulaPalettes.DEFAULT_ID) lavender else blend(palette.container, 0xFF000000, shade))

private fun darkText(palette: KapsulaPalette, lavender: Long, tint: Float): Color =
    Color(if (palette.id == KapsulaPalettes.DEFAULT_ID) lavender else blend(palette.lightest, 0xFFFFFFFF, tint))

private fun lightScheme(palette: KapsulaPalette) =
    lightColorScheme(
        primary = Color(palette.container),
        onPrimary = Color(palette.lightest),
        primaryContainer = Color(palette.lightest),
        onPrimaryContainer = Color(palette.container),
        inversePrimary = Color(palette.mid),
        secondary = Color(palette.mid),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(blend(palette.lightest, 0xFFFFFFFF, 0.55f)),
        onSecondaryContainer = Color(palette.container),
        tertiary = Color(palette.container),
        background = Color(blend(palette.lightest, 0xFFFFFFFF, 0.55f)),
        onBackground = Color(LIGHT_ON_SURFACE),
        surface = Color(blend(palette.lightest, 0xFFFFFFFF, 0.55f)),
        onSurface = Color(LIGHT_ON_SURFACE),
        surfaceVariant = Color(blend(palette.lightest, 0xFFFFFFFF, 0.75f)),
        onSurfaceVariant = Color(blend(palette.container, palette.mid, 0.25f)),
        surfaceContainerLowest = Color(blend(palette.lightest, 0xFFFFFFFF, 0.85f)),
        surfaceContainerLow = Color(blend(palette.lightest, 0xFFFFFFFF, 0.75f)),
        surfaceContainer = Color(blend(palette.lightest, 0xFFFFFFFF, 0.6f)),
        surfaceContainerHigh = Color(blend(palette.lightest, 0xFFFFFFFF, 0.45f)),
        surfaceContainerHighest = Color(blend(palette.lightest, 0xFFFFFFFF, 0.3f)),
        outline = Color(palette.mid),
        outlineVariant = Color(blend(palette.mid, 0xFFFFFFFF, 0.6f)),
        inverseSurface = Color(LIGHT_ON_SURFACE),
        inverseOnSurface = Color(palette.lightest),
        scrim = Color(0x66000000),
    )

/** Токены 08 §1 (тёмная схема оригинала, значения VERIFIED). */
private const val SURFACE_BASE = 0xFF1D1226
private const val SURFACE_BASE_DEEP = 0xFF170E1F
private const val SURFACE_CONTAINER_LOW = 0xFF231430
private const val SURFACE_CONTAINER = 0xFF2A1836
private const val SURFACE_CONTAINER_HIGH = 0xFF3A2549
private const val SURFACE_CONTAINER_HIGHEST = 0xFF46305A
private const val OUTLINE_VARIANT = 0xFF82689E
private const val ON_SURFACE = 0xFFF3E8FC
private const val ON_SURFACE_VARIANT = 0xFFC9B4DA
private const val SWITCH_THUMB = 0xFF22102E
private const val LIGHT_ON_SURFACE = 0xFF22102E
