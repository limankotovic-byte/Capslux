package dev.kapsula.island.feature.island

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import dev.kapsula.island.core.ui.components.GlassChoiceTile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloEffect
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.WaterdropGeometry
import dev.kapsula.island.core.render.WaterdropContour
import dev.kapsula.island.core.render.HaloPainter
import dev.kapsula.island.core.render.HaloRingStyle
import dev.kapsula.island.core.render.HaloVisual
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral

/** Inline samples from the actual painter. Only the selected sample animates continuously. */
@Composable
internal fun HaloEffectGallery(
    halo: HaloConfig,
    accent: Int,
    labels: List<String>,
    effects: List<HaloEffect>,
    selected: Int,
    onSelect: (Int) -> Unit,
    waterdrop: Boolean = false,
) {
    val selectedEffect = effects.getOrNull(selected)
    val phase = if (halo.enabled && selectedEffect?.animates == true) {
        rememberInfiniteTransition(label = "halo-gallery").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(selectedEffect.periodMillis, easing = LinearEasing)),
            label = "halo-gallery-phase",
        )
    } else null
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.indices.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { index ->
                    val active = index == selected
                    GlassChoiceTile(selected = active, onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            HaloEffectSample(halo, accent, effects[index], phase.takeIf { active }, waterdrop)
                            Text(labels[index], style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center, minLines = 2, maxLines = 2)
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun HaloEffectSample(
    halo: HaloConfig, accent: Int, effect: HaloEffect, phase: State<Float>?, waterdrop: Boolean,
) {
    val painter = remember { HaloPainter() }
    val notchContour = remember { WaterdropContour() }
    val notchPath = remember { android.graphics.Path() }
    val notchPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF080B13.toInt() }
    }
    val dual = LocalDualToneTheme.current
    val coral = LocalKapsulaCoral.current
    val spectrum = remember(dual) { dual?.rimColors.orEmpty().map { it.toInt() } }
    // Scale only the sample geometry so unusually large calibrated rings don't clip the tile.
    val demoConfig = remember(halo, effect) {
        halo.copy(radiusDp = 0f, gapDp = 0f, fitCameraContour = true, effect = effect.copy(
            thicknessDp = effect.thicknessDp.coerceIn(1f, 3f),
            glowRadiusDp = effect.glowRadiusDp.coerceIn(0f, 6f),
        ))
    }
    Canvas(Modifier.fillMaxWidth().height(44.dp)) {
        val hole = 22.dp.toPx().toInt()
        val notch = if (waterdrop) WaterdropGeometry.centered(size.width.toInt(), size.height.toInt(),
            26.dp.toPx(), 15.dp.toPx(), 0) else null
        val geometry = IslandGeometry(
            capsuleLeft = (center.x - hole / 2f).toInt(),
            capsuleTop = (center.y - hole / 2f).toInt(),
            capsuleWidth = hole,
            capsuleHeight = hole,
            expandDirection = ExpandDirection.RIGHT,
            iconInsetPx = 0,
            screenWidthPx = size.width.toInt(),
            screenHeightPx = size.height.toInt(),
            densityPxPerDp = density,
            hasCameraAnchor = true,
            cameraCenterX = center.x.toInt(),
            cameraCenterY = center.y.toInt(),
            cameraDiameterPx = hole,
            notch = notch,
        )
        if (notch == null) drawCircle(Color(0xFF080B13), hole / 2f, center)
        else drawIntoCanvas { target ->
            notchContour.trace(notchPath, notch, closed = true)
            target.nativeCanvas.drawPath(notchPath, notchPaint)
        }
        val visual = HaloVisual.of(
            geometry, demoConfig, 0.72f, phase?.value ?: 0.28f,
            style = HaloRingStyle(
                themeAccent = dual?.primary?.toInt() ?: accent,
                themeSecondary = dual?.secondary?.toInt(),
                themeSpectrum = spectrum,
                coralTide = coral,
                studio = dual?.studio,
                animateWave = true,
                segmentCount = 3,
            ),
        )
        drawIntoCanvas { painter.draw(it.nativeCanvas, visual) }
    }
}
