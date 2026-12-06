@file:Suppress("MagicNumber")

package dev.kapsula.island.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import android.graphics.RectF
import dev.kapsula.island.core.render.RainPainter
import dev.kapsula.island.core.render.MoltenPainter
import dev.kapsula.island.core.render.AbyssPainter
import dev.kapsula.island.core.render.GemstonePainter
import dev.kapsula.island.core.render.AquarellePainter
import dev.kapsula.island.core.render.ArtPrintPainter
import dev.kapsula.island.core.render.PurrPainter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme

@Composable
internal fun Modifier.dualToneSurface(t: ThemeColors, shape: Shape, accent: Boolean): Modifier {
    t.studio?.let { return studioSurface(t, shape, accent) }
    val surface = Color(t.surface)
    val fill = if (accent) listOf(Color(t.warmSurface), Color(t.background), Color(t.coolSurface))
        else listOf(surface, lerp(surface, Color(t.background), 0.3f))
    val rim = t.rimColors.map { Color(it).copy(alpha = if (accent) 0.85f else 0.22f) }
    return clip(shape).background(Brush.linearGradient(fill))
        .border(1.dp, Brush.linearGradient(rim), shape)
}

private data class DualBackdropKey(val theme: ThemeColors, val fullScreen: Boolean)

internal fun DrawScope.drawDualToneBackdrop(t: ThemeColors) {
    val texture=staticThemeTexture(DualBackdropKey(t,false),size,this,layoutDirection) {
        if (t.studio?.gemstone == true) {
            drawRect(Color(t.background))
            drawIntoCanvas {
                GemstonePainter().drawSurface(it.nativeCanvas,RectF(0f,0f,size.width,size.height),
                    requireNotNull(t.studio),density,255,cornerRadius = 0f)
            }
        } else drawDualToneBackdropVector(t)
    }
    drawSakuraTexture(texture)
}

private fun DrawScope.drawGemstoneBackdrop(t: ThemeColors, studio: StudioMaterial) {
    drawRect(Color(t.background))
    drawIntoCanvas {
        GemstonePainter().drawBackdrop(it.nativeCanvas, RectF(0f, 0f, size.width, size.height), studio, .72f)
    }
}

private fun DrawScope.drawAbyssBackdrop(t: ThemeColors) {
    drawRect(Brush.verticalGradient(listOf(Color(t.surface), Color(t.background))))
    drawIntoCanvas {
        AbyssPainter().drawScene(
            it.nativeCanvas,
            RectF(0f, 0f, size.width, size.height),
            density,
            0L,
            dev.kapsula.island.core.model.SceneMotion.STATIC,
            100,
        )
    }
}

private fun DrawScope.drawDualToneBackdropVector(t: ThemeColors) {
    val studio = t.studio
    when (studio) {
        StudioMaterial.PURR -> {
            drawIntoCanvas {
                PurrPainter().drawBackdrop(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density,0L,
                    dev.kapsula.island.core.model.SceneMotion.STATIC)
            }
        }
        StudioMaterial.SUMI, StudioMaterial.BAUHAUS, StudioMaterial.PAPER_CUT -> {
            drawIntoCanvas {
                ArtPrintPainter().draw(it.nativeCanvas, RectF(0f, 0f, size.width, size.height),
                    requireNotNull(studio), ArtPrintPainter.Kind.BACKDROP, 255)
            }
        }
        StudioMaterial.AQUARELLE -> {
            drawIntoCanvas {
                AquarellePainter().draw(it.nativeCanvas, RectF(0f,0f,size.width,size.height),
                    AquarellePainter.Kind.BACKDROP, 255)
            }
        }
        StudioMaterial.EMERALD, StudioMaterial.AMETHYST -> drawGemstoneBackdrop(t, studio)
        StudioMaterial.ABYSS -> drawAbyssBackdrop(t)
        StudioMaterial.MOLTEN -> {
            drawIntoCanvas {
                MoltenPainter().drawStill(it.nativeCanvas, RectF(0f, 0f, size.width, size.height), density, 255)
            }
        }
        StudioMaterial.RAIN -> {
            drawIntoCanvas {
                RainPainter().drawSkyArt(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density)
            }
        }
        null -> {
            val radius = size.maxDimension.coerceAtLeast(1f)
            drawRect(Brush.verticalGradient(listOf(Color(t.surface), Color(t.background))))
            drawRect(Brush.radialGradient(listOf(Color(t.primary).copy(alpha = 0.13f), Color.Transparent),
                Offset(size.width * 0.05f, size.height * 0.75f), radius * 0.65f))
            drawRect(Brush.radialGradient(listOf(Color(t.secondary).copy(alpha = 0.18f), Color.Transparent),
                Offset(size.width * 0.92f, size.height * 0.1f), radius * 0.65f))
            t.middle?.let { color ->
                drawRect(Brush.radialGradient(listOf(Color(color).copy(alpha = 0.08f), Color.Transparent),
                    Offset(size.width * 0.55f, size.height * 0.40f), radius * 0.48f))
            }
        }
        else -> {
            drawRect(Brush.verticalGradient(listOf(Color(t.surface), Color(t.background))))
            if (studio == StudioMaterial.SAKURA) {
                drawSakuraArtwork(SakuraArtwork(size,density,.15f,size.height >= 55.dp.toPx()))
            } else drawStudioMotifVector(studio, strength = .045f)
        }
    }
}

@Composable
fun DualToneBackdrop(modifier: Modifier = Modifier) {
    val theme = LocalDualToneTheme.current ?: return
    when (theme.studio) {
        StudioMaterial.SAKURA -> SakuraBackdrop(modifier)
        StudioMaterial.RAIN -> RainBackdrop(modifier)
        StudioMaterial.MOLTEN -> MoltenBackdrop(modifier)
        StudioMaterial.ABYSS -> AbyssBackdrop(modifier)
        StudioMaterial.PURR -> PurrBackdrop(modifier)
        StudioMaterial.WINTER -> WinterBackdrop(modifier)
        else -> Box(modifier.fillMaxSize().drawWithCache {
            val texture=staticThemeTexture(DualBackdropKey(theme,true),size,this,layoutDirection,large=true) {
                drawDualToneBackdropVector(theme)
            }
            onDrawBehind { drawSakuraTexture(texture) }
        })
    }
}
