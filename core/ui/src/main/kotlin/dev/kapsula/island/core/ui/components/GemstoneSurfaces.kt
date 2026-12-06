@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.Outline
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import dev.kapsula.island.core.model.DualToneTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.render.GemstonePainter

private data class GemTexture(val material: StudioMaterial, val accent: Boolean, val dimmed: Boolean, val radius: Float)

@Composable
internal fun Modifier.gemstoneSurface(theme: ThemeColors, shape: Shape, accent: Boolean,
    dimmed: Boolean = false): Modifier {
    val material = requireNotNull(theme.studio)
    val rim = Brush.linearGradient(listOf(Color(material.swatches[2]),Color(material.swatches[1]),
        Color(material.swatches[0]),Color(material.swatches[3])).map {
        it.copy(alpha = if (dimmed) .22f else if (accent) .95f else .70f)
    })
    return clip(shape).drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val radius = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
        val texture = staticThemeTexture(GemTexture(material, accent, dimmed, radius), size, this, layoutDirection) {
            drawIntoCanvas {
                GemstonePainter().drawSurface(it.nativeCanvas, RectF(0f,0f,size.width,size.height),
                    material,density,255,accent,dimmed = dimmed, cornerRadius = radius)
            }
            if (dimmed) drawRect(Color(0xB8000000))
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }.border(if (accent) 1.dp else .75.dp, rim, shape)
}

@Composable
internal fun Modifier.gemstoneSwitchTrack(theme: ThemeColors, checked: Boolean): Modifier =
    if (checked) gemstoneSurface(theme, CircleShape, true)
    else clip(CircleShape).background(Color(theme.background))
        .border(1.dp, Color(theme.secondary).copy(alpha = .28f), CircleShape)

private data class GemKnobTexture(val material: StudioMaterial,val checked: Boolean)

@Composable
internal fun Modifier.gemstoneKnob(theme: ThemeColors,checked: Boolean): Modifier {
    val material = requireNotNull(theme.studio)
    return clip(CircleShape).drawWithCache {
        val texture = staticThemeTexture(GemKnobTexture(material,checked),size,this,layoutDirection) {
            drawIntoCanvas {
                GemstonePainter().drawKnob(it.nativeCanvas,RectF(0f,0f,size.width,size.height),material,checked)
            }
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }.border(1.dp,Color(material.swatches[2]).copy(alpha = if(checked) .92f else .26f),CircleShape)
}

/** Gallery uses the same material as real cards and the external capsule. */
fun DrawScope.drawGemstonePreview(material: StudioMaterial, start: Offset, shell: Size, radius: Float) {
    drawIntoCanvas {
        val c = it.nativeCanvas
        val bounds = RectF(start.x,start.y,start.x+shell.width,start.y+shell.height)
        val path = android.graphics.Path().apply {
            addRoundRect(bounds, radius, radius, android.graphics.Path.Direction.CW)
        }
        val saved = c.save()
        c.clipPath(path)
        GemstonePainter().drawSurface(c,bounds,material,density,255,true,cornerRadius = radius)
        c.restoreToCount(saved)
    }
}

private data class GemHeroTexture(val material: StudioMaterial)

@Composable
fun GemstoneHero(theme: DualToneTheme, modifier: Modifier = Modifier) {
    val material = requireNotNull(theme.studio)
    val shape = RoundedCornerShape(23.dp)
    Box(modifier.fillMaxWidth().height(144.dp).clip(shape).drawWithCache {
        val texture = staticThemeTexture(GemHeroTexture(material),size,this,layoutDirection) {
            drawIntoCanvas {
                GemstonePainter().drawHero(it.nativeCanvas,RectF(0f,0f,size.width,size.height),material,density)
            }
            drawRect(Brush.horizontalGradient(listOf(Color(theme.background).copy(alpha = .93f),
                Color(theme.background).copy(alpha = .80f), Color.Transparent),
                endX = (size.width * .76f).coerceAtLeast(1f)))
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }.border(1.dp, Brush.linearGradient(theme.rimColors.map { Color(it) }),shape)) {
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.64f).padding(14.dp)) {
            Text("KAPSLUX · PREMIUM", color = Color(theme.ink), style = MaterialTheme.typography.labelSmall)
            Text(theme.displayName, color = Color(theme.ink), style = MaterialTheme.typography.titleLarge)
        }
    }
}
