package dev.kapsula.island.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.R
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.isQuantumTheme

/** Continuous magnetic curve: gentle attraction near each tab, no jumps at midpoints. */
@Suppress("MagicNumber")
internal fun magneticTabPosition(position: Float): Float =
    position - .11f * sin(position * (2f * PI.toFloat()))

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
    // One interruptible position animation. Drag targets track the finger directly;
    // taps never restart a separate deformation timeline.
    val dragging = dragPosition != null
    val travel = animateFloatAsState(
        targetValue = dragPosition?.let(::magneticTabPosition) ?: selection.toFloat(),
        animationSpec = if (dragging) snap() else spring(dampingRatio = 1f, stiffness = 850f),
        label = "navigation-travel",
    )
    val squash = animateFloatAsState(
        targetValue = if (dragging) .045f else 0f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 600f),
        label = "navigation-drag-compliance",
    )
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
                onDragStart = { dragPosition = travel.value.coerceIn(0f, items.lastIndex.toFloat()) },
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
                .width(slot)
                .height(52.dp)
                .padding(horizontal = 2.dp)
                .graphicsLayer {
                    translationX = slotPx * travel.value.coerceIn(0f, items.lastIndex.toFloat()) * direction
                    scaleX = 1f - squash.value
                    scaleY = 1f - squash.value * .55f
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
    val focus = remember(colors.primary, colors.secondary) {
        TactileIndication(colors.primary, colors.secondary, null, pressEnabled = false)
    }
    Column(
        modifier = modifier
            .clip(CircleShape)
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = focus,
                role = Role.Tab,
                onClick = onClick,
            )
            .heightIn(min = 52.dp)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(
            item.icon, contentDescription = null, tint = targetTint,
            modifier = Modifier.size(LocalKapsulaDimens.current.navIconSize),
        )
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = targetTint,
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
