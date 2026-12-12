package dev.kapsula.island.feature.behavior

import dev.kapsula.island.core.ui.theme.LocalTabActive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.ui.components.ChoiceChips
import dev.kapsula.island.core.ui.components.GesturePreviewMode
import dev.kapsula.island.core.ui.components.GestureStagePreview

private val guideGestures = listOf(
    GestureType.TAP, GestureType.DOUBLE_TAP, GestureType.TRIPLE_TAP,
    GestureType.LONG_PRESS, GestureType.SWIPE_LEFT, GestureType.SWIPE_RIGHT,
)

@Composable
@Suppress("MagicNumber", "LongMethod")
internal fun BehaviorGuide(
    mode: GesturePreviewMode,
    gesture: GestureType,
    action: String,
    onMode: (GesturePreviewMode) -> Unit,
    onGesture: (GestureType) -> Unit,
) {
    val modes = listOf(
        stringResource(R.string.behavior_scene_capsule),
        "Halo",
        stringResource(R.string.behavior_scene_camera),
    )
    val labels = listOf(
        stringResource(R.string.behavior_short_tap),
        stringResource(R.string.behavior_short_double),
        stringResource(R.string.behavior_short_triple),
        stringResource(R.string.behavior_short_hold),
        stringResource(R.string.behavior_short_left),
        stringResource(R.string.behavior_short_right),
    )
    val index = guideGestures.indexOf(gesture)
    val progress = remember { Animatable(1f) }
    val pulse = remember { Animatable(1f) }
    val active = LocalTabActive.current
    LaunchedEffect(mode, gesture, active) {
        if (!active) return@LaunchedEffect
        progress.snapTo(0f)
        pulse.snapTo(0f)
        progress.animateTo(1f, tween(520))
        repeat(2) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(560))
        }
    }
    Column {
        GestureStagePreview(
            gestureLabel = "${modes[mode.ordinal]} · ${gestureTitle(gesture)}",
            actionTitle = action,
            gesture = gesture,
            mode = mode,
        )
        Spacer(Modifier.height(14.dp))
        GuideStep(stringResource(R.string.behavior_guide_state))
        var root by remember { mutableStateOf(Rect.Zero) }
        var source by remember { mutableStateOf(Rect.Zero) }
        var upper by remember { mutableStateOf(Rect.Zero) }
        var lower by remember { mutableStateOf(Rect.Zero) }
        Box(Modifier.fillMaxWidth().onGloballyPositioned { root = it.unclippedRect() }) {
            Column(Modifier.padding(end = 7.dp)) {
                ChoiceChips(
                    options = modes,
                    selectedIndex = mode.ordinal,
                    onSelect = { onMode(GesturePreviewMode.entries[it]) },
                    modifier = Modifier.onGloballyPositioned { source = it.unclippedRect() },
                    columns = 3,
                    inactiveAlpha = 0.76f,
                )
                Spacer(Modifier.height(24.dp))
                GuideStep(stringResource(R.string.behavior_guide_gesture))
                Spacer(Modifier.height(12.dp))
                ChoiceChips(
                    options = labels.take(3),
                    selectedIndex = if (index < 3) index else -1,
                    onSelect = { onGesture(guideGestures[it]) },
                    modifier = Modifier.onGloballyPositioned { upper = it.unclippedRect() },
                    columns = 3,
                    inactiveAlpha = 0.76f,
                )
                Spacer(Modifier.height(16.dp))
                ChoiceChips(
                    options = labels.drop(3),
                    selectedIndex = if (index >= 3) index - 3 else -1,
                    onSelect = { onGesture(guideGestures[it + 3]) },
                    modifier = Modifier.onGloballyPositioned { lower = it.unclippedRect() },
                    columns = 3,
                    inactiveAlpha = 0.76f,
                )
            }
            val color = MaterialTheme.colorScheme.primary
            Canvas(Modifier.matchParentSize()) {
                val sourceMeasured = root.width > 0f && source.width > 0f
                val targetsMeasured = upper.width > 0f && lower.width > 0f
                if (!sourceMeasured || !targetsMeasured) return@Canvas
                val gap = 8.dp.toPx()
                val tile = (source.width - gap * 2) / 3f
                fun center(column: Int) = tile * (column + 0.5f) + gap * column
                val sourceY = source.bottom - root.top
                val sourceX = source.left - root.left
                val junctionX = sourceX + center(1)
                val destination = if (index < 3) upper else lower
                val end = Offset(destination.left - root.left + center(index % 3), destination.top - root.top)
                val lane = sourceY + 9.dp.toPx()
                // All three states share the same configured gesture bus.
                val bus = Path().apply {
                    moveTo(sourceX + center(0), lane)
                    lineTo(sourceX + center(2), lane)
                    repeat(3) { column ->
                        moveTo(sourceX + center(column), sourceY)
                        lineTo(sourceX + center(column), lane)
                    }
                }
                drawPath(bus, color.copy(alpha = 0.16f), style = Stroke(5.dp.toPx()))
                drawPath(bus, color.copy(alpha = 0.85f), style = Stroke(1.5.dp.toPx()))
                drawCircle(color, 2.5.dp.toPx(), Offset(junctionX, lane))
                // Route to the right of the step label, then along the tile gutters.
                val edge = size.width - 3.dp.toPx()
                val entry = upper.top - root.top - 5.dp.toPx()
                val between = lower.top - root.top - 6.dp.toPx()
                val path = Path().apply {
                    moveTo(junctionX, lane)
                    lineTo(edge, lane)
                    lineTo(edge, if (index < 3) entry else between)
                    lineTo(end.x, if (index < 3) entry else between)
                    lineTo(end.x, end.y)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val length = measure.length
                if (length <= 0f) return@Canvas
                val drawn = Path()
                measure.getSegment(0f, length * progress.value, drawn, true)
                drawPath(path, color.copy(alpha = 0.12f), style = Stroke(1.dp.toPx()))
                drawPath(drawn, color.copy(alpha = 0.2f), style = Stroke(5.dp.toPx()))
                drawPath(drawn, color, style = Stroke(1.5.dp.toPx()))
                val signalPosition = if (progress.value < 1f) progress.value else pulse.value
                val signal = measure.getPosition(length * signalPosition)
                drawCircle(color.copy(alpha = 0.25f), 5.dp.toPx(), signal)
                drawCircle(color, 2.5.dp.toPx(), signal)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.behavior_flow_tutorial),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GuideStep(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(6.dp))
}

/** Unlike boundsInRoot, these coordinates stay intact when a parent scroll clips the guide. */
private fun LayoutCoordinates.unclippedRect(): Rect {
    val position = positionInRoot()
    return Rect(position.x, position.y, position.x + size.width, position.y + size.height)
}
