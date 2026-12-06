package dev.kapsula.island.feature.island

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.AnimationConfig
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.MotionStyle
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.model.resetIslandMotion
import dev.kapsula.island.core.ui.components.IslandPreview
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.components.SwitchRow

/** Настройки движения капсулы: стиль, скорость и вибрация. */
@Composable
fun AnimationScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animation = settings.animation
    val update: ((AnimationConfig) -> AnimationConfig) -> Unit = { transform ->
        updater.update { it.copy(animation = transform(it.animation)) }
    }
    var showExpanded by remember { mutableStateOf(false) }
    var replay by remember { mutableIntStateOf(0) }
    var previewClosed by remember { mutableStateOf(true) }
    var requestedStyle by remember { mutableStateOf(animation.style.effective) }
    var requestedRandom by remember { mutableStateOf(animation.randomMotion) }
    LaunchedEffect(replay, animation.style.effective, animation.randomMotion) {
        // Wait for the saved selection, otherwise a fast tap can replay the old style.
        if (replay > 0 && animation.style.effective == requestedStyle && animation.randomMotion == requestedRandom) {
            showExpanded = false
            snapshotFlow { previewClosed }.first { it }
            previewClosed = false
            showExpanded = true
            replay = 0
        }
    }

    SubScreenScaffold(
        title = stringResource(R.string.island_nav_animation),
        subtitle = stringResource(R.string.island_animation_caption),
        onBack = onBack,
        onReset = { updater.update { it.copy(animation = it.animation.resetIslandMotion()) } },
        modifier = modifier,
        insetContent = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            IslandPreview(
                settings = settings,
                expanded = showExpanded,
                modifier = Modifier.clickable {
                    replay = 0
                    if (!showExpanded) previewClosed = false
                    showExpanded = !showExpanded
                },
                onMotionSettled = { open -> previewClosed = !open },
            )
            SwitchRow(
                title = stringResource(R.string.island_animation_show_expansion),
                subtitle = stringResource(R.string.island_animation_show_expansion_subtitle),
                checked = showExpanded,
                onCheckedChange = { open ->
                    replay = 0
                    if (open) previewClosed = false
                    showExpanded = open
                },
            )

            SectionLabel(stringResource(R.string.island_animation_gallery_title))
            MotionGallery(
                selected = animation.style.effective,
                random = animation.randomMotion,
                onSelect = { style ->
                    requestedStyle = style
                    requestedRandom = false
                    update { it.copy(style = style, randomMotion = false) }
                    replay++
                },
            )
            Spacer(Modifier.height(10.dp))
            RandomMotionCard(
                checked = animation.randomMotion,
                onCheckedChange = { enabled ->
                    requestedStyle = animation.style.effective
                    requestedRandom = enabled
                    update { it.copy(randomMotion = enabled) }
                    replay++
                },
            )
            if (!animation.randomMotion) {
                SectionHint(stringResource(motionHint(animation.style.effective)))
            }

            Spacer(Modifier.height(16.dp))
            MotionSpeedCard(
                animation = animation,
                onSpeedChange = { speed -> update { it.copy(speedPercent = speed) } },
            )

            Spacer(Modifier.height(12.dp))
            MotionVibrationCard(
                checked = animation.vibration,
                onCheckedChange = { value -> update { it.copy(vibration = value) } },
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
