@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import dev.kapsula.island.core.model.SakuraPetals
import dev.kapsula.island.core.ui.theme.LocalSakuraClock
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.ui.theme.LocalSceneMotion

private val Night = Color(0xFF161529)
private val Violet = Color(0xFFB49AEC)
private val Rose = Color(0xFFEDB0D8)
private val Peach = Color(0xFFFFD0A6)
private val Ice = Color(0xFFA8D8FF)
private val Ink = Color(0xFFF7EDF8)

private data class Star(val x: Float, val y: Float, val radius: Float)
private val stars = List(48) { i -> Star(((i*73+17)%997)/997f,((i*137+31)%991)/991f,
    if (i%9==0) 1.35f else .55f) }

@Composable
internal fun SakuraBackdrop(modifier: Modifier = Modifier) {
    val mode = LocalSceneMotion.current
    val clock = LocalSakuraClock.current
    Box(modifier.fillMaxSize().clip(RoundedCornerShape(0.dp)).background(Night)) {
        Box(Modifier.fillMaxSize().drawWithCache {
            val texture = sakuraTexture(SakuraTexture.BACKDROP,size,this,layoutDirection) {
                drawSakuraBackdropArt()
            }
            onDrawBehind { drawSakuraTexture(texture) }
        })
        Canvas(Modifier.fillMaxSize()) {
            drawSakuraPetals(clock?.value ?: 0L,SakuraPetals.backgroundCount(mode), .31f, 4.dp.toPx())
        }
    }
}

/** Actual composables, not screenshot buttons: the artwork is only a decorative child. */
@Composable
fun SakuraThemeHero(modifier: Modifier = Modifier) {
    val shape=RoundedCornerShape(25.dp)
    Box(modifier.fillMaxWidth().height(182.dp).clip(shape)
        .background(Brush.linearGradient(listOf(Color(0xFF4E4064),Night)))
        .border(1.dp,Brush.linearGradient(listOf(Ice,Violet,Rose,Peach)),shape)) {
        val clock = LocalSakuraClock.current
        val mode = LocalSceneMotion.current
        Box(Modifier.matchParentSize().drawWithCache {
            val texture = sakuraTexture(SakuraTexture.HERO,size,this,layoutDirection) {
                drawSakuraArtwork(SakuraArtwork(size,density,1f,true))
            }
            onDrawBehind { drawSakuraTexture(texture) }
        })
        Canvas(Modifier.matchParentSize()) {
            drawSakuraPetals(clock?.value ?: 0L,SakuraPetals.surfaceCount(size.height/density,mode),.27f,3.dp.toPx())
        }
        Column(Modifier.align(Alignment.BottomStart).padding(15.dp)) {
            Text("KAPSLUX WORLDS",style=MaterialTheme.typography.labelSmall,color=Peach)
            Spacer(Modifier.height(5.dp))
            Text("Sakura",style=MaterialTheme.typography.headlineMedium,color=Ink)
            Text("Reverie",style=MaterialTheme.typography.headlineMedium,color=Rose)
        }
    }
}

/** Layered color, luminous bevel and softly clipped sakura motif. No wallpaper readback. */
@Composable
internal fun Modifier.sakuraGlassSurface(theme: ThemeColors,shape: Shape,accent: Boolean): Modifier {
    val colors=theme.rimColors.map { Color(it) }
    val clock=LocalSakuraClock.current
    val mode=LocalSceneMotion.current
    return clip(shape).drawWithCache {
        val animated = size.height >= 86.dp.toPx() && size.width >= 136.dp.toPx()
        val kind=if(accent) SakuraTexture.ACTIVE_GLASS else SakuraTexture.GLASS
        val texture=sakuraTexture(kind,size,this,layoutDirection,variant=if(animated) 1 else 0) {
            drawSakuraGlassArt(accent,animated)
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }.drawWithCache {
        val animate = size.height >= 86.dp.toPx() && size.width >= 136.dp.toPx()
        val count = if (animate) SakuraPetals.surfaceCount(size.height/density,mode) else 0
        onDrawBehind {
            if(count>0) drawSakuraPetals(clock?.value ?: 0L,count,.22f,2.5.dp.toPx())
        }
    }.border(if(accent) 1.4.dp else .9.dp,Brush.linearGradient(colors.map {
        it.copy(alpha=if(accent) .9f else .43f) }),shape)
}

private fun DrawScope.drawSakuraGlassArt(accent: Boolean,branch: Boolean) {
    val w=size.width; val h=size.height
    val body=if(accent) listOf(Color(0xFF57466E),Color(0xFF302C4C),Color(0xFF3F5278))
        else listOf(Color(0xFF46335F).copy(alpha=.96f),Color(0xFF24243F).copy(alpha=.96f),
            Color(0xFF323D61).copy(alpha=.96f))
    drawRect(Brush.linearGradient(body))
    drawRect(Brush.radialGradient(listOf(Rose.copy(alpha=if(accent) .36f else .20f),Color.Transparent),
        Offset(w*.20f,0f),(w*.7f).coerceAtLeast(1f)))
    drawRect(Brush.radialGradient(listOf(Ice.copy(alpha=.24f),Color.Transparent),
        Offset(w*.88f,h),(w*.56f).coerceAtLeast(1f)))
    drawSakuraArtwork(SakuraArtwork(size,density,if(accent) .95f else .72f,branch))
    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha=.13f),Color.Transparent),
        endY=(h*.65f).coerceAtLeast(1f)))
    if(accent) {
        drawLine(Peach.copy(alpha=.30f),Offset(w*.24f,1.dp.toPx()),Offset(w*.68f,1.dp.toPx()),.9.dp.toPx())
        drawLine(Ice.copy(alpha=.24f),Offset(w*.40f,h-1.dp.toPx()),Offset(w*.78f,h-1.dp.toPx()),.9.dp.toPx())
    }
}

