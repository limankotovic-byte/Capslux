package dev.kapsula.island.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.R
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.isQuantumTheme

/** Стеклянная пилюля: одно пружинящее стекло переезжает между неподвижными вкладками. */
@Composable
fun PillNavBar(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val selection = selectedIndex.coerceIn(items.indices)
    val isNeon = isQuantumTheme()
    val optical = LocalKapsulaGlass.current
    var dragPosition by remember(items.size) { mutableStateOf<Float?>(null) }
    val currentSelection by rememberUpdatedState(selection)
    val select by rememberUpdatedState(onSelect)
    val travel = animateFloatAsState(
        targetValue = dragPosition ?: selection.toFloat(),
        animationSpec =
            when {
                dragPosition != null -> snap()
                isNeon || optical -> spring(dampingRatio = 0.82f, stiffness = 420f)
                else -> spring(dampingRatio = 0.68f, stiffness = 360f)
            },
        label = "navigation-glass-drop",
    )
    // Keep deformation independent of travel: release can recoil even when the
    // finger lands exactly on the destination and the position stops moving.
    val dragging = dragPosition != null
    val squash = remember(items.size) { Animatable(0f) }
    val lastSelection = remember(items.size) { intArrayOf(selection) }
    LaunchedEffect(dragging, selection) {
        val changed = lastSelection[0] != selection
        lastSelection[0] = selection
        if (dragging) {
            squash.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 540f))
        } else {
            // A tap or a very short drag also produces a visible squash.
            if (changed && squash.value < 0.45f) {
                squash.animateTo(0.90f, tween(85))
            }
            // Signed overshoot produces a vertical rebound, then settles.
            squash.animateTo(0f, spring(dampingRatio = 0.38f, stiffness = 380f))
        }
    }
    val colors = MaterialTheme.colorScheme
    val live = liquidNavigationAvailable() && optical
    val paper = LocalDualToneTheme.current?.takeIf {
        it.studio == dev.kapsula.island.core.model.StudioMaterial.PAPER_CUT
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
            .then(if (paper != null) Modifier.artPrintSurface(paper, CircleShape, false, paperLight = true)
                else Modifier.glassCapsule(colors.surfaceContainerHigh, neon = isNeon))
            .padding(4.dp).selectableGroup(),
    ) {
        val slot = maxWidth / items.size
        val slotPx = with(LocalDensity.current) { slot.toPx() }.coerceAtLeast(1f)
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
        val dragModifier = Modifier.pointerInput(items.size, slotPx, direction) {
            detectHorizontalDragGestures(
                onDragStart = { dragPosition = travel.value },
                onDragEnd = {
                    val target = (dragPosition ?: currentSelection.toFloat()).roundToInt().coerceIn(items.indices)
                    select(target)
                    dragPosition = null
                },
                onDragCancel = { dragPosition = null },
            ) { change, delta ->
                change.consume()
                dragPosition = ((dragPosition ?: currentSelection.toFloat()) + delta * direction / slotPx)
                    .coerceIn(0f, items.lastIndex.toFloat())
            }
        }
        Box(
            Modifier
                .offset { IntOffset((slot * travel.value.coerceIn(0f, items.lastIndex.toFloat())).roundToPx(), 0) }
                .width(slot)
                .height(52.dp)
                .padding(horizontal = 2.dp)
                .graphicsLayer {
                    val t = squash.value.coerceIn(-0.35f, 1.10f)
                    scaleX = 1f + 0.36f * t
                    scaleY = 1f - 0.42f * t
                    // Stretch toward the inside at the outer tabs so the
                    // parent capsule mask does not cut the glass highlight.
                    val p = travel.value.coerceIn(0f, items.lastIndex.toFloat())
                    val pivot = when {
                        items.size == 1 -> 0.5f
                        p < 0.5f -> p
                        p > items.lastIndex - 0.5f -> 1f - (items.lastIndex - p)
                        else -> 0.5f
                    }
                    transformOrigin = TransformOrigin(if (direction > 0f) pivot else 1f - pivot, 0.5f)
                }
                .then(if (paper != null) Modifier.artPrintSurface(paper, CircleShape, true)
                    else if (live) Modifier.clip(CircleShape)
                    .background(colors.primaryContainer.copy(alpha = 0.36f))
                    .border(
                        0.8.dp,
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f)),
                        ),
                        CircleShape,
                    )
                    else Modifier.glassCapsule(
                        colors.primaryContainer,
                        highlight = 0.53f,
                        neon = isNeon,
                        active = true),
                    ),
        )
        Row(dragModifier) {
            items.forEachIndexed { index, item ->
                NavBarEntry(item, index == selection, onClick = { onSelect(index) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NavBarEntry(item: NavItem, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val targetTint = if (LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.PAPER_CUT) {
        if (selected) Color(0xFFF4D397) else Color(0xFF16464B)
    } else if (isPurrTheme()) {
        if (selected) Color(0xFFFFD9AC) else Color(0xFFE3C6F5)
    } else if (isMoltenTheme()) {
        if (selected) Color(0xFFFFF3DF) else Color(0xFFDDDBDD)
    } else if (LocalKapsulaGlass.current && colors.background.luminance() < 0.45f) {
        if (selected) Color.White else Color(0xFFDCE5EA)
    } else if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
    val animated = isQuantumTheme() || LocalKapsulaGlass.current
    val tint = if (animated) {
        animateColorAsState(targetTint, tween(220), label = "quantum-nav-tint").value
    } else {
        targetTint
    }
    Column(
        modifier = modifier
            .clip(CircleShape)
            .rainContact()
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(
            item.icon, contentDescription = null, tint = tint,
            modifier = Modifier.size(LocalKapsulaDimens.current.navIconSize),
        )
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = tint,
        )
    }
}

@Composable
fun SupportFab(onClick: () -> Unit, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.size(48.dp)
            .glassCapsule(colors.primaryContainer, neon = LocalKapsulaNeon.current, active = !LocalKapsulaNeon.current)
            .quantumClickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Favorite,
            contentDescription = contentDescription ?: stringResource(R.string.core_support_project),
            tint = colors.onPrimaryContainer,
            modifier = Modifier.size(21.dp),
        )
    }
}
