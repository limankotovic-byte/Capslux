@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import android.graphics.RectF
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.render.AquarellePainter

private data class AquarelleKey(val kind: AquarellePainter.Kind,val variant: Int)

@Composable
internal fun Modifier.aquarelleSurface(theme: ThemeColors,shape: Shape,accent: Boolean,
    dimmed: Boolean = false,variant: Int = 0): Modifier {
    val rim=Brush.linearGradient(theme.rimColors.map {
        Color(it).copy(alpha=if(dimmed).24f else if(accent).95f else .78f)
    })
    return clip(shape).drawWithCache {
        val compact=minOf(size.width,size.height)<48.dp.toPx() && size.width<80.dp.toPx()
        val kind=when {
            dimmed -> AquarellePainter.Kind.OFF
            compact && accent -> AquarellePainter.Kind.ICON
            else -> AquarellePainter.Kind.CARD
        }
        val texture=staticThemeTexture(AquarelleKey(kind,variant),size,this,layoutDirection) {
            drawIntoCanvas {
                AquarellePainter().draw(it.nativeCanvas,RectF(0f,0f,size.width,size.height),kind,255,variant)
            }
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }.border(2.2.dp,Brush.verticalGradient(listOf(Color.White.copy(alpha=if(dimmed).09f else .45f),
        Color.Transparent,Color(0x65FFE0B2))),shape)
        .border(1.dp,rim,shape)
}

fun DrawScope.drawAquarellePreview(start: Offset,shell: Size,radius: Float) {
    drawIntoCanvas {
        val c=it.nativeCanvas
        val bounds=RectF(start.x,start.y,start.x+shell.width,start.y+shell.height)
        val path=android.graphics.Path().apply {
            addRoundRect(bounds,radius,radius,android.graphics.Path.Direction.CW)
        }
        val saved=c.save()
        c.clipPath(path)
        AquarellePainter().draw(c,bounds,AquarellePainter.Kind.CAPSULE,255)
        c.restoreToCount(saved)
    }
    drawRoundRect(Brush.horizontalGradient(DualToneTheme.AQUARELLE_ATELIER.rimColors.map{Color(it)}),
        start,shell,androidx.compose.ui.geometry.CornerRadius(radius),
        style=androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
}

@Composable
fun AquarelleHero(modifier: Modifier = Modifier) {
    val theme=DualToneTheme.AQUARELLE_ATELIER
    val shape=RoundedCornerShape(25.dp)
    Box(modifier.fillMaxWidth().height(144.dp).clip(shape).drawWithCache {
        val texture=staticThemeTexture(AquarelleKey(AquarellePainter.Kind.HERO,0),size,this,layoutDirection) {
            drawIntoCanvas {
                AquarellePainter().draw(
                    it.nativeCanvas,
                    RectF(0f,0f,size.width,size.height),
                    AquarellePainter.Kind.HERO,
                    255,
                )
            }
            drawRect(Brush.horizontalGradient(listOf(Color(0xDA10182F),Color(0xB510182F),
                Color(0x0010182F)),endX=(size.width*.91f).coerceAtLeast(1f)))
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }.border(1.5.dp,Brush.linearGradient(theme.rimColors.map{Color(it)}),shape)) {
        Column(Modifier.align(Alignment.CenterStart).padding(16.dp)) {
            Text("KAPSLUX · ART HOUSE",color=Color(theme.ink),style=MaterialTheme.typography.labelSmall)
            Text(theme.displayName,color=Color(theme.ink),style=MaterialTheme.typography.titleLarge)
        }
    }
}
