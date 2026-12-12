package dev.kapsula.island.core.ui.components

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlin.math.abs
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.CoralColors
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.QuantumColors as Q

/** Лёгкая имитация стекла: блик, полупрозрачный тон и кромка без blur всего экрана. */
@Composable
internal fun Modifier.glassCapsule(
    base: Color,
    highlight: Float = 0.22f,
    neon: Boolean = false,
    active: Boolean = false,
): Modifier =
    if (LocalKapsulaGlass.current) opticalGlassSurface(base, active = active)
    else if (
        neon || LocalKapsulaCoral.current || LocalDualToneTheme.current != null) neonGlassOrb(CircleShape,
        active) else this.clip(CircleShape,
    )
        .background(
            Brush.verticalGradient(
                listOf(lerp(base, Color.White, highlight), base, lerp(base, Color.Black, GLASS_BASE_SHADOW)),
            ),
        )
        .border(1.dp, Color.White.copy(alpha = highlight), CircleShape)

private const val GLASS_BASE_SHADOW = 0.12f

@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isNeon = LocalKapsulaNeon.current
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.69f, stiffness = 420f),
        label = "glass-switch",
    )
    val fraction = progress.coerceIn(0f, 1f)
    val track = lerp(colors.surfaceContainerHighest, colors.primary, fraction)
    val localLens = rememberLiquidControlState()
    val molten = isMoltenTheme()
    val rain = isRainTheme() || molten
    val rtl = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val toggle = if (onCheckedChange != null) {
        Modifier.heightIn(min = 48.dp).toggleable(
            checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange,
        )
    } else {
        Modifier
    }
    Box(modifier.then(toggle).alpha(if (enabled) 1f else 0.48f), contentAlignment = Alignment.CenterStart) {
        if (isPurrTheme()) {
            Box(Modifier.size(width=52.dp,height=30.dp).purrSurface(CircleShape,checked,dimmed=!checked))
            Box(Modifier.align(Alignment.CenterStart).offset(x=3.dp+22.dp*fraction).size(24.dp).purrPawKnob(checked))
        } else if (LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.PAPER_CUT) {
            val theme = checkNotNull(LocalDualToneTheme.current)
            Box(Modifier.size(width = 52.dp, height = 30.dp)
                .artPrintSurface(theme, CircleShape, checked, paperLight = checked))
            Box(Modifier.align(Alignment.CenterStart).offset(x = 3.dp + 22.dp * fraction)
                .size(24.dp).artPrintSurface(theme, CircleShape, checked, paperLight = !checked))
        } else if (LocalDualToneTheme.current?.studio?.artPrint == true) {
            val theme = checkNotNull(LocalDualToneTheme.current)
            Box(Modifier.size(width = 52.dp, height = 30.dp).clip(CircleShape)
                .background(if (checked) Color(theme.primary) else Color(theme.muted).copy(alpha = .48f)))
            Box(Modifier.align(Alignment.CenterStart).offset(x = 3.dp + 22.dp * fraction)
                .size(24.dp).clip(CircleShape).background(Color(0xFFF4E1C3)))
        } else if (LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.AQUARELLE) {
            val theme = checkNotNull(LocalDualToneTheme.current)
            Box(
                Modifier.size(width = 52.dp, height = 30.dp)
                    .aquarelleSurface(theme, CircleShape, checked, dimmed = !checked),
            )
            Box(Modifier.align(Alignment.CenterStart).offset(x = 3.dp + 22.dp * fraction)
                .size(24.dp).aquarelleSurface(theme, CircleShape, true, dimmed = !checked, variant = 7))
        } else if (LocalDualToneTheme.current?.studio?.gemstone == true) {
            val theme = checkNotNull(LocalDualToneTheme.current)
            Box(Modifier.size(width = 52.dp, height = 30.dp).gemstoneSwitchTrack(theme, checked))
            Box(Modifier.align(Alignment.CenterStart).offset(x = 3.dp + 22.dp * fraction)
                .size(24.dp).gemstoneKnob(theme, checked))
        } else if (rain) {
            val theme=checkNotNull(LocalDualToneTheme.current)
            Box(Modifier.size(width=52.dp,height=30.dp).then(
                if (molten) Modifier.moltenSwitchTrack(checked)
                else Modifier.dualToneSurface(theme, CircleShape, checked),
            ))
            RainBubble(
                Modifier.align(Alignment.CenterStart).offset(x=2.dp+22.dp*fraction).size(width=28.dp,height=28.dp),
                tension={ (abs((if(checked)1f else 0f)-progress)*1.65f).coerceIn(0f,1f) },
                direction={ (if(checked)1f else -1f)*rtl },
                molten = molten,
                hot = checked,
            )
        } else if (localLens != null) {
            Box(Modifier.size(width = 52.dp, height = 30.dp)
                .clip(CircleShape).liquidControlSource(localLens)
                .background(track.copy(alpha = 0.88f)))
            LiquidControlLens(localLens) {
                Box(Modifier.align(Alignment.CenterStart).offset(x = 3.dp + 22.dp * fraction)
                    .size(24.dp).opticalGlassSurface(colors.onSurface.copy(alpha = 0.9f), active = true))
            }
        } else if (LocalDualToneTheme.current != null) {
            val theme = checkNotNull(LocalDualToneTheme.current)
            Box(Modifier.size(width = 48.dp, height = 28.dp).dualToneSurface(theme, CircleShape, checked))
            Box(Modifier.align(Alignment.CenterStart).offset(x = 4.dp + 20.dp * fraction).size(20.dp)
                .clip(CircleShape).background(lerp(colors.onSurfaceVariant, colors.tertiary, fraction))
                .abyssControlSparkles())
        } else if (LocalKapsulaCoral.current && !LocalKapsulaGlass.current) {
            val shape = CircleShape
            val rim = Brush.horizontalGradient(
                listOf(
                    lerp(CoralColors.Border, CoralColors.Coral, fraction),
                    lerp(CoralColors.Border, CoralColors.Tide, fraction),
                ),
            )
            val body = Brush.horizontalGradient(
                listOf(
                    lerp(CoralColors.Deep, CoralColors.Warm, fraction),
                    lerp(CoralColors.Surface, CoralColors.Cool, fraction),
                ),
            )
            Box(Modifier.size(width = 48.dp, height = 28.dp).clip(shape).background(body).border(1.dp, rim, shape))
            Box(Modifier.align(Alignment.CenterStart).offset(x = 4.dp + 20.dp * fraction).size(20.dp)
                .clip(shape).background(lerp(CoralColors.Muted, CoralColors.Pearl, fraction)))
        } else if (isNeon && !LocalKapsulaGlass.current) {
            val shape = CircleShape
            val rim = Brush.horizontalGradient(
                listOf(lerp(Q.Border, Q.Cyan, fraction), lerp(Q.Border, Q.Violet, fraction)),
            )
            val body = Brush.horizontalGradient(listOf(
                lerp(Q.Selected, Color(0xFF1B5269), fraction),
                lerp(Q.Selected, Color(0xFF48316D), fraction),
            ))
            Box(Modifier.size(width = 48.dp, height = 28.dp).clip(shape)
                .background(body).border(1.dp, rim, shape))
            Box(Modifier.align(Alignment.CenterStart).offset(x = 4.dp + 20.dp * fraction)
                .size(20.dp).clip(shape)
                .background(lerp(Q.Muted, Color(0xFFC9EDFF), fraction)))
        } else {
            Box(Modifier.size(width = 54.dp, height = 32.dp).glassCapsule(track, active = checked))
            Box(
                Modifier.align(Alignment.CenterStart).offset(x = 3.dp + 22.dp * fraction).size(26.dp)
                    .glassCapsule(lerp(colors.inverseSurface, Color.White, 0.76f), highlight = 0.6f, active = true),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier,
) {
    val interactions = remember { MutableInteractionSource() }
    val dragged by interactions.collectIsDraggedAsState()
    val molten = isMoltenTheme()
    val rain = isRainTheme() || molten
    val pressed by interactions.collectIsPressedAsState()
    val dragDirection=if(rain) remember { mutableFloatStateOf(0f) } else null
    // One signed spring drives squash and recoil. Negative overshoot briefly
    // stretches vertically after release instead of clamping to the resting shape.
    val thumbTension = animateFloatAsState(
        targetValue = if (dragged) 1f else if (pressed) 0.48f else 0f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 440f),
        label = "slider-squash-recoil",
    )
    val thumbSquash = Modifier.graphicsLayer {
        val t = thumbTension.value.coerceIn(-0.35f, 1.12f)
        scaleX = 1f + 0.40f * t
        scaleY = 1f - 0.38f * t
    }
    val waterDirection=if(rain) animateFloatAsState(if(dragged) (dragDirection?.floatValue ?: 0f) else 0f,
        spring(dampingRatio=.88f,stiffness=600f),label="water-direction") else null
    val rainDrag=if(dragDirection!=null) Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while(true) {
                val event=awaitPointerEvent(PointerEventPass.Initial)
                val p=event.changes.firstOrNull { it.pressed }
                if(p==null) { dragDirection.floatValue=0f;continue }
                val dx=p.position.x-p.previousPosition.x
                if(abs(dx)>1f) dragDirection.floatValue=(dx/8.dp.toPx()).coerceIn(-1f,1f)
            }
        }
    } else Modifier
    val colors = MaterialTheme.colorScheme
    val isNeon = LocalKapsulaNeon.current
    val localLens = rememberLiquidControlState()
    val pending = remember { mutableStateOf<Float?>(null) }
    val lastPreview = remember { mutableStateOf(0L) }
    val commit by rememberUpdatedState(onValueChange)
    val flush = remember {
        {
            pending.value?.let { final ->
                pending.value = null
                commit(final)
            }
            Unit
        }
    }
    DisposableEffect(Unit) { onDispose(flush) }
    Slider(
        value = pending.value ?: value,
        onValueChange = { next ->
            pending.value = next
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastPreview.value >= PREVIEW_INTERVAL_MS) {
                lastPreview.value = now
                commit(next)
            }
        },
        onValueChangeFinished = flush,
        modifier = modifier.heightIn(min = 48.dp).then(rainDrag),
        interactionSource = interactions,
        valueRange = valueRange,
        steps = steps,
        thumb = {
            if (rain) {
                RainBubble(
                    Modifier.size(width = 38.dp, height = 30.dp),
                    tension = { thumbTension.value },
                    direction = { waterDirection?.value ?: 0f },
                    molten = molten,
                )
            } else if (localLens != null) {
                LiquidControlLens(localLens) {
                    Box(Modifier.size(width = 30.dp, height = 23.dp)
                        .then(thumbSquash)
                        .opticalGlassSurface(colors.onSurface, active = true))
                }
            } else if (isPurrTheme()) {
                Box(Modifier.size(26.dp).then(thumbSquash).purrSliderThumb())
            } else if (LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.PAPER_CUT) {
                val theme = checkNotNull(LocalDualToneTheme.current)
                Box(Modifier.size(25.dp).then(thumbSquash)
                    .artPrintSurface(theme, CircleShape, true, paperLight = true))
            } else if (LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.AQUARELLE) {
                val theme = checkNotNull(LocalDualToneTheme.current)
                Box(Modifier.size(25.dp).then(thumbSquash).aquarelleSurface(theme, CircleShape, true, variant = 5))
            } else if (LocalDualToneTheme.current?.studio?.gemstone == true) {
                val theme = checkNotNull(LocalDualToneTheme.current)
                Box(Modifier.size(25.dp).then(thumbSquash).gemstoneKnob(theme, true))
            } else if (LocalDualToneTheme.current != null) {
                Box(Modifier.size(19.dp).then(thumbSquash)
                    .clip(CircleShape).background(colors.tertiary).border(1.dp, colors.primary, CircleShape)
                    .abyssControlSparkles())
            } else if (LocalKapsulaCoral.current && !LocalKapsulaGlass.current) {
                Box(Modifier.size(19.dp).then(thumbSquash)
                    .clip(CircleShape).background(CoralColors.Pearl).border(1.dp, CoralColors.Tide, CircleShape))
            } else if (isNeon && !LocalKapsulaGlass.current) {
                Box(Modifier.size(18.dp).then(thumbSquash)
                    .clip(CircleShape).background(Q.IconInk).border(1.dp, Q.Cyan, CircleShape))
            } else {
                Box(Modifier.size(width = 30.dp, height = 25.dp)
                    .then(thumbSquash)
                    .glassCapsule(lerp(colors.inverseSurface, Color.White, 0.72f), highlight = 0.65f, active = true))
            }
        },
        track = { state ->
            val span = valueRange.endInclusive - valueRange.start
            val fraction = if (span > 0f) ((state.value - valueRange.start) / span).coerceIn(0f, 1f) else 0f
            GlassSliderTrack(fraction, localLens)
        },
    )
}

