package dev.kapsula.island.core.render

import android.content.Context
import android.os.Build
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.DynamicThemeColors
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.model.ThemePreset

/** Read the same Android wallpaper colors in the activity and accessibility overlay. */
fun resolveThemeColors(context: Context, preset: ThemePreset): ThemeColors? {
    if (preset != ThemePreset.DYNAMIC || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return DualToneTheme.forPreset(preset)
    }
    fun color(resource: Int): Long = context.getColor(resource).toLong() and ARGB_MASK
    return DynamicThemeColors(
        background = color(android.R.color.system_neutral1_900),
        surface = color(android.R.color.system_neutral1_800),
        primary = color(android.R.color.system_accent1_200),
        secondary = color(android.R.color.system_accent2_200),
        warmSurface = color(android.R.color.system_accent1_800),
        coolSurface = color(android.R.color.system_accent2_800),
        muted = color(android.R.color.system_neutral2_200),
        ink = color(android.R.color.system_neutral1_50),
        middle = color(android.R.color.system_accent3_200),
    )
}

private const val ARGB_MASK = 0xFFFFFFFFL