private val SakuraPetalPath = Path().apply {
        moveTo(0f,-1f)
        cubicTo(.75f,-.68f,.88f,.35f,0f,1f)
        cubicTo(-.65f,.55f,-.79f,-.40f,-.19f,-.90f)
        lineTo(0f,-.69f)
        close()
}

internal fun DrawScope.drawSakuraPetals(time: Long,count: Int,strength: Float,base: Float) {
    for (i in 0 until count) {
        val p=SakuraPetals.phase(time,i)
        val pos=Offset(size.width*SakuraPetals.x(i,p),size.height*SakuraPetals.y(p))
        val radius=base*(.70f+(i%3)*.25f)
        withTransform({
            translate(pos.x,pos.y)
            rotate(SakuraPetals.angle(i,p),Offset.Zero)
            scale(radius,radius,Offset.Zero)
        }) {
            val color=when(i%4) { 0 -> Rose; 1 -> Ice; 2 -> Peach; else -> Violet }
            drawPath(SakuraPetalPath,color.copy(alpha=strength*SakuraPetals.fade(p)))
        }
    }
}

/** Entire immobile scene is painted once into the cached backdrop. */
private fun DrawScope.drawSakuraBackdropArt() {
    val w=size.width; val h=size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFF42395F),Night,Color(0xFF241C35))))
    val center=Offset(w*.83f,h*.14f)
    val radius=w*.30f
    drawCircle(Brush.radialGradient(listOf(Violet.copy(alpha=.28f),Color.Transparent),center,radius*1.25f),
        radius*1.25f,center)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFD5C0ED),Color(0xFF67648E),Night),
        center-Offset(radius*.4f,radius*.3f),radius*1.5f),radius,center)
    val disc=Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(center-Offset(radius,radius),Size(radius*2,radius*2)))
    }
    clipPath(disc) {
        for(i in 0..10) {
            val py=center.y-radius+i*radius*.19f
            val band=Path().apply {
                moveTo(center.x-radius,py)
                quadraticTo(center.x,py-radius*.22f,center.x+radius,py+radius*.09f)
            }
            drawPath(band,if(i%3==0) Ice.copy(alpha=.12f) else Violet.copy(alpha=.08f),style=Stroke(radius*.035f))
        }
    }
    drawCircle(Ice.copy(alpha=.28f),radius,center,style=Stroke(.7.dp.toPx()))
    rotate(-24f,center) {
        drawOval(Peach.copy(alpha=.27f),center-Offset(radius*1.55f,radius*.20f),
            Size(radius*3.1f,radius*.40f),style=Stroke(.9.dp.toPx()))
        drawOval(Ice.copy(alpha=.13f),center-Offset(radius*1.63f,radius*.25f),
            Size(radius*3.26f,radius*.50f),style=Stroke(.6.dp.toPx()))
    }
    stars.forEachIndexed { i, star ->
        val alpha=.18f+.12f*(i%4)/3f
        drawCircle(if(i%3==0) Peach.copy(alpha=alpha) else Ink.copy(alpha=alpha),
            star.radius.dp.toPx(),Offset(w*star.x,h*star.y))
    }
    drawRect(Brush.verticalGradient(listOf(Color.Transparent,Night.copy(alpha=.15f),Night.copy(alpha=.76f))))
    drawSakuraArtwork(SakuraArtwork(size,density,.82f,true))
}
