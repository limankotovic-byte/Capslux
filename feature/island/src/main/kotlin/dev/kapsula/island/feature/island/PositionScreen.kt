package dev.kapsula.island.feature.island

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.CameraPlacement
import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.IslandCalibrationPreset
import dev.kapsula.island.core.model.IslandSettings
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SliderRow
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.components.SwitchRow
import kotlin.math.roundToInt

/** One source of truth for placement: the interactive preview, with Auto reset.
 * Advanced pixel adjustments stay out of the way until explicitly opened.
 */
@Composable
fun PositionScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val island = settings.island
    val update: ((IslandSettings) -> IslandSettings) -> Unit = { transform ->
        updater.update { it.copy(island = transform(it.island)) }
    }
    var advanced by rememberSaveable { mutableStateOf(false) }
    val currentCalibration = IslandCalibrationPreset.capture(island)
    val savedCalibration = island.calibrationPreset
    val defaultCalibration = IslandCalibrationPreset()

    SubScreenScaffold(
        title = stringResource(R.string.island_nav_position),
        subtitle = stringResource(R.string.island_capsule_caption),
        onBack = onBack,
        insetContent = true,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HaloPanel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.island_position_camera),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    val resetPlacement = {
                        update {
                            it.copy(
                                cameraPlacement = CameraPlacement.AUTO,
                                waterdrop = false,
                                expandDirection = ExpandDirection.AUTO,
                            )
                        }
                    }
                    TextButton(onClick = resetPlacement) {
                        Text(stringResource(R.string.island_position_camera_auto))
                    }
                }
                CameraCalibrationPreview(settings) { placement ->
                    update {
                        it.copy(cameraPlacement = placement, expandDirection = ExpandDirection.AUTO, waterdrop = false)
                    }
                }
                SectionHint(stringResource(R.string.island_position_tap_camera_hint))
                TextButton(
                    onClick = { update { defaultCalibration.applyTo(it) } },
                    enabled = currentCalibration != defaultCalibration,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.island_position_defaults))
                }
            }

            HaloPanel(title = stringResource(R.string.island_position_expand_direction)) {
                DirectionModes(
                    selected = if (island.waterdrop) null else when (island.cameraPlacement) {
                        CameraPlacement.LEFT -> ExpandDirection.RIGHT
                        CameraPlacement.RIGHT -> ExpandDirection.LEFT
                        CameraPlacement.CENTER -> ExpandDirection.AUTO
                        CameraPlacement.AUTO -> island.expandDirection
                    },
                    onSelect = { direction ->
                        val placement = when (direction) {
                            ExpandDirection.LEFT -> CameraPlacement.RIGHT
                            ExpandDirection.RIGHT -> CameraPlacement.LEFT
                            ExpandDirection.AUTO -> CameraPlacement.CENTER
                        }
                        update {
                            it.copy(
                                cameraPlacement = placement, expandDirection = ExpandDirection.AUTO,
                                waterdrop = false,
                            )
                        }
                    },
                )
                Surface(
                    onClick = {
                        update {
                            it.copy(
                                cameraPlacement = CameraPlacement.CENTER, expandDirection = ExpandDirection.AUTO,
                                waterdrop = true, horizontalOffsetPx = 0, verticalOffsetPx = 0,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = if (island.waterdrop) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (island.waterdrop) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val accent = MaterialTheme.colorScheme.primary
                        Canvas(Modifier.weight(1f).height(42.dp)) {
                            val x = size.width / 2f
                            val w = size.width * 0.84f
                            val h = 26.dp.toPx()
                            drawRoundRect(accent.copy(alpha = 0.20f), Offset(x-w/2f, 0f),
                                Size(w, h), CornerRadius(7.dp.toPx()))
                            drawRoundRect(accent, Offset(x-w/2f, 0f), Size(w, h), CornerRadius(7.dp.toPx()),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx()))
                            val notch = androidx.compose.ui.graphics.Path().apply {
                                moveTo(x-12.dp.toPx(), 0f)
                                cubicTo(x-5.dp.toPx(), 0f, x-6.dp.toPx(), 17.dp.toPx(), x, 17.dp.toPx())
                                cubicTo(x+6.dp.toPx(), 17.dp.toPx(), x+5.dp.toPx(), 0f, x+12.dp.toPx(), 0f)
                                close()
                            }
                            drawPath(notch, Color(0xFF020409))
                        }
                        Text(stringResource(R.string.island_position_waterdrop), modifier = Modifier.weight(2f))
                    }
                }
                SectionHint(stringResource(if (island.waterdrop) R.string.island_position_waterdrop_hint
                    else R.string.island_position_expand_direction_hint))
            }

            HaloPanel(title = stringResource(R.string.island_position_expanded_section)) {
                SwitchRow(
                    title = stringResource(R.string.island_position_expanded_card),
                    subtitle = stringResource(R.string.island_position_expanded_card_subtitle),
                    checked = island.expandedAsCard,
                    onCheckedChange = { value -> update { it.copy(expandedAsCard = value) } },
                )
            }

            HaloPanel {
                TextButton(
                    onClick = { advanced = !advanced },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.island_position_fine_tuning))
                    Text(if (advanced) "  −" else "  +")
                }
                AnimatedVisibility(
                    visible = advanced,
                    enter = expandVertically(animationSpec = spring()) + fadeIn(),
                    exit = shrinkVertically(animationSpec = spring()) + fadeOut(),
                ) {
                    Column(Modifier.fillMaxWidth().animateContentSize()) {
                        SectionHint(stringResource(R.string.island_position_fine_tuning_hint))
                        if (!island.waterdrop) SliderRow(
                            label = stringResource(R.string.island_position_offset_x),
                            value = island.horizontalOffsetPx.toFloat().coerceIn(-64f, 64f),
                            valueText = formatPx(island.horizontalOffsetPx),
                            valueRange = -64f..64f,
                            onValueChange = { v -> update { it.copy(horizontalOffsetPx = v.roundToInt()) } },
                            onDecrement = { update { it.copy(horizontalOffsetPx = it.horizontalOffsetPx - 1) } },
                            onIncrement = { update { it.copy(horizontalOffsetPx = it.horizontalOffsetPx + 1) } },
                        )
                        if (!island.waterdrop) SliderRow(
                            label = stringResource(R.string.island_position_offset_y),
                            value = island.verticalOffsetPx.toFloat().coerceIn(-64f, 64f),
                            valueText = formatPx(island.verticalOffsetPx),
                            valueRange = -64f..64f,
                            onValueChange = { v -> update { it.copy(verticalOffsetPx = v.roundToInt()) } },
                            onDecrement = { update { it.copy(verticalOffsetPx = it.verticalOffsetPx - 1) } },
                            onIncrement = { update { it.copy(verticalOffsetPx = it.verticalOffsetPx + 1) } },
                        )
                        SliderRow(
                            label = stringResource(R.string.island_position_width),
                            value = island.widthDp.toFloat().coerceIn(0f, 220f),
                            valueText = sizeLabel(island.widthDp),
                            valueRange = 0f..220f,
                            onValueChange = { v -> update { it.copy(widthDp = (v.roundToInt() / 2) * 2) } },
                            onDecrement = { update { it.copy(widthDp = (it.widthDp - 2).coerceAtLeast(0)) } },
                            onIncrement = { update { it.copy(widthDp = incrementSize(it.widthDp)) } },
                        )
                        SliderRow(
                            label = stringResource(R.string.island_position_height),
                            value = island.heightDp.toFloat().coerceIn(0f, 80f),
                            valueText = sizeLabel(island.heightDp),
                            valueRange = 0f..80f,
                            onValueChange = { v -> update { it.copy(heightDp = (v.roundToInt() / 2) * 2) } },
                            onDecrement = { update { it.copy(heightDp = (it.heightDp - 2).coerceAtLeast(0)) } },
                            onIncrement = { update { it.copy(heightDp = incrementSize(it.heightDp)) } },
                        )
                        SliderRow(
                            label = stringResource(R.string.island_position_icon_inset),
                            value = island.iconInsetDp.toFloat().coerceIn(0f, 32f),
                            valueText = stringResource(R.string.island_position_dp, island.iconInsetDp),
                            valueRange = 0f..32f,
                            onValueChange = { v -> update { it.copy(iconInsetDp = v.roundToInt()) } },
                            onDecrement = { update { it.copy(iconInsetDp = (it.iconInsetDp - 1).coerceAtLeast(0)) } },
                            onIncrement = { update { it.copy(iconInsetDp = it.iconInsetDp + 1) } },
                        )
                    }
                }
            }

            HaloPanel(title = stringResource(R.string.island_position_preset_title)) {
                SectionHint(stringResource(
                    if (savedCalibration == null) R.string.island_position_preset_hint
                    else R.string.island_position_preset_saved,
                ))
                TextButton(
                    onClick = { update { it.copy(calibrationPreset = IslandCalibrationPreset.capture(it)) } },
                    enabled = currentCalibration != savedCalibration,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(
                        if (savedCalibration == null) R.string.island_position_preset_save
                        else R.string.island_position_preset_update,
                    ))
                }
                if (savedCalibration != null) {
                    TextButton(
                        onClick = { update { it.calibrationPreset?.applyTo(it) ?: it } },
                        enabled = currentCalibration != savedCalibration,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.island_position_preset_restore))
                    }
                    TextButton(
                        onClick = { update { it.copy(calibrationPreset = null) } },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.island_position_preset_delete))
                    }
                }
            }
        }
    }
}

