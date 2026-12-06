@file:Suppress("MagicNumber", "TooManyFunctions") // Коты, следы и кнопки одной темы держим вместе.
package dev.kapsula.island.core.ui.components

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.render.PurrPainter
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalSakuraClock
import dev.kapsula.island.core.ui.theme.LocalSceneMotion

private val Purr=DualToneTheme.MIDNIGHT_PURR
private enum class PurrGlassTexture { ACTIVE }

@Composable
internal fun isPurrTheme(): Boolean = LocalDualToneTheme.current?.studio == StudioMaterial.PURR

@Composable
internal fun Modifier.purrSurface(shape: Shape,accent: Boolean,seed:Int=0,cat:Boolean=false,
    dimmed:Boolean=false): Modifier {
    val painter=remember { PurrPainter() }
    val actualSeed=remember(seed){if(seed==0) kotlin.random.Random.nextInt(1,4096) else seed}
    val mode=if(dimmed)SceneMotion.STATIC else LocalSceneMotion.current
    val clock=if(dimmed)null else LocalSakuraClock.current
    val rim=Brush.linearGradient(listOf(Color(0xFFE9D3FF),Color(0xFF8C6EBF),Color(0xFF66BBE3),Color(0xFFFFD0A3))
        .map{it.copy(alpha=if(dimmed).27f else if(accent).98f else .76f)})
    return clip(shape).drawWithCache {
        val bounds=RectF(0f,0f,size.width,size.height)
        val showCat=cat && size.width>=180.dp.toPx() && size.height>=55.dp.toPx()
        // Only cache at native resolution; larger panels keep their vector gradients.
        val glass = if (clock != null && size.width * size.height <= 420_000f &&
            size.maxDimension <= 1536f
        ) {
            staticThemeTexture(PurrGlassTexture.ACTIVE, size, this, layoutDirection) {
                drawIntoCanvas {
                    painter.drawGlass(it.nativeCanvas, RectF(0f, 0f, size.width, size.height), 255)
                }
            }
        } else {
            null
        }
        onDrawBehind {
            val time=clock?.value?:0L
            if (glass != null) drawSakuraTexture(glass)
            drawIntoCanvas {
                val canvas=it.nativeCanvas
                if (glass == null) painter.drawGlass(canvas,bounds,255,active=!dimmed)
                painter.drawPrints(canvas,bounds,density,time,mode,if(dimmed)65 else 177,actualSeed)
                if(showCat)painter.drawCat(canvas,bounds,false,time,mode,210)
            }
        }
    }.border(1.8.dp,Brush.verticalGradient(listOf(Color(0x40E3C8FF),Color.Transparent,Color(0x32FFD3AE))),shape)
        .border(1.dp,rim,shape)
}

@Composable
internal fun PurrBackdrop(modifier: Modifier=Modifier) {
    val painter=remember{PurrPainter()}
    val mode=LocalSceneMotion.current
    val clock=LocalSakuraClock.current
    Box(modifier.fillMaxSize().drawWithCache {
        val bounds=RectF(0f,0f,size.width,size.height)
        onDrawBehind {
            drawIntoCanvas {
                painter.drawBackdrop(it.nativeCanvas,bounds,density,clock?.value?:0L,mode)
            }
        }
    })
}

