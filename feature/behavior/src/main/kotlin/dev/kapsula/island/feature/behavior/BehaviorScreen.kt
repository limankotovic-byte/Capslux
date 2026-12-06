package dev.kapsula.island.feature.behavior

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DoubleArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.ActionCatalog
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.GestureBinding
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.model.configuredGestureAction
import dev.kapsula.island.core.platform.ActionTitles
import dev.kapsula.island.core.platform.AppDirectory
import dev.kapsula.island.core.platform.InstalledApp
import dev.kapsula.island.core.ui.components.GesturePreviewMode
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.ScreenHeader
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SwitchRow
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/** Context-first gestures: learn, assign, and configure five dock slots from a single screen. */
@Composable
fun BehaviorScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    modifier: Modifier = Modifier,
) {
    val dimens = LocalKapsulaDimens.current
    val context = LocalContext.current
    var preview by remember { mutableStateOf(GestureType.TAP) }
    var mode by remember(settings.halo.enabled) {
        mutableStateOf(if (settings.halo.enabled) GesturePreviewMode.HALO else GesturePreviewMode.CAPSULE)
    }
    val cardModifier = Modifier.padding(horizontal = dimens.pageMargin)
    val apps = rememberBehaviorApps()
    var expanded by remember { mutableStateOf<String?>(null) }
    fun toggle(key: String) { expanded = if (expanded == key) null else key }
    fun assign(gesture: GestureType, action: ActionSpec) {
        updater.update { it.copy(gestures = it.gestures.filterNot { binding -> binding.gesture == gesture } +
            GestureBinding(gesture, action)) }
        expanded = null
    }
    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            title = stringResource(R.string.behavior_screen_title),
            subtitle = stringResource(R.string.behavior_flow_subtitle),
        )
        KapsulaCard(modifier = cardModifier) {
            BehaviorGuide(
                mode = mode,
                gesture = preview,
                action = previewAction(settings, preview, context, mode),
                onMode = { mode = it },
                onGesture = { preview = it },
            )
        }
        Spacer(Modifier.height(16.dp))
        KapsulaCard(modifier = cardModifier) {
            SwitchRow(
                title = stringResource(R.string.behavior_camera_touch),
                subtitle = stringResource(R.string.behavior_camera_touch_hint),
                checked = settings.behavior.cameraTouch,
                onCheckedChange = { value ->
                    updater.update { it.copy(behavior = it.behavior.copy(cameraTouch = value)) }
                },
            )
        }
        Spacer(Modifier.height(16.dp))
        SectionLabel(stringResource(R.string.behavior_flow_custom))
        KapsulaCard(modifier = cardModifier) {
            Column {
                GestureActionRow(
                    gesture = GestureType.DOUBLE_TAP,
                    action = settings.gestures.configuredGestureAction(GestureType.DOUBLE_TAP),
                    icon = Icons.Filled.DoubleArrow,
                    purrIndex = 0,
                    expanded = expanded == GestureType.DOUBLE_TAP.name,
                    apps = apps,
                    onToggle = { preview = GestureType.DOUBLE_TAP; toggle(GestureType.DOUBLE_TAP.name) },
                    onSelect = { assign(GestureType.DOUBLE_TAP, it) },
                )
                FlowDivider()
                GestureActionRow(
                    gesture = GestureType.TRIPLE_TAP,
                    action = settings.gestures.configuredGestureAction(GestureType.TRIPLE_TAP),
                    icon = Icons.Filled.Apps,
                    purrIndex = 1,
                    expanded = expanded == GestureType.TRIPLE_TAP.name,
                    apps = apps,
                    onToggle = { preview = GestureType.TRIPLE_TAP; toggle(GestureType.TRIPLE_TAP.name) },
                    onSelect = { assign(GestureType.TRIPLE_TAP, it) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        KapsulaCard(modifier = cardModifier) {
            Column {
                if (!settings.halo.enabled) {
                    SwitchRow(
                        title = stringResource(R.string.behavior_flow_music),
                        subtitle = stringResource(R.string.behavior_flow_music_hint),
                        checked = settings.behavior.musicSwipes,
                        onCheckedChange = { value ->
                            updater.update { it.copy(behavior = it.behavior.copy(musicSwipes = value)) }
                        },
                    )
                    FlowDivider()
                }
                Text(
                    text = stringResource(if (settings.halo.enabled) R.string.behavior_halo_swipes
                        else R.string.behavior_flow_fallback),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GestureActionRow(
                    gesture = GestureType.SWIPE_LEFT,
                    action = settings.gestures.configuredGestureAction(GestureType.SWIPE_LEFT),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    purrIndex = 2,
                    expanded = expanded == GestureType.SWIPE_LEFT.name,
                    apps = apps,
                    onToggle = { preview = GestureType.SWIPE_LEFT; toggle(GestureType.SWIPE_LEFT.name) },
                    onSelect = { assign(GestureType.SWIPE_LEFT, it) },
                )
                FlowDivider()
                GestureActionRow(
                    gesture = GestureType.SWIPE_RIGHT,
                    action = settings.gestures.configuredGestureAction(GestureType.SWIPE_RIGHT),
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    purrIndex = 3,
                    expanded = expanded == GestureType.SWIPE_RIGHT.name,
                    apps = apps,
                    onToggle = { preview = GestureType.SWIPE_RIGHT; toggle(GestureType.SWIPE_RIGHT.name) },
                    onSelect = { assign(GestureType.SWIPE_RIGHT, it) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionLabel("Quick Dock")
        SectionHint(stringResource(R.string.behavior_flow_dock_hint))
        KapsulaCard(modifier = cardModifier) {
            Column {
                DockSettings(settings.behavior.slots()) { toggle("dock:$it") }
                val slot = expanded?.takeIf { it.startsWith("dock:") }?.substringAfter(':')?.toIntOrNull()
                if (slot != null && slot in settings.behavior.slots().indices) {
                    androidx.compose.runtime.key(slot) {
                        InlineActionPicker(settings.behavior.slots()[slot], true, apps) { action ->
                            updater.update {
                                val dockAction = action.takeUnless { value -> value.id == "none" }
                                it.copy(behavior = it.behavior.withSlot(slot, dockAction))
                            }
                            expanded = null
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        KapsulaCard(modifier = cardModifier) {
            Column {
                SwitchRow(
                    title = stringResource(R.string.behavior_haptic),
                    subtitle = stringResource(R.string.behavior_haptic_hint),
                    checked = settings.animation.vibration,
                    onCheckedChange = { value ->
                        updater.update { it.copy(animation = it.animation.copy(vibration = value)) }
                    },
                )
                FlowDivider()
                SwitchRow(
                    title = stringResource(R.string.behavior_require_unlock),
                    subtitle = stringResource(R.string.behavior_require_unlock_hint),
                    checked = settings.island.requireUnlockForGestures,
                    onCheckedChange = { value ->
                        updater.update { it.copy(island = it.island.copy(requireUnlockForGestures = value)) }
                    },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
@Suppress("LongParameterList")
private fun GestureActionRow(
    gesture: GestureType,
    action: ActionSpec?,
    icon: ImageVector,
    purrIndex: Int,
    expanded: Boolean,
    apps: List<InstalledApp>?,
    onToggle: () -> Unit,
    onSelect: (ActionSpec) -> Unit,
) {
    val context = LocalContext.current
    Column {
        NavRow(
            purrIndex = purrIndex,
            title = gestureTitle(gesture),
            subtitle = flowActionLabel(context, action),
            icon = icon,
            onClick = onToggle,
        )
        AnimatedVisibility(visible = expanded) {
            InlineActionPicker(action, false, apps, onSelect)
        }
    }
}

@Composable
private fun FlowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

internal fun flowActionLabel(context: Context, action: ActionSpec?): String {
    val id = action?.id ?: ActionCatalog.NOTHING.id
    if (id == "quick_dock") return "Quick Dock"
    val app = action?.params?.get("package")?.let { AppDirectory.label(context, it) }
    return app ?: ActionTitles.title(context, id)
}

private fun previewAction(
    settings: KapsulaSettings,
    gesture: GestureType,
    context: Context,
    mode: GesturePreviewMode,
): String {
    if (gesture == GestureType.LONG_PRESS) return context.getString(R.string.behavior_history_fixed)
    val action = when (gesture) {
        GestureType.TAP -> ActionSpec(if (mode == GesturePreviewMode.CAMERA) "none" else "island_expand")
        GestureType.SWIPE_DOWN -> ActionSpec("island_collapse")
        else -> previewMediaSwipe(settings, gesture, mode) ?: settings.gestures.configuredGestureAction(gesture)
    }
    return flowActionLabel(context, action)
}

private fun previewMediaSwipe(
    settings: KapsulaSettings,
    gesture: GestureType,
    mode: GesturePreviewMode,
): ActionSpec? {
    if (mode != GesturePreviewMode.CAPSULE || settings.halo.enabled || !settings.behavior.musicSwipes) return null
    return when (gesture) {
        GestureType.SWIPE_LEFT -> ActionSpec("media_previous")
        GestureType.SWIPE_RIGHT -> ActionSpec("media_next")
        else -> null
    }
}
