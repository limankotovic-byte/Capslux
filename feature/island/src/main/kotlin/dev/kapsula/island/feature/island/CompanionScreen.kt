package dev.kapsula.island.feature.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.CompanionConfig
import dev.kapsula.island.core.model.CompanionMotion
import dev.kapsula.island.core.model.CompanionSeparation
import dev.kapsula.island.core.model.CompanionShape
import dev.kapsula.island.core.model.IslandSide
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.ui.components.IslandPreview
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SegmentedPair
import dev.kapsula.island.core.ui.components.SliderRow
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.components.SwitchRow

/**
 * Подэкран «Вторая капсула» (02 §4.4): включение, прогресс-кольцо, форма,
 * сторона и зазор. В оригинале функция была платной — у нас доступна всем (F-12).
 */
@Composable
fun CompanionScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val companion = settings.companion
    var replay by remember { mutableIntStateOf(0) }
    var action by remember { mutableStateOf(CompanionDemoAction.SHOW) }
    var swapped by remember { mutableStateOf(false) }
    val reveal = remember { Animatable(0f) }
    val exchange = remember { Animatable(1f) }
    // All preview gestures share one coroutine. A mode change cancels the old
    // demo instead of allowing a stale close to cancel the new reveal.
    LaunchedEffect(
        replay, companion.side, companion.shape, companion.separation,
        companion.gapDp, settings.animation.speedPercent,
    ) {
        val requested = action
        action = CompanionDemoAction.SHOW
        when (requested) {
            CompanionDemoAction.SHOW -> {
                exchange.snapTo(1f)
                swapped = false
                reveal.snapTo(0f)
                reveal.animateTo(1f, tween(
                    CompanionMotion.durationMs(companion.separation, settings.animation.speedPercent,
                        appearing = true).toInt(), easing = LinearEasing))
            }
            CompanionDemoAction.HIDE -> reveal.animateTo(0f, tween(
                CompanionMotion.durationMs(companion.separation, settings.animation.speedPercent,
                    appearing = false).toInt(), easing = LinearEasing))
            CompanionDemoAction.EXCHANGE -> {
                exchange.snapTo(0f)
                swapped = !swapped
                exchange.animateTo(1f, tween(
                    CompanionMotion.exchangeDurationMs(settings.animation.speedPercent).toInt(),
                    easing = LinearEasing))
            }
        }
    }
    val demoBusy = exchange.isRunning || reveal.isRunning
    fun play(request: CompanionDemoAction) {
        if (demoBusy) return
        action = request
        replay++
    }

    val update: ((CompanionConfig) -> CompanionConfig) -> Unit = { transform ->
        updater.update { it.copy(companion = transform(it.companion)) }
    }

    SubScreenScaffold(
        title = stringResource(R.string.island_nav_companion),
        subtitle = stringResource(R.string.island_companion_caption),
        onBack = onBack,
        onReset = { updater.update { it.copy(companion = CompanionConfig()) } },
        insetContent = true,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val nextAction = when {
                reveal.value < REVEAL_READY -> CompanionDemoAction.SHOW
                !swapped -> CompanionDemoAction.EXCHANGE
                else -> CompanionDemoAction.HIDE
            }
            val actionLabel = stringResource(when (nextAction) {
                CompanionDemoAction.SHOW -> R.string.island_companion_replay
                CompanionDemoAction.EXCHANGE -> R.string.island_companion_exchange_preview
                CompanionDemoAction.HIDE -> R.string.island_companion_return_preview
            })
            IslandPreview(
                settings = settings.copy(companion = companion.copy(enabled = true)),
                companionReveal = reveal.value,
                companionSwapped = swapped,
                companionExchange = exchange.value,
                modifier = Modifier.clickable(
                    enabled = !demoBusy,
                    onClickLabel = actionLabel,
                    onClick = { play(nextAction) },
                ),
            )
            Spacer(Modifier.height(12.dp))

            SwitchRow(
                title = stringResource(R.string.island_companion_enable),
                subtitle = stringResource(R.string.island_companion_enable_subtitle),
                checked = companion.enabled,
                onCheckedChange = { value -> update { it.copy(enabled = value) } },
            )

            SectionLabel(stringResource(R.string.island_companion_progress_section))
            SwitchRow(
                title = stringResource(R.string.island_companion_progress_ring),
                subtitle = stringResource(R.string.island_companion_progress_ring_subtitle),
                checked = companion.progressRing,
                onCheckedChange = { value -> update { it.copy(progressRing = value) } },
            )

            SectionLabel(stringResource(R.string.island_companion_separation))
            SegmentedPair(
                options = listOf(
                    stringResource(R.string.island_companion_split_drop),
                    stringResource(R.string.island_companion_split_pop),
                    stringResource(R.string.island_companion_split_slide),
                ),
                selectedIndex = companion.separation.ordinal,
                onSelect = { index ->
                    update { it.copy(separation = CompanionSeparation.entries[index]) }
                },
            )
            SectionHint(stringResource(R.string.island_companion_separation_hint))

            SectionLabel(stringResource(R.string.island_companion_style))
            SegmentedPair(
                options = listOf(
                    stringResource(R.string.island_companion_shape_pill),
                    stringResource(R.string.island_companion_shape_rounded),
                    stringResource(R.string.island_companion_shape_sharp),
                ),
                selectedIndex = companion.shape.visibleShape.ordinal,
                onSelect = { index -> update { it.copy(shape = CompanionShape.entries[index]) } },
            )
            Spacer(Modifier.height(8.dp))

            SectionLabel(stringResource(R.string.island_companion_side))
            SegmentedPair(
                options =
                    listOf(
                        stringResource(R.string.island_side_left),
                        stringResource(R.string.island_side_right),
                    ),
                selectedIndex = if (companion.side == IslandSide.LEFT) 0 else 1,
                onSelect = { index ->
                    update { it.copy(side = if (index == 0) IslandSide.LEFT else IslandSide.RIGHT) }
                },
            )
            Spacer(Modifier.height(8.dp))
            SliderRow(
                label = stringResource(R.string.island_companion_gap),
                value = companion.gapDp.toFloat(),
                valueText = stringResource(R.string.island_companion_gap_value, companion.gapDp),
                valueRange = 0f..24f,
                onValueChange = { value -> update { it.copy(gapDp = value.toInt()) } },
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

private const val REVEAL_READY = 0.999f

private enum class CompanionDemoAction { SHOW, HIDE, EXCHANGE }
