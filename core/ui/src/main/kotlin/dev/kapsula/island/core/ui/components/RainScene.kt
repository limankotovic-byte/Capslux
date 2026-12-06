@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.render.RainPainter
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalSakuraClock
import dev.kapsula.island.core.ui.theme.LocalSceneMotion

private enum class RainTexture { BACKDROP, HERO, GLASS, ACTIVE }
private val Night=Color(0xFF06131D)
private val Mist=Color(0xFFE5F5FA)
private val Mint=Color(0xFFB9F8EF)
@Composable internal fun isRainTheme():Boolean=LocalDualToneTheme.current?.studio==StudioMaterial.RAIN

@Composable
internal fun RainBackdrop(modifier:Modifier=Modifier) {
    RainScene(modifier.fillMaxSize(),RainTexture.BACKDROP,false)
}
@Composable
private fun RainScene(modifier:Modifier,kind:RainTexture,gallery:Boolean) {
    val painter=remember { RainPainter() }
    val clock=if(gallery)null else LocalSakuraClock.current
    val mode=if(gallery)SceneMotion.STATIC else LocalSceneMotion.current
    Box(modifier.background(Night)) {
        Box(Modifier.matchParentSize().drawWithCache {
            val image=staticThemeTexture(kind,size,this,layoutDirection,large=kind==RainTexture.BACKDROP) {
                drawIntoCanvas { painter.drawSkyArt(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density) }
            }
            onDrawBehind { drawSakuraTexture(image) }
        })
        if(mode!=SceneMotion.STATIC && clock!=null) {
            Box(Modifier.matchParentSize().drawWithCache {
                val bounds=RectF(0f,0f,size.width,size.height)
                onDrawBehind {
                    drawIntoCanvas {
                        val time=clock.value
                        painter.drawStorm(it.nativeCanvas,bounds,density,time,mode)
                        painter.drawMoving(it.nativeCanvas,bounds,density,time,mode,230,true)
                    }
                }
            })
        }
    }
}
@Composable
fun RainThemeHero(modifier:Modifier=Modifier,gallery:Boolean=false) {
    val shape=RoundedCornerShape(23.dp)
    Box(modifier.fillMaxWidth().height(152.dp).clip(shape).background(Night)
        .border(1.dp,Brush.linearGradient(listOf(Mint.copy(alpha=.8f),Color(0xFF315866),Color(0xFF82D9D5))),shape)) {
        RainScene(Modifier.matchParentSize(),RainTexture.HERO,gallery)
        Column(Modifier.align(Alignment.CenterStart).padding(16.dp)) {
            Text("KAPSLUX · ATMOSPHERE COLLECTION",style=MaterialTheme.typography.labelSmall,color=Mint)
            Text("Rain Veil",style=MaterialTheme.typography.headlineMedium,color=Mist)
        }
    }
}
@Composable
internal fun Modifier.rainGlassSurface(theme:ThemeColors,shape:Shape,accent:Boolean):Modifier {
    val painter=remember { RainPainter() }
    val mode=LocalSceneMotion.current
    val clock=LocalSakuraClock.current
    val rim=listOf(Color(0xFFE6FFFF).copy(alpha=if(accent).80f else .46f),
        Color(theme.secondary).copy(alpha=.32f),Color(theme.primary).copy(alpha=if(accent).68f else .40f))
    val still=clip(shape).drawWithCache {
        val texture=staticThemeTexture(if(accent)RainTexture.ACTIVE else RainTexture.GLASS,size,this,layoutDirection) {
            val body=if(accent)listOf(Color(0xE62B5864),Color(0xF2102F3B),Color(0xEE102532))
                else listOf(Color(0xDD1D3B49),Color(0xEE0A202C),Color(0xE60D202E))
            drawRect(Brush.linearGradient(body))
            drawIntoCanvas {
                painter.drawSurfaceArt(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density,255,accent)
            }
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha=.065f),Color.Transparent),
                endY=(size.height*.48f).coerceAtLeast(1f)))
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }
    val moving=if(mode!=SceneMotion.STATIC && clock!=null) Modifier.drawWithCache {
        val bounds=RectF(0f,0f,size.width,size.height)
        onDrawBehind {
            drawIntoCanvas {
                painter.drawMoving(it.nativeCanvas,bounds,density,clock.value,mode,if(accent)235 else 195)
            }
        }
    } else Modifier
    return still.then(moving).rainContact().border(if(accent)1.25.dp else .8.dp,Brush.linearGradient(rim),shape)
}
