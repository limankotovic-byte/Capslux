package dev.kapsula.island.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.CubicBezier
import dev.kapsula.island.core.model.CameraPlacement
import dev.kapsula.island.core.model.WaterdropGeometry
import dev.kapsula.island.core.render.WaterdropContour
import dev.kapsula.island.core.model.IslandSettings
import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.IslandAppearance
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.MotionStyle
import dev.kapsula.island.core.model.CardMotionProfile
import dev.kapsula.island.core.model.MotionTokens
import dev.kapsula.island.core.model.nextMotion
import dev.kapsula.island.core.render.CompanionTransition
import dev.kapsula.island.core.render.IslandContent
import dev.kapsula.island.core.render.IslandGlyph
import dev.kapsula.island.core.render.IslandRenderStyle
import dev.kapsula.island.core.render.IslandRenderer
import dev.kapsula.island.core.ui.R
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaTitanium

@Composable
private fun sampleIslandContent(): IslandContent {
    val value = stringResource(R.string.core_percent_value, SAMPLE_CHARGE_PERCENT)
    return IslandContent(
        title = stringResource(R.string.core_sample_charging_title),
        subtitle = stringResource(R.string.core_sample_battery_value, value),
        value = value,
        kind = AlertCatalog.CHARGING_STARTED.kind,
    )
}

/** Второе событие для превью второй капсулы: прогресс-кольцо видно сразу. */
@Composable
private fun companionSampleContent(): IslandContent =
    IslandContent(
        title = stringResource(R.string.core_sample_volume_title),
        value = stringResource(R.string.core_percent_value, COMPANION_VOLUME_PERCENT),
        progress = 0.5f,
        glyph = IslandGlyph.VOLUME,
    )

