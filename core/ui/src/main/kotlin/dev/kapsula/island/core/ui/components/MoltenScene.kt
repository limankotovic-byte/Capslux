@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import android.graphics.RectF
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.render.MoltenPainter
import dev.kapsula.island.core.ui.theme.LocalSakuraClock
import dev.kapsula.island.core.ui.theme.LocalSceneMotion

private enum class MoltenTexture { BACKDROP, HERO, CARD, ACTIVE, ICON, SWITCH }

private fun MoltenTexture.painterSurface(): MoltenPainter.Surface = when (this) {
    MoltenTexture.BACKDROP -> MoltenPainter.Surface.BACKDROP
    MoltenTexture.HERO -> MoltenPainter.Surface.HERO
    MoltenTexture.ICON -> MoltenPainter.Surface.ICON
    MoltenTexture.SWITCH -> MoltenPainter.Surface.SWITCH
    else -> MoltenPainter.Surface.CARD
}
private val Basalt = Color(0xFF0B090B)
private val Ember = Color(0xFFFF7836)
private val Hot = Color(0xFFFFE19A)

@Composable
internal fun isMoltenTheme(): Boolean = LocalDualToneTheme.current?.studio == StudioMaterial.MOLTEN

@Composable
internal fun MoltenBackdrop(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Basalt)) {
        Box(Modifier.matchParentSize().moltenLayers(MoltenTexture.BACKDROP, false))
    }
}

@Composable
fun MoltenThemeHero(modifier: Modifier = Modifier, gallery: Boolean = false) {
    val shape = RoundedCornerShape(23.dp)
    Box(
        modifier.fillMaxWidth().height(152.dp).clip(shape)
            .background(Basalt)
            .border(1.dp, Brush.linearGradient(listOf(Hot, Ember, Color(0xFF69180B))), shape),
    ) {
        Box(Modifier.matchParentSize().moltenLayers(MoltenTexture.HERO, gallery))
        Column(Modifier.align(Alignment.CenterStart).padding(16.dp)) {
            Text("KAPSLUX · ATMOSPHERE COLLECTION", style = MaterialTheme.typography.labelSmall, color = Hot)
            Text("Molten Rift", style = MaterialTheme.typography.headlineMedium, color = Color(0xFFFFF1E6))
        }
    }
}

@Composable
private fun Modifier.moltenLayers(kind: MoltenTexture, gallery: Boolean): Modifier {
    val painter = remember { MoltenPainter() }
    val mode = if (gallery || kind == MoltenTexture.ICON) SceneMotion.STATIC else LocalSceneMotion.current
    val clock = if (gallery) null else LocalSakuraClock.current
    val still = drawWithCache {
        // Active cards differ only by their borders, drawn outside the texture.
        val key = if (kind == MoltenTexture.ACTIVE) MoltenTexture.CARD else kind
        val texture = staticThemeTexture(key, size, this, layoutDirection, large = kind == MoltenTexture.BACKDROP) {
            drawIntoCanvas {
                painter.drawStill(
                    it.nativeCanvas,
                    RectF(0f, 0f, size.width, size.height),
                    density,
                    255,
                    kind.painterSurface(),
                )
            }
            // Keep text legible; background stays darker than its interactive cards.
            drawRect(Basalt.copy(alpha = when (kind) {
                MoltenTexture.BACKDROP -> .64f
                MoltenTexture.HERO -> .28f
                MoltenTexture.ICON -> .04f
                MoltenTexture.SWITCH -> 0f
                else -> .08f
            }))
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }
    if (mode == SceneMotion.STATIC || clock == null) return still
    // The moving heat can invalidate its own layer without recording the rock texture again.
    return still.graphicsLayer().drawWithCache {
        val bounds = RectF(0f, 0f, size.width, size.height)
        onDrawBehind {
            drawIntoCanvas {
                painter.drawMoving(
                    it.nativeCanvas,
                    bounds,
                    density,
                    clock.value,
                    mode,
                    when (kind) {
                        MoltenTexture.BACKDROP -> 65
                        MoltenTexture.SWITCH -> 240
                        else -> 145
                    },
                    kind.painterSurface(),
                )
            }
        }
    }
}

@Composable
internal fun Modifier.moltenSurface(theme: ThemeColors, shape: Shape, accent: Boolean): Modifier {
    val kind = if (accent) MoltenTexture.ACTIVE else MoltenTexture.CARD
    val rim = Brush.linearGradient(
        listOf(Color(0xFFB9C4D8).copy(alpha = if (accent) .70f else .46f),
            Color(theme.primary).copy(alpha = if (accent) .92f else .52f),
            Color(0xFF3C2021), Color(0xFFFFA34C).copy(alpha = .76f)),
    )
    return clip(shape).moltenLayers(kind, false).moltenContact()
        .border(3.dp, Brush.verticalGradient(listOf(
            Color(0x42CAD6ED), Color(0x10191B25), Color(0x88000000), Color(0x38FF7135),
        )), shape)
        .border(if (accent) 1.5.dp else 1.05.dp, rim, shape)
}

/** The off track has no live fissures; the on track glows even in Static mode. */
@Composable
internal fun Modifier.moltenSwitchTrack(checked: Boolean): Modifier =
    if (checked) {
        clip(CircleShape).moltenLayers(MoltenTexture.SWITCH, false)
            .border(1.4.dp, Brush.linearGradient(listOf(Hot, Ember, Color(0xFFBD310C), Hot)), CircleShape)
    } else {
        clip(CircleShape).background(Brush.verticalGradient(listOf(
            Color(0xFF23242A), Color(0xFF101014), Color(0xFF08090C),
        ))).border(1.dp, Color(0xFF45434A), CircleShape)
    }

/** Independent icon material: no moving lava or bright fracture behind the glyph. */
@Composable
internal fun Modifier.moltenIconSurface(shape: Shape, accent: Boolean): Modifier =
    clip(shape).moltenLayers(MoltenTexture.ICON, true)
        .border(
            if (accent) 1.25.dp else .85.dp,
            Brush.linearGradient(listOf(Color(0xFFB8C6DF), Color(0xFF4C302C), Ember, Hot)),
            shape,
        )

/** Observe touch without consuming it: tap, drag, scroll and accessibility stay intact. */
@Composable
private fun Modifier.moltenContact(): Modifier {
    val mode = LocalSceneMotion.current
    if (mode == SceneMotion.STATIC) return this
    val pressed = remember { mutableStateOf(false) }
    val location = remember { mutableStateOf(Offset.Zero) }
    val heat = animateFloatAsState(
        targetValue = if (pressed.value) 1f else 0f,
        animationSpec = tween(if (pressed.value) 100 else 440),
        label = "molten-contact",
    )
    return pointerInput(Unit) {
        try {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.firstOrNull { it.pressed }
                    pressed.value = pointer != null
                    if (pointer != null) location.value = pointer.position
                }
            }
        } finally {
            pressed.value = false
        }
    }.drawWithCache {
        val radius = minOf(size.maxDimension * .6f, 110.dp.toPx()).coerceAtLeast(1f)
        onDrawBehind {
            val intensity = heat.value
            if (intensity > .01f) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(Ember.copy(alpha = intensity * .36f), Color.Transparent),
                        center = location.value, radius = radius,
                    ),
                    radius = radius, center = location.value,
                )
            }
        }
    }
}
