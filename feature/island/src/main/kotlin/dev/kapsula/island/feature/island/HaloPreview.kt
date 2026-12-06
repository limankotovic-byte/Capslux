package dev.kapsula.island.feature.island

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloFusionTransition
import dev.kapsula.island.core.model.HaloOrbitHandoff
import dev.kapsula.island.core.model.HaloCoordinatedTransition
import dev.kapsula.island.core.model.HaloUnknownProgress
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.WaterdropGeometry
import dev.kapsula.island.core.render.WaterdropContour
import dev.kapsula.island.core.render.WaterdropHaloPainter
import dev.kapsula.island.core.render.HaloPainter
import dev.kapsula.island.core.render.HaloOrbitClip
import dev.kapsula.island.core.render.HaloLiquidMorphPainter
import dev.kapsula.island.core.render.HaloTransitionPainter
import dev.kapsula.island.core.render.HaloMorphPainter
import dev.kapsula.island.core.render.HaloRingStyle
import dev.kapsula.island.core.model.HaloMusicRing
import dev.kapsula.island.core.render.HaloSpectrumPainter
import dev.kapsula.island.core.render.HaloVisual
import dev.kapsula.island.core.ui.components.previewStageBackground
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import kotlin.math.roundToInt

/** Демо использует тот же рендерер, что и кольцо поверх приложений. */
@Composable
internal fun HaloPreview(
    halo: HaloConfig,
    progress: Float?,
    themeAccent: Int,
    ringOpacity: Float = 1f,
    showMusicSpectrum: Boolean = false,
    morphAmount: Float? = null,
    orbitReveal: Float? = null,
    waterdrop: Boolean = false,
) {
    val showRing = halo.enabled && (progress != null || halo.unknownProgress == HaloUnknownProgress.WAVE)
    val status = when {
        !halo.enabled -> stringResource(R.string.island_halo_preview_disabled)
        showMusicSpectrum && halo.flow.musicRing == HaloMusicRing.LIVE_RING ->
            stringResource(R.string.halo_music_ring_live)
        progress != null -> stringResource(R.string.island_halo_percent, (progress * 100f).roundToInt())
        halo.unknownProgress == HaloUnknownProgress.HIDDEN -> stringResource(R.string.island_halo_unknown_hidden)
        halo.unknownProgress == HaloUnknownProgress.PILL_ONLY -> stringResource(R.string.island_halo_unknown_pill)
        else -> stringResource(R.string.island_halo_demo_unknown)
    }
    Column(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).previewStageBackground(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HaloPreviewCanvas(
            halo, progress, themeAccent, showRing, ringOpacity, showMusicSpectrum,
            morphAmount, orbitReveal, waterdrop,
        )
        Text(
            text = status,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
        )
    }
}

