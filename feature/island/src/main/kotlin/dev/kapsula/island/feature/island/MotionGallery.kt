package dev.kapsula.island.feature.island

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BlurCircular
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.AnimationConfig
import dev.kapsula.island.core.model.MotionStyle
import dev.kapsula.island.core.model.MotionTokens
import dev.kapsula.island.core.ui.components.GlassSlider
import dev.kapsula.island.core.ui.components.GlassSwitch
import dev.kapsula.island.core.ui.components.KapsulaCard
import kotlin.math.roundToInt

private data class MotionTileSpec(
    val name: Int,
    val subtitle: Int,
    val icon: ImageVector,
    val tone: Int,
)

private fun MotionStyle.tileSpec(): MotionTileSpec = when (effective) {
    MotionStyle.ACCENT -> MotionTileSpec(
        R.string.island_animation_style_accent, R.string.island_animation_short_accent, Icons.Filled.FlashOn, 1,
    )
    MotionStyle.SPRING -> MotionTileSpec(
        R.string.island_animation_style_spring, R.string.island_animation_short_spring, Icons.Filled.GraphicEq, 0,
    )
    MotionStyle.CRT -> MotionTileSpec(
        R.string.island_animation_style_crt, R.string.island_animation_short_crt, Icons.Filled.Tv, 2,
    )
    MotionStyle.APERTURE -> MotionTileSpec(
        R.string.island_animation_style_aperture, R.string.island_animation_short_aperture, Icons.Filled.Camera, 1,
    )
    MotionStyle.EVENT_HORIZON -> MotionTileSpec(
        R.string.island_animation_style_horizon, R.string.island_animation_short_horizon, Icons.Filled.BlurCircular, 2,
    )
    MotionStyle.MAGIC_LAMP -> MotionTileSpec(
        R.string.island_animation_style_lamp, R.string.island_animation_short_lamp, Icons.Filled.Waves, 0,
    )
    MotionStyle.HEXAGON -> MotionTileSpec(
        R.string.island_animation_style_hexagon, R.string.island_animation_short_hexagon, Icons.Filled.Hexagon, 1,
    )
    MotionStyle.PHOENIX -> MotionTileSpec(
        R.string.island_animation_style_phoenix, R.string.island_animation_short_phoenix, Icons.Filled.Waves, 2,
    )
    else -> MotionStyle.SPRING.tileSpec()
}

internal fun motionHint(style: MotionStyle): Int = when (style.effective) {
    MotionStyle.ACCENT -> R.string.island_animation_accent_hint
    MotionStyle.CRT -> R.string.island_animation_crt_hint
    MotionStyle.APERTURE -> R.string.island_animation_aperture_hint
    MotionStyle.EVENT_HORIZON -> R.string.island_animation_horizon_hint
    MotionStyle.MAGIC_LAMP -> R.string.island_animation_lamp_hint
    MotionStyle.HEXAGON -> R.string.island_animation_hexagon_hint
    MotionStyle.PHOENIX -> R.string.island_animation_phoenix_hint
    else -> R.string.island_animation_elastic_hint
}

/** Compact gallery: two columns, with the final odd tile filling the row. */
@Composable
internal fun MotionGallery(
    selected: MotionStyle,
    random: Boolean,
    onSelect: (MotionStyle) -> Unit,
) {
    val options = MotionStyle.selectable
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { style ->
                    MotionTile(
                        spec = style.tileSpec(),
                        selected = !random && selected == style,
                        wide = pair.size == 1,
                        onClick = { onSelect(style) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MotionTile(
    spec: MotionTileSpec,
    selected: Boolean,
    wide: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = when (spec.tone) {
        1 -> scheme.secondary
        2 -> scheme.tertiary
        else -> scheme.primary
    }
    val fill by animateColorAsState(
        if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        label = "motion-tile-fill",
    )
    val rim by animateColorAsState(
        if (selected) scheme.primary else scheme.outlineVariant,
        label = "motion-tile-rim",
    )
    val text = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    val sub = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.78f) else scheme.onSurfaceVariant
    Surface(
        modifier = modifier.selectable(selected, onClick = onClick, role = Role.RadioButton),
        shape = RoundedCornerShape(16.dp),
        color = fill,
        border = BorderStroke(1.dp, rim),
    ) {
        if (wide) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MotionIcon(spec.icon, accent, selected)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(spec.name), style = MaterialTheme.typography.titleSmall, color = text)
                    Text(stringResource(spec.subtitle), style = MaterialTheme.typography.bodySmall, color = sub)
                }
                SelectionMark(selected)
            }
        } else {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 104.dp).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MotionIcon(spec.icon, accent, selected)
                    Spacer(Modifier.weight(1f))
                    SelectionMark(selected)
                }
                Text(stringResource(spec.name), style = MaterialTheme.typography.titleSmall, color = text)
                Text(stringResource(spec.subtitle), style = MaterialTheme.typography.bodySmall, color = sub)
            }
        }
    }
}