/** Midnight Purr and the wet (rain, molten) tracks replace the generic glass capsule. */
@Composable
private fun SpecialSliderTrack(fraction: Float, moltenTrack: Boolean) {
    if (isPurrTheme()) {
        PurrSliderTrack(fraction)
    } else {
        WetSliderTrack(fraction, moltenTrack)
    }
}

@Composable
private fun WetSliderTrack(fraction: Float, moltenTrack: Boolean) {
    val wetFill=remember(moltenTrack) {
        Brush.horizontalGradient(if (moltenTrack) listOf(Color(0xFF9D200C), Color(0xFFFF7020), Color(0xFFFFDD83))
            else listOf(Color(0xFF4A9BA9),Color(0xFF82D9D5),Color(0xFFD5FCFF)))
    }
    val wetShine=remember { Brush.verticalGradient(listOf(Color.White.copy(alpha=.55f),Color.Transparent)) }
    val wetTrack = if (moltenTrack) Color(0xFF2B100C) else Color(0xFF071D2A)
    Canvas(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(wetTrack)) {
        val w=size.width*fraction.coerceIn(0f,1f)
        if(w>0f) {
            val left=if(layoutDirection==LayoutDirection.Ltr)0f else size.width-w
            drawRoundRect(wetFill,Offset(left,0f),Size(w,size.height),CornerRadius(size.height/2))
            drawRoundRect(wetShine,Offset(left,0f),Size(w,size.height*.55f),CornerRadius(size.height/2))
        }
        drawLine(Color(0xFF030E18).copy(alpha=.5f),Offset(0f,1.dp.toPx()),
            Offset(size.width,1.dp.toPx()),1.dp.toPx())
    }
}

