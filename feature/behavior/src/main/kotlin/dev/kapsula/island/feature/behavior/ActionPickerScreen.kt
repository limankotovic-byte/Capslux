package dev.kapsula.island.feature.behavior

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.kapsula.island.core.model.ActionCatalog
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.BehaviorConfig
import dev.kapsula.island.core.model.GestureBinding
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.model.configuredGestureAction
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/** Compatibility route. The Behavior page now opens the same picker inline. */
@Composable
fun ActionPickerScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    gestureName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slot = gestureName.takeIf { it.startsWith("dock:") }
        ?.substringAfter(':')?.toIntOrNull()?.takeIf { it in 0 until BehaviorConfig.DOCK_SIZE }
    val gesture = GestureType.entries.firstOrNull { it.name == gestureName && it in ActionCatalog.customGestures }
    if (slot == null && gesture == null) return
    val current = if (slot != null) settings.behavior.slots()[slot]
        else settings.gestures.configuredGestureAction(requireNotNull(gesture))
    val title = if (slot != null) "Quick Dock · ${slot + 1}" else gestureTitle(requireNotNull(gesture))
    val apps = rememberBehaviorApps()
    fun select(action: ActionSpec) {
        updater.update { value ->
            if (slot != null) {
                val dockAction = action.takeUnless { it.id == "none" }
                value.copy(behavior = value.behavior.withSlot(slot, dockAction))
            }
            else value.copy(gestures = value.gestures.filterNot { it.gesture == gesture } +
                GestureBinding(requireNotNull(gesture), action))
        }
        onBack()
    }
    SubScreenScaffold(
        title = title,
        subtitle = stringResource(R.string.behavior_action_picker_title),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = LocalKapsulaDimens.current.pageMargin)) {
            KapsulaCard {
                InlineActionPicker(current, slot != null, apps, ::select)
            }
        }
    }
}