/** Uses the overlay renderer with simulated camera geometry and sample events. */
@Composable
fun IslandPreview(
    settings: KapsulaSettings,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    content: IslandContent? = null,
    visualActive: Boolean = true,
    companionReveal: Float = 1f,
    height: androidx.compose.ui.unit.Dp =
        if (settings.style.appearance != IslandAppearance.CLASSIC) 188.dp else 148.dp,
    companionSwapped: Boolean = false,
    companionExchange: Float = 1f,
    onMotionSettled: ((Boolean) -> Unit)? = null,
) {
    val primarySample = content ?: sampleIslandContent()
    val secondarySample = companionSampleContent()
    val islandContent = if (companionSwapped) secondarySample else primarySample
    val companionContent = if (companionSwapped) primarySample else secondarySample
    val exchangeFromPrimary =
        exchangeSource(companionSwapped, companionExchange, primarySample, secondarySample)
    val exchangeFromCompanion =
        exchangeSource(companionSwapped, companionExchange, secondarySample, primarySample)
    val view = LocalView.current
    val renderer = remember(view.context.assets) { IslandRenderer(view.context.assets) }
    val notchContour = remember { WaterdropContour() }
    val notchPath = remember { android.graphics.Path() }
    val notchPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF030509.toInt() }
    }
    val cutout = view.rootWindowInsets?.displayCutout?.boundingRectTop?.takeUnless { it.isEmpty }
    val cameraFraction = cutout?.exactCenterX()?.div(view.width.coerceAtLeast(1)) ?: 0.5f
    val desiredFraction = if (settings.island.waterdrop) {
        0.5f
    } else {
        previewCameraFraction(settings.island.cameraPlacement, cameraFraction)
    }
    var shownDirection by remember { mutableStateOf(settings.island.expandDirection) }
    val cameraPosition = remember { Animatable(desiredFraction) }
    val compactReveal = remember { Animatable(1f) }
    LaunchedEffect(desiredFraction, settings.island.expandDirection) {
        val moved = kotlin.math.abs(cameraPosition.value - desiredFraction) > 0.001f
        if (moved || shownDirection != settings.island.expandDirection) {
            compactReveal.animateTo(0f, tween(140))
            shownDirection = settings.island.expandDirection
            cameraPosition.animateTo(desiredFraction, spring(dampingRatio = 0.85f, stiffness = 330f))
        }
        compactReveal.animateTo(1f, tween(260))
    }
    val runtimeColors = LocalDualToneTheme.current
    val styles =
        remember(settings.style, settings.font, runtimeColors, settings.theme.sceneMotion) {
            IslandRenderStyle.pairFromSettings(settings.style, settings.font, runtimeColors, settings.theme.sceneMotion)
        }
    val (collapsedStyle, expandedStyle) = styles
    val previewProgress = remember { Animatable(if (expanded) 1f else 0f) }
    var cycleStyle by remember { mutableStateOf(settings.animation.style.effective) }
    var lastRandom by remember { mutableStateOf<MotionStyle?>(null) }
    val settledCallback by rememberUpdatedState(onMotionSettled)
    LaunchedEffect(expanded) {
        if (expanded && previewProgress.value == 0f) {
            cycleStyle = settings.animation.nextMotion(lastRandom)
            if (settings.animation.randomMotion) lastRandom = cycleStyle
        }
        previewProgress.animateTo(if (expanded) 1f else 0f,
            previewMotionSpec(settings.animation.copy(style = cycleStyle), expanded))
        settledCallback?.invoke(expanded)
    }
    val progress = previewProgress.value

    val previewLabel = islandPreviewLabel(islandContent.title, islandContent.subtitle, islandContent.value, expanded)

    val quantum = LocalKapsulaNeon.current
    val pure = LocalKapsulaTitanium.current
    val coral = LocalKapsulaCoral.current
    val dual = LocalDualToneTheme.current
    val sakuraClock = dev.kapsula.island.core.ui.theme.LocalSakuraClock.current
    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(20.dp))
                // Превью рисуется на канве и без описания полностью невидимо для TalkBack.
                .semantics {
                    contentDescription = previewLabel
                },
    ) {
        if (dual?.studio?.livingScene == true) sakuraClock?.value
        drawPreviewBackdrop(quantum, pure, coral, dual)
        val geometry =
            previewGeometry(
                size = size,
                densityPx = density,
                settings = settings.island.copy(expandDirection = shownDirection),
                fraction = cameraPosition.value,
            )
        drawIntoCanvas { canvas ->
            renderer.render(
                canvas = canvas.nativeCanvas,
                geometry = geometry,
                progress = progress,
                contentAlpha = CardMotionProfile.contentAlpha(cycleStyle, progress, MotionTokens.PHASE_SECOND_WIDE),
                motionStyle = cycleStyle,
                pillReveal = compactReveal.value,
                content = islandContent,
                collapsedStyle = collapsedStyle,
                expandedStyle = expandedStyle,
                exchangeFrom = exchangeFromPrimary,
                exchangeProgress = companionExchange,
                companionTransition = if (settings.companion.enabled && progress == 0f && compactReveal.value >= 1f) {
                    CompanionTransition(settings.companion, companionContent, companionReveal,
                        exchangeFromCompanion, companionExchange)
                } else null,
            )
            val showCompanion = settings.companion.enabled && progress == 0f &&
                compactReveal.value >= 1f && !renderer.joinedCompanionDrawn
            if (showCompanion) {
                renderer.companion.render(
                    canvas = canvas.nativeCanvas,
                    geometry = geometry,
                    config = settings.companion,
                    content = companionContent,
                    style = collapsedStyle,
                    alpha = 255,
                    pill = renderer.currentSurfaceBounds,
                    reveal = companionReveal.coerceIn(0f, 1f),
                    exchangeFrom = exchangeFromCompanion,
                    exchangeProgress = companionExchange,
                )
            }
        }
        // Simulate the physical cutout, which is otherwise visible only on the real overlay.
        val notch = geometry.notch
        if (notch != null) drawIntoCanvas { canvas ->
            notchContour.trace(notchPath, notch, closed = true)
            canvas.nativeCanvas.drawPath(notchPath, notchPaint)
        } else drawCircle(Color(0xFF030509), geometry.cameraDiameterPx / 2f,
            Offset(geometry.capsuleCenterX.toFloat(), geometry.capsuleCenterY.toFloat()))
        // Disabled stage retains the silhouette but loses the luminous material,
        // just like the user-facing off/on comparison. This is a preview effect only.
        if (!visualActive) drawRect(Color(0xB90B0912))
    }
}

private fun exchangeSource(
    swapped: Boolean,
    progress: Float,
    primary: IslandContent,
    secondary: IslandContent,
): IslandContent? =
    if (progress < 1f) {
        if (swapped) primary else secondary
    } else {
        null
    }

/**
 * Геометрия превью: капсула по центру вверху, шириной под содержимое,
 * экран — размер превью, поэтому рендер не знает о разнице холстов.
 */
private fun previewCameraFraction(placement: CameraPlacement, systemFraction: Float): Float = when (placement) {
    CameraPlacement.LEFT -> LEFT_FRACTION
    CameraPlacement.CENTER -> CENTER_FRACTION
    CameraPlacement.RIGHT -> RIGHT_FRACTION
    CameraPlacement.AUTO -> systemFraction.coerceIn(AUTO_MIN_FRACTION, AUTO_MAX_FRACTION)
}

