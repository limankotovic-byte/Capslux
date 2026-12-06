@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import android.graphics.Canvas as NativeCanvas
import android.graphics.Color as NativeColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Actual changing Bezier silhouette, not a scaled circular bitmap. The highlights follow
 * the water bulge. No framebuffer capture, blur, fluid solver or persistent animation. */
private class BubblePainter(molten: Boolean = false, hot: Boolean = true) {
    private val cold = molten && !hot
    private val rimColor = if (cold) 0xFF737581.toInt() else if (molten) 0xFFFFC76B.toInt() else 0xFFD5FCFF.toInt()
    private val path=Path()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill=RadialGradient(-.32f,-.36f,1.65f,
        if (cold) intArrayOf(0xFF656873.toInt(), 0xFF363842.toInt(), 0xFF1B1C23.toInt(), 0xFF08090C.toInt())
        else if (molten) intArrayOf(0xFFFFF3C8.toInt(), 0xFFFFB542.toInt(), 0xFFE9470C.toInt(), 0xFF4D0808.toInt())
        else intArrayOf(0xFFF1FFFF.toInt(),0xCC9DE0E7.toInt(),0xA049899B.toInt(),0xFF21475B.toInt()),
        floatArrayOf(0f,.22f,.62f,1f),Shader.TileMode.CLAMP)
    private val bottom=LinearGradient(0f,0f,0f,1f,
        if (cold) 0x002A2C34 else if (molten) 0x00FF8A20 else 0x00BAF8F5,
        if (cold) 0x70525765 else if (molten) 0xD0FFDB63.toInt() else 0xB0D5FCFF.toInt(),Shader.TileMode.CLAMP)
    fun draw(c:NativeCanvas,x:Float,y:Float,r:Float,tension:Float,direction:Float,alpha:Int=255,slider:Boolean=false) {
        if(r<=0f || alpha<=0)return
        val t = tension.coerceIn(if (slider) -0.35f else 0f, 1.12f)
        val dir = direction.coerceIn(-1f, 1f)
        val spread = if (slider) 0.40f else 0.12f
        val asymmetry = if (slider) 0.18f else 0.28f
        val left = 1f + t * (spread - asymmetry * dir)
        val right = 1f + t * (spread + asymmetry * dir)
        val top = 0.94f - (if (slider) 0.39f else 0.16f) * t
        val lower = 1f - (if (slider) 0.36f else 0.12f) * t
        val lean = 0.16f * dir * t
        path.rewind()
        path.moveTo(lean,-top)
        path.cubicTo(right*.63f,-top,right,-top*.50f,right,0f)
        path.cubicTo(right,lower*.68f,.46f+lean,lower,lean,lower)
        path.cubicTo(-left*.58f,lower,-left,lower*.62f,-left,0f)
        path.cubicTo(-left,-top*.61f,-left*.48f+lean,-top,lean,-top)
        path.close()
        val save=c.save();c.translate(x,y);c.scale(r,r)
        paint.style=Paint.Style.FILL;paint.shader=null;paint.color=0xFF061A2A.toInt();paint.alpha=(alpha*.40f).toInt()
        c.save();c.translate(.035f,.11f);c.drawPath(path,paint);c.restore()
        paint.color=NativeColor.WHITE;paint.alpha=alpha;paint.shader=fill;c.drawPath(path,paint)
        val clip=c.save();c.clipPath(path)
        paint.shader=bottom;paint.alpha=(alpha*.72f).toInt();c.drawRect(-1.6f,0f,1.6f,1.2f,paint)
        paint.shader=null;paint.color=NativeColor.WHITE;paint.alpha=(alpha*if(cold).23f else .88f).toInt()
        c.drawOval(-.58f+lean,-.65f*top,-.15f+lean,-.42f*top,paint)
        paint.alpha=(alpha*if(cold).12f else .40f).toInt();c.drawCircle(-.63f+lean,-.30f,.075f,paint)
        c.restoreToCount(clip)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=.064f
        paint.color=rimColor;paint.alpha=(alpha*.80f).toInt()
        c.drawPath(path,paint);paint.style=Paint.Style.FILL;c.restoreToCount(save)
    }
}

@Composable
internal fun RainBubble(modifier:Modifier,tension:()->Float,direction:()->Float,molten:Boolean=false,hot:Boolean=true) {
    val painter=remember(molten, hot) { BubblePainter(molten, hot) }
    Canvas(modifier) {
        drawIntoCanvas {
            painter.draw(it.nativeCanvas,size.width*.5f,size.height*.46f,
                minOf(size.width*.32f,size.height*.37f),tension(),direction(),slider=true)
        }
    }
}
private data class WaterContact(val pressed:Boolean=false,val position:Offset=Offset.Unspecified,val direction:Float=0f)

/** Non-consuming pointer observer. Existing buttons, TalkBack, slider and scrolling retain
 * ownership. Only the local shape animates during contact and release, even in static mode. */
@Composable
internal fun Modifier.rainContact():Modifier {
    if(!isRainTheme())return this
    val contact=remember { mutableStateOf(WaterContact()) }
    val painter=remember { BubblePainter() }
    val tension=animateFloatAsState(if(contact.value.pressed)1f else 0f,
        spring(dampingRatio=.70f,stiffness=400f),label="water-contact")
    return pointerInput(Unit) {
        try {
            awaitPointerEventScope {
                while(true) {
                    val event=awaitPointerEvent(PointerEventPass.Initial)
                    val change=event.changes.firstOrNull { it.pressed }
                    if(change==null) {
                        if(contact.value.pressed)contact.value=contact.value.copy(pressed=false)
                    } else {
                        val p=change.position
                        if(p.x !in 0f..size.width.toFloat() || p.y !in 0f..size.height.toFloat()) {
                            if(contact.value.pressed)contact.value=contact.value.copy(pressed=false)
                        } else {
                            val dx=p.x-change.previousPosition.x
                            val old=contact.value
                            val moved = !old.pressed || old.position==Offset.Unspecified ||
                                (p-old.position).getDistance()>4.dp.toPx()
                            if (moved) {
                                val velocity=if(abs(dx)>1f)(dx/8.dp.toPx()).coerceIn(-1f,1f) else 0f
                                contact.value=WaterContact(true,p,velocity)
                            }
                        }
                    }
                }
            }
        } finally { contact.value=contact.value.copy(pressed=false) }
    }.drawWithCache {
        val r=minOf(size.minDimension*.29f,15.dp.toPx())
        onDrawBehind {
            val t=tension.value.coerceIn(0f,1f)
            if(t>.008f) {
                val event=contact.value
                val p=event.position
                if(p!=Offset.Unspecified) drawIntoCanvas {
                    painter.draw(it.nativeCanvas,p.x,p.y,r*(.62f+.38f*t),t,event.direction,(t*130).toInt())
                }
            }
        }
    }
}
