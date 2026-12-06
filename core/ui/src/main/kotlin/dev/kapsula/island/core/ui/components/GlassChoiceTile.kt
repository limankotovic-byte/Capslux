package dev.kapsula.island.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon

/** The same material as the navigation/segmented controls, with a quiet fallback
 * for standard light and dark themes. No animation loop or live blur per tile. */
@Composable
@Suppress("MagicNumber")
fun GlassChoiceTile(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed = source.collectIsPressedAsState()
    val rain = isRainTheme()
    val scale = animateFloatAsState(
        if (pressed.value) 0.94f else 1f,
        spring(dampingRatio = 0.60f, stiffness = 460f),
        label = "glass-choice-press",
    )
    val themed = LocalDualToneTheme.current != null || LocalKapsulaCoral.current ||
        LocalKapsulaNeon.current
    val glass = LocalKapsulaGlass.current
    val material = if (themed) {
        Modifier.neonGlassSurface(shape, active = selected)
    } else {
        val base = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh
        val rim = if (selected) scheme.primary.copy(alpha = 0.86f)
            else scheme.outlineVariant.copy(alpha = 0.72f)
        Modifier.clip(shape).drawWithCache {
            val fill = Brush.verticalGradient(listOf(base, scheme.surfaceContainer))
            val shine = Brush.radialGradient(
                listOf(Color.White.copy(alpha = if (selected) 0.18f else 0.09f), Color.Transparent),
                center = Offset(size.width * 0.25f, 0f),
                radius = size.maxDimension.coerceAtLeast(1f) * 0.75f,
            )
            onDrawBehind {
                drawRect(fill)
                drawRect(shine)
            }
        }.border(1.dp, rim, shape)
            .then(if (glass) Modifier.opticalGlassSurface(base, 16.dp, active = selected) else Modifier)
    }
    Box(
        modifier.graphicsLayer {
            val s = scale.value
            scaleX = if (rain) 1f + (1f - s) * 0.65f else s
            scaleY = if (rain) 1f - (1f - s) * 1.6f else s
        }.clip(shape).then(material).selectable(
            selected = selected,
            interactionSource = source,
            indication = if (rain) null else LocalIndication.current,
            role = Role.RadioButton,
            onClick = onClick,
        ),
    ) { content() }
}