@Composable
internal fun HaloPreviewCanvas(
    halo: HaloConfig,
    progress: Float?,
    themeAccent: Int,
    showRing: Boolean,
    ringOpacity: Float,
    showMusicSpectrum: Boolean,
    morphAmount: Float?,
    orbitReveal: Float?,
    waterdrop: Boolean,
    canvasHeight: Dp = 188.dp,
    demoPhase: Float? = null,
    noticeDots: List<Int> = emptyList(),
    showDemoActivities: Boolean = true,
) {
    val coral = LocalKapsulaCoral.current
    val dualTheme = LocalDualToneTheme.current
    val dualSecondary = dualTheme?.secondary?.toInt()
    val spectrum = remember(dualTheme) { dualTheme?.rimColors.orEmpty().map { it.toInt() } }
    val painter = remember { HaloPainter() }
    val morph = remember { HaloMorphPainter() }
    val orbitClip = remember { HaloOrbitClip() }
    val liquidPainter = remember { HaloLiquidMorphPainter() }
    val transitionPainter = remember { HaloTransitionPainter() }
    val notchPainter = remember { WaterdropHaloPainter() }
    val notchContour = remember { WaterdropContour() }
    val notchPath = remember { android.graphics.Path() }
    val shellPath = remember { android.graphics.Path() }
    val bodyPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF101628.toInt() }
    }
    val bounds = remember { android.graphics.RectF() }
    val spectrumPainter = remember { HaloSpectrumPainter() }
    val effect = halo.effect
    val needsPhase = progress == null || effect.animates || showMusicSpectrum
    val animatePhase = showRing && needsPhase
    val phase = if (demoPhase != null) {
        rememberUpdatedState(demoPhase)
    } else if (animatePhase) {
        rememberInfiniteTransition(label = "halo-preview").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(if (showMusicSpectrum) 1800 else effect.periodMillis, easing = LinearEasing),
            ),
            label = "halo-phase",
        )
    } else {
        null
    }
    val spotlight = remember(themeAccent) {
        Brush.radialGradient(listOf(Color(themeAccent).copy(alpha = 0.16f), Color.Transparent))
    }
    Canvas(Modifier.fillMaxWidth().height(canvasHeight)) {
        val center = this.center
        drawRect(spotlight)
        val hole = 26.dp.toPx()
        if (waterdrop) {
            val notch = WaterdropGeometry.centered(
                size.width.toInt(), size.height.toInt(), 36.dp.toPx(), 22.dp.toPx(), 0,
            )
            val width = notch.width + 12.dp.toPx()
            val height = notch.depth + 6.dp.toPx()
            val geometry = IslandGeometry((notch.edgeX-width/2f).toInt(), 0, width.toInt(), height.toInt(),
                ExpandDirection.AUTO, 0, size.width.toInt(), size.height.toInt(), density,
                hasCameraAnchor = true, cameraCenterX = notch.tipX.toInt(),
                cameraCenterY = notch.tipY.toInt(), notch = notch)
            val visual = HaloVisual.of(geometry, halo, progress, phase?.value ?: 0f,
                style = HaloRingStyle(themeAccent = dualTheme?.primary?.toInt() ?: themeAccent,
                    themeSecondary = dualSecondary, themeSpectrum = spectrum, animateWave = phase != null,
                    opacity = ringOpacity)).copy(noticeDots = noticeDots)
            drawIntoCanvas { target ->
                val native = target.nativeCanvas
                val reveal = orbitReveal?.coerceIn(0f, 1f) ?: 0f
                val liquid = halo.resolvedTransition == HaloCoordinatedTransition.LIQUID_MORPH && reveal > 0f
                val visible = if (halo.resolvedTransition == HaloCoordinatedTransition.LEGACY)
                    dev.kapsula.island.core.model.WaterdropMotion.classicVisibility(reveal, 0f)
                    else HaloOrbitHandoff.visibleFraction(reveal, 0f)
                if (showRing && !liquid) notchPainter.draw(native, visual, visible,
                    if (showMusicSpectrum) phase?.value else null, halo.flow.spectrumStyle)
                if (reveal > 0f) {
                    val half = (width + (size.width * 0.78f - width).coerceAtLeast(0f)*reveal)/2f
                    bounds.set(notch.edgeX-half, 0f, notch.edgeX+half, height)
                    notchContour.shell(shellPath, bounds, height/2f, notch)
                    if (showRing) {
                        notchPainter.drawTransition(
                            native, visual, halo.resolvedTransition, reveal, bounds.centerX(), bounds.centerY(),
                        )
                    }
                    bodyPaint.color = 0xFF101628.toInt()
                    native.drawPath(shellPath, bodyPaint)
                    if (liquid && showRing) notchPainter.drawLiquid(native, visual, bounds, height/2f, reveal)
                    else {
                    bodyPaint.style = android.graphics.Paint.Style.STROKE
                    bodyPaint.strokeWidth = 1.dp.toPx()
                    bodyPaint.color = visual.primaryColor
                    native.drawPath(shellPath, bodyPaint)
                    bodyPaint.style = android.graphics.Paint.Style.FILL
                    }
                }
                notchContour.trace(notchPath, notch, closed = true)
                bodyPaint.color = 0xFF080B13.toInt()
                native.drawPath(notchPath, bodyPaint)
                bodyPaint.color = 0xFF101628.toInt()
            }
            return@Canvas
        }
        drawCircle(LensRim, hole / 2, center)
        drawCircle(LensBody, hole * 0.42f, center)
        drawCircle(LensGlass, hole * 0.27f, center, style = Stroke(1.dp.toPx()))
        drawCircle(LensGlint, hole * 0.09f, center - Offset(hole * 0.08f, hole * 0.08f))
        if (showRing) {
            val geometry = IslandGeometry(
                capsuleLeft = (center.x - hole / 2).toInt(),
                capsuleTop = (center.y - hole / 2).toInt(),
                capsuleWidth = hole.toInt(),
                capsuleHeight = hole.toInt(),
                expandDirection = ExpandDirection.RIGHT,
                iconInsetPx = 0,
                screenWidthPx = size.width.toInt(),
                screenHeightPx = size.height.toInt(),
                densityPxPerDp = density,
                hasCameraAnchor = true,
                cameraCenterX = center.x.toInt(),
                cameraCenterY = center.y.toInt(),
                cameraDiameterPx = hole.toInt(),
            )
            val phaseValue = phase?.value ?: 0f
            val visual = HaloVisual.of(
                geometry = geometry,
                config = halo,
                progress = progress,
                phase = phaseValue,
                style = HaloRingStyle(
                    themeAccent = dualTheme?.primary?.toInt() ?: themeAccent,
                    themeSecondary = dualSecondary,
                    themeSpectrum = spectrum,
                    studio = dualTheme?.studio,
                    coralTide = coral,
                    segmentCount = 3,
                    animateWave = phase != null,
                    opacity = ringOpacity,
                ),
            )
            val demo = visual.copy(
                activityColors = if (halo.multiActivity && showDemoActivities)
                    listOf(0xFF35DFFF.toInt(), 0xFFBD64FF.toInt(), 0xFF30D981.toInt()) else emptyList(),
                noticeDots = noticeDots,
            )
            drawIntoCanvas {
                val amount = morphAmount
                if (orbitReveal != null) {
                    val reveal = orbitReveal.coerceIn(0f, 1f)
                    val fraction = HaloOrbitHandoff.visibleFraction(reveal, 0f)
                    val native = it.nativeCanvas
                    val liquid = halo.resolvedTransition == HaloCoordinatedTransition.LIQUID_MORPH
                    if (fraction > 0f && (!liquid || reveal == 0f)) {
                        val save = native.save()
                        orbitClip.apply(native, demo, fraction)
                        painter.draw(native, orbitClip.fade(demo, fraction))
                        native.restoreToCount(save)
                    }
                    if (reveal > 0f) {
                        val radius = visual.radiusPx.coerceAtLeast(hole / 2f)
                        val width = radius * 2f + (size.width * 0.74f - radius * 2f) * reveal
                        bounds.set(center.x - width / 2f, center.y - radius, center.x + width / 2f, center.y + radius)
                        transitionPainter.draw(
                            native, demo, halo.resolvedTransition, reveal, bounds.centerX(), bounds.centerY(),
                        )
                        val fill = bodyPaint.color
                        bodyPaint.color = 0xFF101628.toInt()
                        bodyPaint.alpha = (reveal * 255f).toInt()
                        native.drawRoundRect(bounds, radius, radius, bodyPaint)
                        if (liquid) liquidPainter.draw(native, visual, bounds, radius, reveal)
                        else {
                            bodyPaint.style = android.graphics.Paint.Style.STROKE
                            bodyPaint.strokeWidth = 1.dp.toPx()
                            bodyPaint.color = visual.primaryColor
                            bodyPaint.alpha = (reveal * 220f).toInt()
                            native.drawRoundRect(bounds, radius, radius, bodyPaint)
                            bodyPaint.style = android.graphics.Paint.Style.FILL
                        }
                        bodyPaint.color = fill
                        native.drawCircle(center.x, center.y, hole * 0.42f, bodyPaint)
                    }
                } else if (amount != null && amount < 0.999f) {
                    val width = visual.radiusPx * 2f + (
                        size.width * 0.74f - visual.radiusPx * 2f) * (1f - amount).coerceIn(0f,
                        1.08f,
                    )
                    val radius = visual.radiusPx.coerceAtLeast(hole / 2f)
                    bounds.set(center.x - width / 2f, center.y - radius, center.x + width / 2f, center.y + radius)
                    it.nativeCanvas.drawRoundRect(bounds, radius, radius, bodyPaint)
                    val transition = halo.flow.fusionTransition
                    val softFade = transition == HaloFusionTransition.MINIMAL_FADE ||
                        transition == HaloFusionTransition.LIGHT_FLOW
                    if (softFade) {
                        painter.draw(it.nativeCanvas, visual.copy(arcAlpha = visual.arcAlpha * amount.coerceIn(0f, 1f)))
                    } else morph.draw(it.nativeCanvas, visual, bounds, radius, null, painter, neonOutline = true)
                    // Camera remains visible after painting the simulated capsule.
                    it.nativeCanvas.drawCircle(center.x, center.y, hole * 0.42f, bodyPaint)
                } else painter.draw(it.nativeCanvas, demo)
                if (showMusicSpectrum && orbitReveal == null) {
                    spectrumPainter.draw(
                        it.nativeCanvas, visual, phaseValue, style = halo.flow.spectrumStyle,
                    )
                }
            }
        }
    }
}

/** One repeating demonstration; the runtime and preview share the mask and ownership math. */
@Composable
internal fun HaloOrbitPreview(halo: HaloConfig, accent: Int, waterdrop: Boolean = false) {
    val reveal = rememberInfiniteTransition(label = "orbit-preview").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2_600
                0f at 0
                0f at 500
                1f at 1_050
                1f at 1_600
                0f at 2_150
                0f at 2_600
            },
        ),
        label = "orbit-reveal",
    )
    HaloPreview(halo, 0.68f, accent, orbitReveal = reveal.value, waterdrop = waterdrop)
}

private val LensRim = Color(0xFF30354C)
private val LensBody = Color(0xFF080B13)
private val LensGlass = Color(0xFF242C42)
private val LensGlint = Color(0xFF535F91)
