package dev.kapsula.island.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.QuantumColors
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.LocalKapsulaPureGlass
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.CoralColors

/** Shared home-screen brand mark with the active theme's material and rim colors. */
@Composable
fun NeonBrandHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    val quantum = LocalKapsulaNeon.current
    val coral = LocalKapsulaCoral.current
    val pure = LocalKapsulaPureGlass.current
    val glass = LocalKapsulaGlass.current
    val colors = MaterialTheme.colorScheme
    val theme = LocalDualToneTheme.current
    val showBadge = quantum || coral || pure
    val rim = when {
        theme != null -> theme.rimColors.map { Color(it) }
        pure -> listOf(Color.White, Color(0xFF9FB5C2), Color(0xFFDCEAF1))
        coral -> listOf(CoralColors.Coral, CoralColors.Pearl, CoralColors.Tide)
        quantum -> listOf(QuantumColors.Cyan, QuantumColors.RimMiddle, QuantumColors.Violet)
        else -> listOf(colors.primary, colors.secondary, colors.tertiary)
    }
    val shape = RoundedCornerShape(16.dp)
    val markSurface = when {
        glass -> Modifier.opticalGlassSurface(colors.surfaceContainerHighest, 16.dp, active = true)
        theme != null || quantum || coral -> Modifier.neonGlassSurface(shape, active = true)
        else -> Modifier.background(colors.surfaceContainerHigh, shape)
            .border(1.dp, Brush.linearGradient(rim), shape)
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(
            horizontal = LocalKapsulaDimens.current.pageMargin,
            vertical = if (showBadge) 18.dp else 20.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(46.dp).then(markSurface),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(28.dp).graphicsLayer { rotationZ = -12f }) {
                drawRoundRect(
                    brush = Brush.linearGradient(rim),
                    cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
                    style = Stroke(width = 3.2.dp.toPx()),
                )
            }
        }
        if (showBadge) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = if (quantum) Color(0xFFF5F9FF) else colors.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = (if (glass) Modifier.opticalGlassSurface(colors.surfaceContainerHigh)
                    else Modifier.neonGlassOrb(RoundedCornerShape(50)))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (pure) "GLASS" else if (coral) "CORAL TIDE" else "QUANTUM",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (quantum) QuantumColors.Muted else colors.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            ScreenTitle(title = title, modifier = Modifier.weight(1f))
        }
    }
}