@Composable
private fun GlassSliderTrack(fraction: Float, localLens: LegacyLens?) {
    val colors = MaterialTheme.colorScheme
    val isNeon = LocalKapsulaNeon.current
    val optical = LocalKapsulaGlass.current
    val coral = LocalKapsulaCoral.current
    val dualTheme = LocalDualToneTheme.current
    val dual = dualTheme != null
    if (dualTheme?.studio == dev.kapsula.island.core.model.StudioMaterial.PAPER_CUT) {
        Box(Modifier.fillMaxWidth().height(10.dp).artPrintSurface(dualTheme, CircleShape, false)) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(10.dp)
                .clip(CircleShape).background(Color(0xFF82B2A6)))
        }
        return
    }
    val moltenTrack = isMoltenTheme()
    val special = isPurrTheme() || isRainTheme() || moltenTrack
    if (special) {
        SpecialSliderTrack(fraction, moltenTrack)
        return
    }
    val fill = remember(colors.primary, colors.tertiary, isNeon, coral, dualTheme) {
        if (dualTheme != null) Brush.horizontalGradient(dualTheme.progressColors.map { Color(it) })
        else if (coral) Brush.horizontalGradient(listOf(CoralColors.Tide, CoralColors.Coral))
        else if (isNeon) Brush.horizontalGradient(listOf(Q.Cyan, Q.Violet))
        else Brush.verticalGradient(listOf(lerp(colors.primary, Color.White, 0.34f), colors.primary, colors.tertiary))
    }
    if (localLens != null) {
        // A full thumb-height source provides pixels above and below the thin track.
        // The thumb is not part of the recorded layer.
        Box(Modifier.fillMaxWidth().height(24.dp).liquidControlSource(localLens)) {
            Canvas(Modifier.fillMaxSize()) {
                val h = 6.dp.toPx()
                val y = (size.height - h) / 2f
                val radius = CornerRadius(h / 2f)
                drawRoundRect(colors.surfaceContainerHighest, Offset(0f, y), Size(size.width, h), radius)
                val width = size.width * fraction.coerceIn(0f, 1f)
                if (width > 0f) {
                    val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width
                    drawRoundRect(fill, Offset(left, y), Size(width, h), radius)
                }
            }
        }
    } else {
        Canvas(
            Modifier.fillMaxWidth().height(if (optical) 8.dp else if (isNeon || coral || dual) 6.dp else 18.dp)
                .then(if (optical) Modifier.opticalGlassSurface(colors.surfaceContainerHighest)
                    else if (dual) Modifier.clip(CircleShape).background(colors.surfaceContainerHighest)
                    else if (coral) Modifier.clip(CircleShape).background(CoralColors.Border)
                    else if (isNeon) Modifier.clip(CircleShape).background(Q.Border)
                    else Modifier.glassCapsule(colors.surfaceContainerHighest))
                .abyssControlSparkles(),
        ) {
            val width = size.width * fraction
            if (width > 0f) {
                val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width
                drawRoundRect(fill, Offset(left, 0f), Size(width, size.height), CornerRadius(size.height / 2f))
            }
        }
    }
}

private const val PREVIEW_INTERVAL_MS = 100L