/** Each selection has its own tiny live metaphor, unlike a row of duplicate text buttons. */
@Composable
private fun DirectionModes(selected: ExpandDirection?, onSelect: (ExpandDirection) -> Unit) {
    val modes = listOf(
        ExpandDirection.LEFT to stringResource(R.string.island_position_direction_left),
        ExpandDirection.AUTO to stringResource(R.string.island_position_direction_both),
        ExpandDirection.RIGHT to stringResource(R.string.island_position_direction_right),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        modes.forEach { (mode, label) ->
            val active = selected == mode
            val accent = MaterialTheme.colorScheme.primary
            val border by animateColorAsState(
                if (active) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                animationSpec = spring(), label = "direction-border",
            )
            Surface(
                onClick = { onSelect(mode) },
                modifier = Modifier.weight(1f).height(100.dp).semantics { contentDescription = label },
                shape = RoundedCornerShape(16.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(if (active) 1.5.dp else 1.dp, border),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(38.dp)) {
                        val middle = size.width / 2f
                        val radius = 7.dp.toPx()
                        val y = size.height / 2f
                        val left = if (mode != ExpandDirection.RIGHT) middle - size.width * 0.37f else middle - radius
                        val right = if (mode != ExpandDirection.LEFT) middle + size.width * 0.37f else middle + radius
                        val body = Color(0xFF132946)
                        drawRoundRect(
                            body, Offset(left, y - radius),
                            Size(right - left, radius * 2f), CornerRadius(radius),
                        )
                        drawRoundRect(
                            accent, Offset(left, y - radius),
                            Size(right - left, radius * 2f), CornerRadius(radius),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx()),
                        )
                        drawCircle(Color(0xFF020409), radius * 0.75f, Offset(middle, y))
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun formatPx(value: Int): String =
    if (value > 0) stringResource(R.string.island_position_offset_positive, value)
    else stringResource(R.string.island_position_px, value)

@Composable
private fun sizeLabel(value: Int): String =
    if (value == 0) stringResource(R.string.island_position_size_auto)
    else stringResource(R.string.island_position_dp, value)

private fun incrementSize(current: Int): Int = (if (current == 0) DEFAULT_SIZE_DP else current) + 2
private const val DEFAULT_SIZE_DP = 28
