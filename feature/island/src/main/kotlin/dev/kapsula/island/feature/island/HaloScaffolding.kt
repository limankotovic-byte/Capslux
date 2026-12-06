package dev.kapsula.island.feature.island

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.CoralColors
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.components.opticalGlassSurface
import dev.kapsula.island.core.ui.theme.QuantumColors

/**
 * Общая обвязка экранов Halo, Flow и Position: панель и раскрывающаяся секция.
 * Живёт отдельно от конкретных экранов, потому что её используют все они.
 */
@Composable
internal fun HaloPanel(title: String? = null, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().then(
            if (
                LocalKapsulaGlass.current) Modifier.opticalGlassSurface(MaterialTheme.colorScheme.surfaceContainerLow,
                20.dp,
            )
            else Modifier,
        ),
        color = if (LocalKapsulaGlass.current) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        border = if (LocalKapsulaGlass.current) null else haloCardBorder(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (title != null) {
                Text(
                    text = title,
                    modifier = Modifier.padding(bottom = 10.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            content()
        }
    }
}

/** One setting family at a time: a compact header unfolds into real controls. */
@Composable
internal fun HaloAccordion(
    title: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val glass = LocalKapsulaGlass.current
    val surfaceModifier = if (glass) {
        Modifier.opticalGlassSurface(MaterialTheme.colorScheme.surfaceContainerLow, 20.dp)
    } else {
        Modifier
    }
    Surface(
        modifier = Modifier.fillMaxWidth().animateContentSize(animationSpec = spring(dampingRatio = 0.84f))
            .then(surfaceModifier),
        color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        border = if (glass) null else haloCardBorder(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (expanded) "⌃" else "⌄",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = spring()) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring()) + fadeOut(),
            ) {
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) { content() }
            }
        }
    }
}

/** Quiet neon-glass rim: dimensional hierarchy without noisy outlines. */
@Composable
private fun haloCardBorder(): BorderStroke {
    val scheme = MaterialTheme.colorScheme
    return when {
        LocalKapsulaCoral.current -> BorderStroke(1.dp, CoralColors.Border)
        LocalKapsulaNeon.current -> BorderStroke(1.dp, QuantumColors.Border)
        // Тема без собственной палитры: тихая кромка из токенов Material.
        else -> BorderStroke(
            0.8.dp,
            Brush.linearGradient(
                listOf(
                    scheme.primary.copy(alpha = 0.32f),
                    scheme.outlineVariant.copy(alpha = 0.08f),
                    scheme.primary.copy(alpha = 0.17f),
                ),
            ),
        )
    }
}
