package dev.kapsula.island.feature.island

import dev.kapsula.island.core.model.PowerProfile
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloFusionPalette
import dev.kapsula.island.core.model.HaloColorMotion
import dev.kapsula.island.core.model.HaloFlowConfig
import dev.kapsula.island.core.model.HaloDirection
import dev.kapsula.island.core.model.HaloEffect
import dev.kapsula.island.core.model.HaloEffectKind
import dev.kapsula.island.core.model.HaloEventSlot
import dev.kapsula.island.core.model.HaloFocusPolicy
import dev.kapsula.island.core.model.HaloPaletteMode
import dev.kapsula.island.core.model.HaloOwnerPriority
import dev.kapsula.island.core.model.HaloCoordinatedTransition
import dev.kapsula.island.core.model.HaloUnknownProgress
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SliderRow
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.components.SwitchRow
import dev.kapsula.island.core.ui.components.formatDp
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import kotlin.math.roundToInt

internal typealias UpdateHalo = ((HaloConfig) -> HaloConfig) -> Unit
private typealias UpdateEffect = ((HaloEffect) -> HaloEffect) -> Unit

@Composable
fun HaloScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier,
    startOnBehavior: Boolean = false,
) {
    val halo = settings.halo
    val update: UpdateHalo = { transform -> updater.update { it.copy(halo = transform(it.halo)) } }
    var page by rememberSaveable(startOnBehavior) { mutableStateOf(if (startOnBehavior) 4 else 0) }
    val pages = listOf(
        R.string.halo_fusion_effects,
        R.string.halo_fusion_merge,
        R.string.halo_fusion_events,
        R.string.halo_polish_behavior,
        R.string.halo_fusion_geometry,
    )
    val hints = listOf(
        R.string.halo_fusion_effects_hint,
        R.string.halo_fusion_merge_hint,
        R.string.halo_fusion_events_hint,
        R.string.halo_polish_behavior_hint,
        R.string.halo_fusion_geometry_hint,
    )
    val icons = listOf(
        Icons.Filled.Palette,
        Icons.Filled.Animation,
        Icons.Filled.PictureInPictureAlt,
        Icons.Filled.Settings,
        Icons.Filled.CenterFocusStrong,
    )
    val accent = settings.theme.resolvedPalette().accent.toInt()
    val updateEffect: UpdateEffect = { transform -> update { it.copy(effect = transform(it.effect)) } }
    val updateFlow: ((HaloFlowConfig) -> HaloFlowConfig) -> Unit = { transform ->
        update { it.copy(flow = transform(it.flow)) }
    }
    val events = listOf(
        R.string.halo_flow_music,
        R.string.halo_notice_section,
        R.string.halo_polish_downloads,
        R.string.halo_flow_energy,
    )
    val eventHints = listOf(
        R.string.halo_catalog_music_hint,
        R.string.halo_catalog_notice_hint,
        R.string.halo_catalog_transfer_hint,
        R.string.halo_catalog_energy_hint,
    )
    val eventIcons = listOf(Icons.Filled.MusicNote, Icons.Filled.Notifications, Icons.Filled.Download,
        Icons.Filled.BatteryChargingFull)
    val currentPage = if (page in 0..9) page else 3
    val backPage = { if (currentPage >= 6) page = 3 else page = 0 }
    BackHandler(enabled = currentPage != 0) { backPage() }
    val pagesState = rememberSaveableStateHolder()
    pagesState.SaveableStateProvider(currentPage) {
    SubScreenScaffold(
        title = stringResource(when {
            currentPage == 0 -> R.string.island_halo_nav
            currentPage >= 6 -> events[currentPage - 6]
            else -> pages[currentPage - 1]
        }),
        subtitle = stringResource(R.string.island_halo_caption),
        onBack = { if (page == 0) onBack() else backPage() },
        onReset = if (page == 0) { { update { HaloConfig(apps = it.apps) } } } else null,
        insetContent = true,
        modifier = modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (currentPage) {
                0 -> {
                    HaloPanel {
                        SwitchRow(
                            title = stringResource(R.string.island_halo_enabled),
                            subtitle = stringResource(R.string.island_halo_enabled_subtitle),
                            checked = halo.enabled,
                            onCheckedChange = { enabled -> update { it.copy(enabled = enabled) } },
                        )
                    }
                    HaloGuide(halo, accent, settings.island.waterdrop)
                    if (halo.enabled) {
                        HaloPanel(title = stringResource(R.string.island_halo_section_preview)) {
                            HaloPreview(halo, DEMO_PROGRESS / PERCENT, accent, waterdrop = settings.island.waterdrop)
                        }
                        HaloPanel(title = stringResource(R.string.halo_scene_when)) {
                            SwitchRow(
                                title = stringResource(R.string.halo_scene_idle),
                                subtitle = stringResource(R.string.halo_scene_idle_hint),
                                checked = halo.idleLight,
                                onCheckedChange = { value -> update { it.copy(idleLight = value) } },
                            )
                            SwitchRow(
                                title = stringResource(R.string.island_halo_fullscreen),
                                subtitle = stringResource(R.string.island_halo_fullscreen_subtitle),
                                checked = halo.inFullscreen,
                                onCheckedChange = { value -> update { it.copy(inFullscreen = value) } },
                            )
                        }
                    }
                    HaloPanel {
                        pages.forEachIndexed { index, title ->
                            NavRow(
                                purrIndex = index,
                                title = stringResource(title),
                                subtitle = stringResource(hints[index],
                            ), icon = icons[index],
                                onClick = { page = index + 1 })
                        }
                    }
                }
                1 -> {
                    HaloDemo(halo, accent, settings.island.waterdrop)
                    HaloEffectsPicker(halo, accent, updateEffect, settings.island.waterdrop)
                    HaloPalettePicker(halo, accent, update)
                }
                2 -> {
                    if (halo.enabled) HaloPanel(title = stringResource(R.string.halo_scene_transition_preview)) {
                        HaloOrbitPreview(halo, accent, settings.island.waterdrop)
                    }
                    HaloPanel(title = stringResource(R.string.halo_scene_transition)) {
                        val transitions = HaloCoordinatedTransition.entries
                            .filter { it != HaloCoordinatedTransition.LEGACY }
                        HaloChoices(
                            options = listOf(
                                stringResource(R.string.halo_scene_orbit),
                                stringResource(R.string.halo_scene_liquid),
                                stringResource(R.string.halo_scene_ripple),
                                stringResource(R.string.halo_scene_particles),
                            ),
                            selectedIndex = transitions.indexOf(halo.resolvedTransition).coerceAtLeast(0),
                            onSelect = { index -> update { it.copy(
                                coordinatedTransition = transitions[index],
                                orbitHandoff = true,
                            ) } },
                            columns = 2,
                        )
                        Text(
                            text = stringResource(when (halo.resolvedTransition) {
                                HaloCoordinatedTransition.ORBIT -> R.string.halo_orbit_handoff_hint
                                HaloCoordinatedTransition.LIQUID_MORPH -> R.string.halo_scene_liquid_hint
                                HaloCoordinatedTransition.LEGACY -> R.string.halo_scene_legacy_hint
                                HaloCoordinatedTransition.RIPPLE -> R.string.halo_scene_ripple_hint
                                HaloCoordinatedTransition.PARTICLES -> R.string.halo_scene_particles_hint
                            }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                3 -> {
                    HaloPanel {
                        SwitchRow(
                            title = stringResource(R.string.halo_flow_enabled),
                            subtitle = stringResource(R.string.halo_flow_priority),
                            checked = halo.flow.enabled,
                            onCheckedChange = { value -> updateFlow { it.copy(enabled = value) } },
                        )
                    }
                    HaloPanel {
                        events.forEachIndexed { index, title ->
                            NavRow(
                                purrIndex = index,
                                title = stringResource(title),
                                subtitle = stringResource(eventHints[index]),
                                icon = eventIcons[index],
                                onClick = { page = index + 6 },
                            )
                        }
                    }
                }
                4 -> {
                    HaloOwnerPicker(halo, update)
                    HaloPanel {
                        SwitchRow(
                            title = stringResource(R.string.halo_fusion_multi),
                            subtitle = stringResource(R.string.halo_fusion_multi_hint,
                        ),
                            checked = halo.multiActivity,
                            onCheckedChange = { enabled -> update { it.copy(multiActivity = enabled) } },
                        )
                    }
                    HaloBehavior(halo, update, onOpenApps, group = 4)
                    HaloPanel {
                        HaloChoices(
                            options = listOf(
                                stringResource(R.string.power_smooth),
                                stringResource(R.string.power_balanced),
                                stringResource(R.string.power_saver),
                            ),
                            selectedIndex = halo.profile.ordinal,
                            onSelect = { index ->
                                val mode = PowerProfile.entries[index]
                                update { it.copy(powerProfile = mode, ecoMotion = mode != PowerProfile.SMOOTH) }
                            },
                            columns = 1,
                        )
                    }
                }
                5 -> {
                    HaloDemo(halo, accent, settings.island.waterdrop)
                    HaloGeometryPicker(halo, update, updateEffect, settings.island.waterdrop)
                }
                6, 7, 9 -> {
                    val group = when (page) {
                        6 -> HaloFlowGroup.MUSIC
                        7 -> HaloFlowGroup.NOTICES
                        else -> HaloFlowGroup.ENERGY
                    }
                    HaloFlowSettings(halo, accent, group = group, update = updateFlow,
                        waterdrop = settings.island.waterdrop, updateHalo = update)
                }
                8 -> {
                    HaloEventSample(halo, HaloEventSlot.DOWNLOAD, accent, settings.island.waterdrop)
                    HaloBehavior(halo, update, onOpenApps, group = 2)
                }
            }
        }
    }
    }
}

@Composable
private fun HaloEventSample(halo: HaloConfig, slot: HaloEventSlot, accent: Int, waterdrop: Boolean) {
    HaloPanel(title = stringResource(R.string.island_halo_section_preview)) {
        HaloPreview(
            halo.copy(enabled = true, effect = halo.effectFor(slot), unknownProgress = HaloUnknownProgress.WAVE),
            when (slot) {
                HaloEventSlot.COMPLETION -> 1f
                HaloEventSlot.CALL, HaloEventSlot.ERROR -> null
                else -> 0.68f
            },
            accent, waterdrop = waterdrop,
        )
    }
}

@Composable
private fun HaloOwnerPicker(halo: HaloConfig, update: UpdateHalo) {
    HaloPanel(title = stringResource(R.string.halo_scene_priority)) {
        Text(
            stringResource(R.string.halo_owner_priority_explainer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        val modes = listOf(HaloOwnerPriority.SMART, HaloOwnerPriority.MUSIC_FIRST, HaloOwnerPriority.MINIMAL)
        HaloChoices(
            options = listOf(
                stringResource(R.string.halo_symphony),
                stringResource(R.string.halo_symphony_music),
                stringResource(R.string.halo_symphony_minimal),
            ),
            selectedIndex = modes.indexOf(halo.ownerPriority).coerceAtLeast(0),
            onSelect = { index -> update { it.copy(ownerPriority = modes[index]) } },
            columns = 1,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(when (halo.ownerPriority) {
                HaloOwnerPriority.MUSIC_FIRST -> R.string.halo_symphony_music_hint
                HaloOwnerPriority.MINIMAL -> R.string.halo_symphony_minimal_hint
                else -> R.string.halo_symphony_hint
            }),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HaloDemo(halo: HaloConfig, themeAccent: Int, waterdrop: Boolean) {
    var progress by rememberSaveable { mutableFloatStateOf(DEMO_PROGRESS) }
    var unknown by rememberSaveable { mutableStateOf(false) }
    HaloPanel(title = stringResource(R.string.island_halo_section_preview)) {
        HaloPreview(
            halo = halo, progress = progress.takeUnless { unknown }?.div(PERCENT),
            themeAccent = themeAccent, waterdrop = waterdrop,
        )
        HaloChoices(
            options = listOf(
                stringResource(R.string.island_halo_demo_known),
                stringResource(R.string.island_halo_demo_unknown),
            ),
            selectedIndex = if (unknown) 1 else 0,
            onSelect = { unknown = it == 1 },
            modifier = Modifier.padding(top = 12.dp),
        )
        if (!unknown) {
            SliderRow(
                label = stringResource(R.string.island_halo_demo_progress),
                value = progress,
                valueText = percent(progress.roundToInt()),
                onValueChange = { progress = it.roundToInt().toFloat() },
            )
        }
        Text(
            text = stringResource(R.string.island_halo_demo_note),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HaloPalettePicker(halo: HaloConfig, accent: Int, update: UpdateHalo) {
    HaloPanel(title = stringResource(R.string.island_halo_section_palette)) {
        val presets = HaloFusionPalette.entries
        val themes = DualToneTheme.selectable
        val themeStart = presets.size + 2
        val storedTheme = themes.indexOfFirst { it.rimColors == halo.customFusionColors }
        val fusion = halo.fusionPalette
        val selected = when {
            storedTheme >= 0 -> themeStart + storedTheme
            halo.customFusionColors.isNotEmpty() -> -1
            fusion != null -> fusion.ordinal + 2
            halo.paletteMode == HaloPaletteMode.THEME -> 0
            halo.paletteMode == HaloPaletteMode.WAVE_GRADIENT -> 1
            else -> -1
        }
        val theme = LocalDualToneTheme.current
        val themeColors = theme?.rimColors?.takeIf { it.size >= 2 }
            ?: listOf(accent.toLong() and 0xFFFFFFFFL, accent.toLong() and 0xFFFFFFFFL)
        val wave = listOf(
            HaloEffect.DEFAULT_PRIMARY_COLOR, HaloEffect.DEFAULT_MID_COLOR, HaloEffect.DEFAULT_SECONDARY_COLOR,
        )
        HaloChoices(
            options = listOf(stringResource(R.string.island_halo_palette_theme), "Wave") +
                presets.map { it.label() } + themes.map { themePreset ->
                    if (presets.any { it.label() == themePreset.displayName }) {
                        "${themePreset.displayName} · Theme"
                    } else {
                        themePreset.displayName
                    }
                },
            selectedIndex = selected,
            onSelect = { index -> update { old ->
                old.copy(
                    paletteMode = if (index == 0) HaloPaletteMode.THEME else HaloPaletteMode.WAVE_GRADIENT,
                    useCurrentTheme = index == 0,
                    fusionPalette = presets.getOrNull(index - 2),
                    customFusionColors = themes.getOrNull(index - themeStart)?.rimColors.orEmpty(),
                )
            } },
            swatches = listOf(themeColors, wave) + presets.map { listOf(it.first, it.middle, it.last) } +
                themes.map { it.rimColors },
        )
    }
}

@Composable
private fun HaloEffectsPicker(halo: HaloConfig, accent: Int, update: UpdateEffect, waterdrop: Boolean) {
    val effect = halo.effect
    HaloPanel(title = stringResource(R.string.island_halo_section_effect)) {
        val options = haloEffectOptions()
        HaloEffectGallery(
            halo = halo,
            accent = accent,
            labels = options.map { it.label },
            effects = options.map { it.applyTo(effect) },
            selected = options.indexOfFirst { it.matches(effect.withoutGeneralSpectrum()) },
            onSelect = { index -> update { options[index].applyTo(it) } },
            waterdrop = waterdrop,
        )
        Text(
            stringResource(R.string.halo_scene_gallery_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        SectionLabel(stringResource(R.string.halo_fusion_color_motion))
        val motions = HaloColorMotion.entries.filter { it != HaloColorMotion.STATIC }
        val motionNames = listOf("Chromatic Flow", "Color Breathing", "Energy Chase", "Dual Fusion", "Adaptive Color")
        HaloChoices(
            options = motionNames,
            selectedIndex = motions.indexOf(effect.colorMotion).coerceAtLeast(0),
            onSelect = { index -> update { it.copy(colorMotion = motions[index]) } },
            columns = 2,
        )
        SliderRow(
            label = stringResource(R.string.island_halo_opacity),
            value = effect.opacityPercent.toFloat(),
            valueText = percent(effect.opacityPercent),
            valueRange = 10f..PERCENT,
            onValueChange = { value -> update { it.copy(opacityPercent = value.roundToInt()) } },
        )
        SliderRow(
            label = stringResource(R.string.island_halo_speed),
            value = effect.speedPercent.toFloat(),
            valueText = percent(effect.speedPercent),
            valueRange = HaloEffect.MIN_SPEED_PERCENT.toFloat()..HaloEffect.MAX_SPEED_PERCENT.toFloat(),
            steps = 34,
            onValueChange = { value -> update { it.copy(speedPercent = value.roundToInt()) } },
        )
        SectionLabel(stringResource(R.string.island_halo_direction))
        HaloChoices(
            options = listOf(
                stringResource(R.string.island_halo_clockwise),
                stringResource(R.string.island_halo_counterclockwise),
            ),
            selectedIndex = effect.direction.ordinal,
            onSelect = { index -> update { it.copy(direction = HaloDirection.entries[index]) } },
        )
    }
}

@Composable
private fun HaloGeometryPicker(halo: HaloConfig, update: UpdateHalo, updateEffect: UpdateEffect, waterdrop: Boolean) {
    HaloPanel(title = stringResource(R.string.island_halo_section_geometry)) {
        SliderRow(
            label = stringResource(R.string.island_halo_thickness),
            value = halo.effect.thicknessDp,
            valueText = formatDp(halo.effect.thicknessDp),
            valueRange = 0.5f..8f,
            steps = 14,
            onValueChange = { value -> updateEffect { it.copy(thicknessDp = value) } },
        )
        SliderRow(
            label = stringResource(R.string.island_halo_glow_radius),
            value = halo.effect.glowRadiusDp,
            valueText = formatDp(halo.effect.glowRadiusDp),
            valueRange = 0f..24f,
            steps = 23,
            onValueChange = { value -> updateEffect { it.copy(glowRadiusDp = value) } },
        )
        if (halo.effect.glowRadiusDp > 0f) {
            SliderRow(
                label = stringResource(R.string.island_halo_glow_intensity),
                value = halo.effect.glowIntensityPercent.toFloat(),
                valueText = percent(halo.effect.glowIntensityPercent),
                onValueChange = { value -> updateEffect { it.copy(glowIntensityPercent = value.roundToInt()) } },
            )
        }
        SwitchRow(
            title = stringResource(R.string.halo_scene_fit_camera),
            subtitle = stringResource(R.string.halo_scene_fit_camera_hint),
            checked = halo.fitCameraContour,
            onCheckedChange = { value -> update { it.copy(fitCameraContour = value) } },
        )
        if (!halo.fitCameraContour && !waterdrop) SliderRow(
            label = stringResource(R.string.island_halo_radius),
            value = halo.radiusDp,
            valueText = if (halo.radiusDp <= 0f) {
                stringResource(R.string.island_halo_radius_auto)
            } else {
                formatDp(halo.radiusDp)
            },
            valueRange = 0f..80f,
            onValueChange = { value -> update { it.copy(radiusDp = value.roundToInt().toFloat()) } },
        )
        if (!halo.fitCameraContour && (waterdrop || halo.radiusDp <= 0f)) {
            SliderRow(
                label = stringResource(R.string.island_halo_gap),
                value = halo.gapDp,
                valueText = formatDp(halo.gapDp),
                valueRange = 0f..16f,
                steps = 15,
                onValueChange = { value -> update { it.copy(gapDp = value) } },
            )
        }
    }
}

@Composable
private fun HaloBehavior(halo: HaloConfig, update: UpdateHalo, onOpenApps: () -> Unit, group: Int) {
    if (group == 2) HaloPanel(title = stringResource(R.string.island_halo_section_transfer)) {
        SwitchRow(
            title = stringResource(R.string.island_halo_from_pill),
            subtitle = stringResource(R.string.island_halo_from_pill_subtitle),
            checked = halo.transferFromPill,
            onCheckedChange = { value -> update { it.copy(transferFromPill = value) } },
        )
        if (halo.transferFromPill) {
            val seconds = halo.pillDurationClampedMs / MILLIS_PER_SECOND
            val minimum = HaloConfig.PILL_DURATION_MIN_MS / MILLIS_PER_SECOND
            val maximum = HaloConfig.PILL_DURATION_MAX_MS / MILLIS_PER_SECOND
            SliderRow(
                label = stringResource(R.string.island_halo_pill_duration),
                value = seconds,
                valueText = stringResource(R.string.island_halo_seconds, seconds),
                valueRange = minimum..maximum,
                steps = 11,
                onValueChange = { value ->
                    update { it.copy(pillDurationMs = (value * MILLIS_PER_SECOND).roundToInt()) }
                },
            )
        }
        SwitchRow(
            title = stringResource(R.string.island_halo_until_end),
            subtitle = stringResource(R.string.island_halo_until_end_hint),
            checked = halo.untilTransferEnd,
            onCheckedChange = { value -> update { it.copy(untilTransferEnd = value) } },
        )
    }
    if (group == 4) HaloPanel(title = stringResource(R.string.island_halo_section_focus)) {
        Text(
            stringResource(R.string.halo_transfer_focus_explainer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HaloChoices(
            options = listOf(
                stringResource(R.string.island_halo_focus_selected),
                stringResource(R.string.island_halo_focus_last),
                stringResource(R.string.island_halo_focus_priority),
            ),
            selectedIndex = halo.focusPolicy.ordinal,
            onSelect = { index -> update { it.copy(focusPolicy = HaloFocusPolicy.entries[index]) } },
        )
    }
    if (group == 4) HaloPanel(title = stringResource(R.string.island_halo_section_unknown)) {
        HaloChoices(
            options = listOf(
                stringResource(R.string.island_halo_unknown_wave),
                stringResource(R.string.island_halo_unknown_pill),
            ),
            selectedIndex = if (halo.unknownProgress == HaloUnknownProgress.PILL_ONLY) 1 else 0,
            onSelect = { index ->
                update {
                    it.copy(
                        unknownProgress = if (index == 1) HaloUnknownProgress.PILL_ONLY else HaloUnknownProgress.WAVE,
                    )
                }
            },
        )
    }
    if (group == 4) HaloPanel {
        NavRow(
            title = stringResource(R.string.island_halo_apps_open),
            subtitle = stringResource(R.string.island_halo_apps_open_subtitle),
            icon = Icons.Filled.Apps,
            onClick = onOpenApps,
        )
    }
}

@Composable
internal fun effectOptions(): List<String> =
    listOf(
        stringResource(R.string.island_halo_effect_wave),
        stringResource(R.string.island_halo_effect_breathing),
        stringResource(R.string.island_halo_effect_comet),
        stringResource(R.string.island_halo_effect_trace),
        stringResource(R.string.island_halo_effect_pulse),
        stringResource(R.string.island_halo_effect_heartbeat),
        stringResource(R.string.island_halo_effect_dots),
        stringResource(R.string.island_halo_effect_segments),
        stringResource(R.string.island_halo_effect_bloom),
        stringResource(R.string.island_halo_effect_multi),
    )

@Composable
private fun percent(value: Int): String = stringResource(R.string.island_halo_percent, value)

private const val PERCENT = 100f
private const val DEMO_PROGRESS = 68f
private const val MILLIS_PER_SECOND = 1_000f