@Composable
private fun MotionIcon(icon: ImageVector, color: Color, selected: Boolean = false) {
    Box(
        modifier = Modifier.size(36.dp).background(
            color.copy(alpha = if (selected) 0.18f else 0.12f),
            RoundedCornerShape(11.dp),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SelectionMark(selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Icon(
        if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
        contentDescription = null,
        tint = if (selected) scheme.primary else scheme.outline,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
internal fun RandomMotionCard(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        if (checked) scheme.primaryContainer else scheme.surfaceContainerHigh,
        label = "random-motion-fill",
    )
    Surface(
        modifier = Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        shape = RoundedCornerShape(16.dp),
        color = fill,
        border = BorderStroke(1.dp, if (checked) scheme.primary else scheme.outlineVariant),
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MotionIcon(Icons.Filled.Shuffle, scheme.primary, checked)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    stringResource(R.string.island_animation_random),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (checked) scheme.onPrimaryContainer else scheme.onSurface,
                )
                Text(
                    stringResource(R.string.island_animation_random_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (checked) scheme.onPrimaryContainer.copy(alpha = 0.78f) else scheme.onSurfaceVariant,
                )
            }
            GlassSwitch(checked = checked, onCheckedChange = null, enabled = true)
        }
    }
}

/** One themed card, with accessible slider and immediate speed presets. */
@Composable
internal fun MotionSpeedCard(animation: AnimationConfig, onSpeedChange: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val speed = animation.speedPercent.coerceIn(MotionTokens.SPEED_MIN_PERCENT, MotionTokens.SPEED_MAX_PERCENT)
    val label = stringResource(R.string.island_animation_speed)
    val valueText = stringResource(R.string.island_animation_speed_value, speed)
    KapsulaCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MotionIcon(Icons.Filled.Speed, scheme.primary)
                Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(valueText, style = MaterialTheme.typography.headlineSmall, color = scheme.primary)
            }
            GlassSlider(
                value = speed.toFloat(),
                onValueChange = { onSpeedChange(it.roundToInt()) },
                valueRange = MotionTokens.SPEED_MIN_PERCENT.toFloat()..MotionTokens.SPEED_MAX_PERCENT.toFloat(),
                steps = 0,
                modifier = Modifier.fillMaxWidth().semantics {
                    contentDescription = label
                    stateDescription = valueText
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    stringResource(R.string.island_animation_slower),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.island_animation_faster),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(75, 100, 150).forEach { preset ->
                    val selected = speed == preset
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .selectable(selected, role = Role.RadioButton, onClick = { onSpeedChange(preset) }),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outlineVariant),
                    ) {
                        Box(Modifier.heightIn(min = 48.dp).padding(8.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.island_animation_speed_value, preset),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = scheme.outlineVariant)
            SpeedFooter(animation)
        }
    }
}

@Composable
private fun SpeedFooter(animation: AnimationConfig) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(
                if (animation.randomMotion) {
                    R.string.island_animation_speed_random
                } else {
                    R.string.island_animation_speed_open
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (!animation.randomMotion) {
            val detail = if (animation.style.effective == MotionStyle.SPRING) {
                stringResource(R.string.island_animation_speed_spring)
            } else {
                stringResource(R.string.island_animation_duration_ms, animation.expandDurationMs)
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
        }
    }
}

@Composable
internal fun MotionVibrationCard(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    KapsulaCard(
        modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MotionIcon(Icons.Filled.Vibration, scheme.secondary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.island_animation_vibration), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.island_animation_vibration_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            GlassSwitch(checked = checked, onCheckedChange = null, enabled = true)
        }
    }
}
