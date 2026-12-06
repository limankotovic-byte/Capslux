@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import android.graphics.RectF
import android.os.SystemClock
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.render.WinterPainter
import dev.kapsula.island.core.ui.theme.LocalSakuraClock
import dev.kapsula.island.core.ui.theme.LocalSceneMotion

private val Night=Color(0xFF080E20)
private val Ice=Color(0xFFD5EDFF)
private val Gold=Color(0xFFF1D3A0)
private enum class WinterTexture { BACKDROP, HERO, GLASS, ACTIVE_GLASS }
private data class SnowTouch(val time:Long=-1L,val x:Float=.5f,val y:Float=.1f)

/** One cached scene plus one bounded dynamic layer; no sensor, blur or image readback. */
@Composable
internal fun WinterBackdrop(modifier:Modifier=Modifier) {
    val painter=remember { WinterPainter() }
    val clock=LocalSakuraClock.current
    val mode=LocalSceneMotion.current
    Box(modifier.fillMaxSize().background(Night)) {
        Box(Modifier.fillMaxSize().drawWithCache {
            val bitmap=staticThemeTexture(WinterTexture.BACKDROP,size,this,layoutDirection,large=true) {
                drawIntoCanvas { painter.drawSkyArt(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density) }
            }
            onDrawBehind { drawSakuraTexture(bitmap) }
        })
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { painter.drawSkyMotion(it.nativeCanvas,RectF(0f,0f,size.width,size.height),
                density,clock?.value ?: 0L,mode) }
        }
    }
}

@Composable
fun WinterThemeHero(modifier:Modifier=Modifier,gallery:Boolean=false) {
    val shape=RoundedCornerShape(24.dp)
    val painter=remember { WinterPainter() }
    val clock=if(gallery) null else LocalSakuraClock.current
    val mode=if(gallery) SceneMotion.STATIC else LocalSceneMotion.current
    Box(modifier.fillMaxWidth().height(182.dp).clip(shape).background(Night)
        .border(1.dp,Brush.linearGradient(listOf(Ice,Gold,Color(0xFF85AAE6))),shape)) {
        Box(Modifier.matchParentSize().drawWithCache {
            val bitmap=staticThemeTexture(WinterTexture.HERO,size,this,layoutDirection) {
                drawIntoCanvas { painter.drawSkyArt(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density) }
            }
            onDrawBehind { drawSakuraTexture(bitmap) }
        })
        Canvas(Modifier.matchParentSize()) {
            drawIntoCanvas { canvas ->
                val b=RectF(0f,0f,size.width,size.height)
                painter.drawSkyMotion(canvas.nativeCanvas,b,density,clock?.value ?: 0L,mode)
                painter.drawSurfaceMotion(canvas.nativeCanvas,b,density,clock?.value ?: 0L,mode,210,animateFlakes=false)
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(15.dp)) {
            Text("KAPSLUX · HOLIDAY COLLECTION",style=MaterialTheme.typography.labelSmall,color=Gold)
            Text("Midnight Snowfall",style=MaterialTheme.typography.headlineSmall,color=Ice)
        }
    }
}

/** Decorative observer only: never consume an event or replace the actual click/scroll handler.
 * Each control publishes bounded touch impulses; the painter preserves active showers.
 */
@Composable
internal fun Modifier.winterGlassSurface(theme:ThemeColors,shape:Shape,accent:Boolean):Modifier {
    val painter=remember { WinterPainter() }
    val clock=LocalSakuraClock.current
    val mode=LocalSceneMotion.current
    val touch=remember { mutableStateOf(SnowTouch()) }
    val observe=if(mode==SceneMotion.STATIC || clock==null) Modifier else Modifier.pointerInput(clock) {
        awaitPointerEventScope {
            var previous=Offset.Unspecified
            while(true) {
                val event=awaitPointerEvent(PointerEventPass.Initial)
                val change=event.changes.firstOrNull { it.pressed }
                if(change==null) {
                    previous=Offset.Unspecified
                } else {
                    val p=change.position
                    val inside=p.x>=0f && p.y>=0f && p.x<=size.width && p.y<=size.height
                    if(inside) {
                        val now=SystemClock.uptimeMillis()
                        val down=!change.previousPressed
                        val moved=previous==Offset.Unspecified || (p-previous).getDistance()>=9.dp.toPx()
                        if(down || (moved && now-touch.value.time>=100L)) {
                            previous=p
                            touch.value=SnowTouch(now,(p.x/size.width.coerceAtLeast(1)).coerceIn(0f,1f),
                                (p.y/size.height.coerceAtLeast(1)).coerceIn(0f,1f))
                        }
                    }
                }
            }
        }
    }
    val colors=theme.rimColors.map { Color(it).copy(alpha=if(accent).88f else .43f) }
    return clip(shape).then(observe).drawWithCache {
        val kind=if(accent)WinterTexture.ACTIVE_GLASS else WinterTexture.GLASS
        val bitmap=staticThemeTexture(kind,size,this,layoutDirection) {
            drawWinterGlass(painter,accent)
        }
        onDrawBehind { drawSakuraTexture(bitmap) }
    }.drawWithCache {
        val bounds=RectF(0f,0f,size.width,size.height)
        onDrawBehind {
            val event=if(mode==SceneMotion.STATIC)SnowTouch() else touch.value
            drawIntoCanvas { painter.drawSurfaceMotion(it.nativeCanvas,bounds,density,clock?.value ?: 0L,
                mode,if(accent)255 else 220,lastTouch=event.time,touchX=event.x,touchY=event.y) }
        }
    }.border(if(accent)1.4.dp else .9.dp,Brush.linearGradient(colors),shape)
}
private fun DrawScope.drawWinterGlass(painter:WinterPainter,accent:Boolean) {
    val body=if(accent)listOf(Color(0xFF5D7EA9),Color(0xFF354A6A),Color(0xFF3C4F78))
        else listOf(Color(0xFF3C5274),Color(0xFF1D304F),Color(0xFF313858))
    drawRect(Brush.linearGradient(body))
    drawIntoCanvas { painter.drawSurfaceArt(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density,255,accent) }
    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha=.14f),Color.Transparent),
        endY=(size.height*.60f).coerceAtLeast(1f)))
}