private fun previewGeometry(
    size: Size,
    densityPx: Float,
    settings: IslandSettings,
    fraction: Float,
): IslandGeometry {
    if (settings.waterdrop) {
        val notch = WaterdropGeometry.centered(size.width.toInt(), size.height.toInt(),
            WaterdropGeometry.DEFAULT_WIDTH_DP * densityPx, WaterdropGeometry.DEFAULT_DEPTH_DP * densityPx, 0)
        val minimumWidth = (notch.width + 2f * WaterdropGeometry.SHELL_SIDE_DP * densityPx).toInt()
        val minimumHeight = (notch.depth + WaterdropGeometry.SHELL_DEPTH_DP * densityPx).toInt()
        val width = maxOf(minimumWidth, (settings.widthDp * densityPx).toInt())
            .coerceIn(1, size.width.toInt().coerceAtLeast(1))
        val height = maxOf(minimumHeight, (settings.heightDp * densityPx).toInt())
            .coerceIn(1, size.height.toInt().coerceAtLeast(1))
        return IslandGeometry((size.width.toInt()-width)/2, 0, width, height, ExpandDirection.AUTO,
            (settings.iconInsetDp*densityPx).toInt(), size.width.toInt(), size.height.toInt(), densityPx,
            hasCameraAnchor = true, expandedAsCard = settings.expandedAsCard,
            cameraCenterX = notch.tipX.toInt(), cameraCenterY = notch.tipY.toInt(),
            cameraDiameterPx = minOf(notch.width, notch.depth).toInt(), notch = notch)
    }
    val direction = if (settings.expandDirection != ExpandDirection.AUTO) settings.expandDirection else when {
        fraction < THIRD -> ExpandDirection.RIGHT
        fraction > TWO_THIRDS -> ExpandDirection.LEFT
        else -> ExpandDirection.AUTO
    }
    val width = ((settings.widthDp.takeIf { it > 0 }?.toFloat() ?: PREVIEW_CAPSULE_WIDTH_DP) * densityPx)
        .toInt().coerceIn(1, size.width.toInt().coerceAtLeast(1))
    val height = ((settings.heightDp.takeIf { it > 0 }?.toFloat() ?: PREVIEW_CAPSULE_HEIGHT_DP) * densityPx).toInt()
    return IslandGeometry(
        capsuleLeft = (
            size.width * fraction - width / 2f).toInt().coerceIn(0,
            (size.width.toInt() - width).coerceAtLeast(0),
        ),
        capsuleTop = (PREVIEW_TOP_DP * densityPx).toInt(),
        capsuleWidth = width,
        capsuleHeight = height,
        expandDirection = direction,
        iconInsetPx = (settings.iconInsetDp * densityPx).toInt(),
        screenWidthPx = size.width.toInt(),
        screenHeightPx = size.height.toInt(),
        densityPxPerDp = densityPx,
        hasCameraAnchor = true,
        expandedAsCard = settings.expandedAsCard,
        cameraDiameterPx = (minOf(width, height) * PREVIEW_LENS_DIAMETER_FRACTION).toInt(),
    )
}

/** Preview uses the same spring constants and liquid timing as the overlay. */
private fun previewMotionSpec(
    animation: dev.kapsula.island.core.model.AnimationConfig,
    opening: Boolean,
): AnimationSpec<Float> {
    val speed = animation.speedPercent
    return when (animation.style.effective) {
        MotionStyle.SPRING -> spring(
            dampingRatio =
                (if (opening) MotionTokens.ELASTIC_OPEN_DAMPING else MotionTokens.ELASTIC_CLOSE_DAMPING)
                    .toFloat(),
            stiffness = MotionTokens.elasticStiffness(speed, opening).toFloat(),
            visibilityThreshold = 0.001f,
        )
        else -> tween(
            durationMillis = CardMotionProfile.scaledDuration(animation.style, opening, speed).toInt(),
            easing = TokenEasing(CardMotionProfile.easing(animation.style, opening)),
        )
    }
}

private class TokenEasing(
    private val bezier: CubicBezier,
) : Easing {
    override fun transform(fraction: Float): Float = bezier.transform(fraction.toDouble()).toFloat()
}

private const val PREVIEW_CAPSULE_WIDTH_DP = 28f
private const val PREVIEW_CAPSULE_HEIGHT_DP = 30f
private const val PREVIEW_TOP_DP = 14f

private const val SAMPLE_CHARGE_PERCENT = 62
private const val COMPANION_VOLUME_PERCENT = 50

private const val LEFT_FRACTION = 0.15f
private const val CENTER_FRACTION = 0.5f
private const val RIGHT_FRACTION = 0.85f

/** Настоящий вырез не прижимаем к самой кромке: остаётся место для раскрытия. */
private const val AUTO_MIN_FRACTION = 0.12f
private const val AUTO_MAX_FRACTION = 0.88f

private const val THIRD = 1f / 3f
private const val TWO_THIRDS = 2f / 3f

private const val PREVIEW_LENS_DIAMETER_FRACTION = 0.78f
