package dev.kapsula.island.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import dev.kapsula.island.R

/** Component names are a persistent Android API: do not rename or reuse these aliases. */
internal enum class LauncherIcon(
    val title: String,
    val alias: String,
    @DrawableRes val drawable: Int,
    @DrawableRes val preview: Int,
) {
    BIOLUMINESCENCE(
        "Bioluminescence",
        "LauncherBio",
        R.mipmap.ic_launcher,
        R.drawable.kapslux_art_bioluminescence,
    ),
    QUANTUM_NIGHT(
        "Quantum Night",
        "LauncherQuantum",
        R.mipmap.ic_launcher_quantum_night,
        R.drawable.kapslux_art_quantum_night,
    ),
    RAIN_VEIL(
        "Rain Veil",
        "LauncherRain",
        R.mipmap.ic_launcher_rain_veil,
        R.drawable.kapslux_art_rain_veil,
    ),
    SAKURA_REVERIE(
        "Sakura Reverie",
        "LauncherSakura",
        R.mipmap.ic_launcher_sakura_reverie,
        R.drawable.kapslux_art_sakura_reverie,
    ),
    MIDNIGHT_SNOWFALL(
        "Midnight Snowfall",
        "LauncherSnow",
        R.mipmap.ic_launcher_midnight_snowfall,
        R.drawable.kapslux_art_midnight_snowfall,
    ),
    THERMAL_FLUX(
        "Thermal Flux",
        "LauncherThermal",
        R.mipmap.ic_launcher_thermal_flux,
        R.drawable.kapslux_art_thermal_flux,
    ),
    HOLOGRAPHIC_CHROME(
        "Holographic Chrome",
        "LauncherChrome",
        R.mipmap.ic_launcher_holographic_chrome,
        R.drawable.kapslux_art_holographic_chrome,
    ),
    OBSIDIAN_FLAME(
        "Obsidian Flame",
        "LauncherObsidian",
        R.mipmap.ic_launcher_obsidian_flame,
        R.drawable.kapslux_art_obsidian_flame,
    ),
    KINTSUGI(
        "Kintsugi",
        "LauncherGold",
        R.mipmap.ic_launcher_kintsugi,
        R.drawable.kapslux_art_kintsugi,
    ),
    TITANIUM_MIST(
        "Titanium Mist",
        "LauncherTitanium",
        R.mipmap.ic_launcher_titanium_mist,
        R.drawable.kapslux_art_titanium_mist,
    ),
    AQUARELLE_ATELIER(
        "Aquarelle Atelier",
        "LauncherAquarelle",
        R.mipmap.ic_launcher_aquarelle_atelier,
        R.drawable.kapslux_art_aquarelle_atelier,
    ),
    MATERIAL_YOU(
        "Material You",
        "LauncherMaterial",
        R.mipmap.ic_launcher_material_you,
        R.drawable.kapslux_art_material_you,
    ),
    ;

    fun component(context: Context): ComponentName =
        ComponentName(context.packageName, "${context.packageName}.$alias")
}

/** The package manager, not a second settings preference, persists the real launcher choice. */
internal object LauncherIcons {
    fun current(context: Context): LauncherIcon {
        val manager = context.packageManager
        return LauncherIcon.entries.firstOrNull { icon ->
            when (manager.getComponentEnabledSetting(icon.component(context))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == LauncherIcon.BIOLUMINESCENCE
                else -> false
            }
        } ?: LauncherIcon.BIOLUMINESCENCE
    }

    fun select(context: Context, selected: LauncherIcon): Boolean =
        runCatching {
            // minSdk 33: one atomic batch prevents temporary duplicate/missing launcher entries.
            // The actual activity and overlay/notification services are never disabled.
            context.packageManager.setComponentEnabledSettings(
                LauncherIcon.entries.map { icon ->
                    PackageManager.ComponentEnabledSetting(
                        icon.component(context),
                        if (icon == selected) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                },
            )
        }.isSuccess
}