@Composable
fun PurrHero(modifier: Modifier=Modifier,gallery:Boolean=false) {
    val shape=RoundedCornerShape(26.dp)
    val painter=remember{PurrPainter()}
    val mode=if(gallery)SceneMotion.STATIC else LocalSceneMotion.current
    val clock=if(gallery)null else LocalSakuraClock.current
    Box(modifier.fillMaxWidth().height(if (gallery) 118.dp else 148.dp).clip(shape).drawWithCache {
        val bounds=RectF(0f,0f,size.width,size.height)
        onDrawBehind {
            val time=clock?.value?:0L
            drawIntoCanvas {
                painter.drawGlass(it.nativeCanvas,bounds,255)
                painter.drawPrints(it.nativeCanvas,bounds,density,time,mode,178,91)
                painter.drawCat(it.nativeCanvas,bounds,true,time,mode, gallery = gallery)
            }
        }
    }.border(1.2.dp,Brush.linearGradient(Purr.rimColors.map{Color(it)}),shape)) {
        if (!gallery) {
            BoxWithConstraints(
                Modifier.align(Alignment.CenterStart).fillMaxWidth(.47f).padding(horizontal = 12.dp),
            ) {
                // Decorative title: keep each word intact even in narrow nested previews.
                val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                val titleSize = (maxWidth.value / 4.9f).coerceAtMost(25f) / fontScale
                val labelSize = (maxWidth.value / 6.6f).coerceAtMost(10f) / fontScale
                Column {
                    Text(
                        text = "KAPSLUX ·\nTHEMATIC",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(Purr.primary),
                        fontSize = labelSize.sp,
                        lineHeight = (labelSize * 1.25f).sp,
                        maxLines = 2,
                        softWrap = false,
                    )
                    Text(
                        text = "Midnight\nPurr",
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        color = Color(Purr.ink),
                        fontSize = titleSize.sp,
                        lineHeight = (titleSize * 1.15f).sp,
                        letterSpacing = 0.sp,
                        maxLines = 2,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
internal fun Modifier.purrPawKnob(checked:Boolean):Modifier {
    val painter=remember{PurrPainter()}
    return clip(CircleShape).drawWithCache {
        val bounds=RectF(0f,0f,size.width,size.height)
        onDrawBehind {
            drawIntoCanvas {
                painter.drawGlass(it.nativeCanvas,bounds,255,checked)
                painter.drawPaw(it.nativeCanvas,size.width*.5f,size.height*.53f,size.minDimension*.39f,0f,
                    if(checked)0xFFFFDCB3.toInt() else 0xFFAC8ED3.toInt(),if(checked)255 else 195,
                    if(checked).95f else 0f)
            }
        }
    }.border(1.dp,Color(if(checked)0xFFFFD3AB else 0xFF8165AD),CircleShape)
}

/** Reserve a little space above the actual card. Paint the transparent sprite
 * after the content, outside the glass clip, so paws rest on the rim and the
 * calico's tail can drape down the side. The decoration never consumes input.
 */
@Composable
internal fun Modifier.purrPerch(seed: Int, index: Int, tileInset: Boolean = false): Modifier {
    val painter = remember { PurrPainter() }
    val mode = LocalSceneMotion.current
    val clock = LocalSakuraClock.current
    val variant = dev.kapsula.island.core.model.PurrMotion.catVariant(index)
    val slot = dev.kapsula.island.core.model.PurrMotion.perchSlot(variant)
    val gap = when(variant) { 5 -> 47.dp; 4 -> 43.dp; else -> 35.dp }
    return drawWithCache {
        val edgeY = (gap + if (tileInset) 4.dp else 0.dp).toPx()
        val width = minOf(83.dp.toPx(), size.width * .32f)
        val inset = minOf(16.dp.toPx(), size.width * .07f)
        val margin = inset + width*.59f
        val centerX = when(slot) { 0 -> margin; 1 -> size.width*.5f; else -> size.width-margin }
            .coerceIn(0f,size.width)
        onDrawWithContent {
            drawContent()
            drawIntoCanvas {
                painter.drawPerched(it.nativeCanvas, centerX, edgeY, width,
                    (clock?.value ?: 0L) + (seed and 1023), mode, variant)
            }
        }
    }.padding(top = gap)
}

/** Shared reference art behind content, visible even before any menu is expanded. */
@Composable
fun Modifier.purrButterflyBackground(): Modifier {
    val painter=remember { PurrPainter() }
    val mode=LocalSceneMotion.current
    val clock=LocalSakuraClock.current
    return drawWithCache {
        val bounds=RectF(0f,0f,size.width,size.height)
        onDrawBehind {
            drawIntoCanvas {
                painter.drawVignette(it.nativeCanvas,bounds,density,clock?.value?:0L,mode,255,featured=true)
            }
        }
    }
}

/** A small featured scene in an expanded menu; uses the same native art as the overlay. */
@Composable
internal fun PurrButterflyScene(modifier: Modifier = Modifier) {
    val painter = remember { PurrPainter() }
    val mode = LocalSceneMotion.current
    val clock = LocalSakuraClock.current
    Canvas(modifier.fillMaxWidth().height(108.dp).clip(RoundedCornerShape(18.dp))) {
        drawIntoCanvas {
            val bounds=RectF(0f,0f,size.width,size.height)
            val time=clock?.value?:0L
            painter.drawGlass(it.nativeCanvas,bounds,255)
            painter.drawPrints(it.nativeCanvas,bounds,density,time,mode,145,77)
            painter.drawVignette(it.nativeCanvas,bounds,density,time,mode,255,featured=true)
        }
    }
}

@Composable
internal fun Modifier.purrSliderThumb(): Modifier {
    val painter=remember{PurrPainter()}
    return drawWithCache {
        onDrawBehind {
            drawIntoCanvas {
                painter.drawPaw(it.nativeCanvas,size.width*.5f,size.height*.56f,size.minDimension*.57f,
                    0f,0xFFFFD9AC.toInt(),255,.95f)
            }
        }
    }
}

@Composable
internal fun PurrSliderTrack(fraction:Float) {
    val painter=remember{PurrPainter()}
    val mode=LocalSceneMotion.current
    val clock=LocalSakuraClock.current
    val fill=remember{Brush.horizontalGradient(listOf(Color(0xFFFFD2A3),Color(0xFFC8A4ED)))}
    Canvas(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).border(.75.dp,Color(0xFF9B7ACD),CircleShape)) {
        drawRoundRect(Color(0xFF312548),cornerRadius=CornerRadius(size.height*.5f))
        val w=size.width*fraction.coerceIn(0f,1f)
        if(w>0f) {
            val x=if(layoutDirection==LayoutDirection.Ltr)0f else size.width-w
            drawRoundRect(fill,Offset(x,0f),Size(w,size.height),CornerRadius(size.height*.5f))
        }
        drawIntoCanvas {
            painter.drawPrints(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density,clock?.value?:0L,mode,150,72)
        }
    }
}

fun DrawScope.drawPurrPreview(start:Offset,shell:Size,radius:Float) {
    drawIntoCanvas {
        val c=it.nativeCanvas
        val b=RectF(start.x,start.y,start.x+shell.width,start.y+shell.height)
        val clip=android.graphics.Path().apply{addRoundRect(b,radius,radius,android.graphics.Path.Direction.CW)}
        val saved=c.save();c.clipPath(clip)
        val painter=PurrPainter()
        painter.drawGlass(c,b,255)
        painter.drawPrints(c,b,density,0L,SceneMotion.STATIC,235,19,dense = true)
        painter.drawEars(c,b,density,255)
        c.restoreToCount(saved)
    }
    drawRoundRect(
        Brush.linearGradient(Purr.rimColors.map { Color(it) }),
        start,
        shell,
        CornerRadius(radius),
        style = Stroke(1.dp.toPx()),
    )
}
