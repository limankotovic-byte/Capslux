package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.WinterMotion
import dev.kapsula.island.core.model.WinterBankMotion
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.math.cos
import kotlin.math.sin

/** Shared vector Christmas art. Compose bakes the still pass into the bounded theme texture cache.
 * Native island drawing uses the same lightweight geometry, clipped by the caller.
 */
@Suppress("MagicNumber", "TooManyFunctions")
class WinterPainter {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND }
    private val path=Path()
    private val matrix=Matrix()
    private val icy=0xFFD5EDFF.toInt()
    private val gold=0xFFF1D3A0.toInt()
    private val lamps=intArrayOf(0xFFFFCB79.toInt(),0xFFFF9CBA.toInt(),0xFF94E6BE.toInt(),
        0xFFA0CAFF.toInt(),0xFFE3AAF7.toInt())
    private val orb=RadialGradient(0f,0f,1f,intArrayOf(0x50D5EDFF,0x25719ADF,0x00719ADF),null,Shader.TileMode.CLAMP)
    private val moon=RadialGradient(-.30f,-.34f,1.45f,
        intArrayOf(0xFFFFF2CA.toInt(),0xFFECD29B.toInt(),0xFFB89D76.toInt()),null,Shader.TileMode.CLAMP)
    private val sky=LinearGradient(0f,0f,0f,1f,
        intArrayOf(0xFF243A61.toInt(),0xFF101A32.toInt(),0xFF080E20.toInt()),null,Shader.TileMode.CLAMP)
    private val bankFill=LinearGradient(0f,0f,0f,1f,0xFFF5FAFF.toInt(),0xFF9EBCD9.toInt(),Shader.TileMode.CLAMP)
    private val flake=Path().apply {
        for(i in 0..2) {
            val a=i*1.0471976f; val x=cos(a);val y=sin(a)
            moveTo(-x,-y);lineTo(x,y)
        }
        for(i in 0..5) {
            val a=i*1.0471976f; val x=cos(a);val y=sin(a)
            moveTo(x*.62f-y*.23f,y*.62f+x*.23f);lineTo(x*.42f,y*.42f)
            lineTo(x*.62f+y*.23f,y*.62f-x*.23f)
        }
    }
    // Authored silhouette geometry, built once and shared by all three reindeer.
    private val flightInk=0xFF14192A.toInt()
    private val flightEdge=0xFFDAC49E.toInt()
    private val deer=Path().apply {
        // Tail, rounded rump, back, raised neck, ears, head and small muzzle.
        moveTo(-15f,-3f);cubicTo(-18f,-5f,-20f,-9f,-20f,-11f)
        quadTo(-16f,-10f,-13f,-7f)
        cubicTo(-9f,-10f,-3f,-8f,3f,-7f)
        cubicTo(7f,-7f,9f,-11f,11f,-16f)
        lineTo(10f,-21f);quadTo(13f,-20f,15f,-17f)
        quadTo(18f,-18f,19f,-16f);lineTo(24f,-13f)
        quadTo(26f,-12f,24f,-10f);lineTo(19f,-10f)
        cubicTo(17f,-9f,17f,-3f,13f,1f)
        cubicTo(10f,5f,5f,6f,0f,5f)
        quadTo(-5f,3f,-9f,5f)
        cubicTo(-15f,7f,-18f,1f,-15f,-3f);close()
    }
    private val antlers=Path().apply {
        // Two branching, swept-back antlers; no leg strokes in this path.
        moveTo(16f,-17f);cubicTo(13f,-23f,12f,-28f,6f,-32f)
        moveTo(12.5f,-25f);quadTo(6f,-24f,2f,-29f)
        moveTo(9f,-29f);quadTo(9f,-33f,6f,-36f)
        moveTo(18f,-17f);cubicTo(19f,-23f,23f,-28f,22f,-33f)
        moveTo(20f,-25f);quadTo(16f,-27f,16f,-31f)
        moveTo(22f,-29f);quadTo(27f,-30f,28f,-34f)
    }
    // Four authored joint poses: reach, sweep, tuck and recovery. Each row
    // contains three joints relative to the shoulder/hip, not a rotated rigid leg.
    private val forePoses = arrayOf(
        floatArrayOf(3f, 5f, 11f, 7f, 20f, 11f),
        floatArrayOf(-2f, 7f, -5f, 12f, -10f, 17f),
        floatArrayOf(-2f, 6f, 6f, 10f, 1f, 14f),
        floatArrayOf(3f, 5f, 9f, 10f, 13f, 6f),
    )
    private val hindPoses = arrayOf(
        floatArrayOf(6f, 5f, -3f, 10f, -16f, 15f),
        floatArrayOf(1f, 6f, -10f, 10f, -20f, 12f),
        floatArrayOf(7f, 6f, 1f, 11f, 12f, 14f),
        floatArrayOf(8f, 4f, 5f, 9f, 15f, 8f),
    )
    private val limb = Path()
    private val joints = FloatArray(8)
    private val normals = FloatArray(8)
    private val halfWidths = floatArrayOf(3.2f, 2.3f, 1.35f, .95f)
    private val banks = Array(2) { WinterBankMotion() }
    private val burstTimes = Array(2) { LongArray(5) { -1L } }
    private val burstMass = Array(2) { FloatArray(5) }
    private val burstOrigin = Array(2) { FloatArray(5) }
    private val windTimes = LongArray(8) { -1L }
    private val windX = FloatArray(8)
    private val windY = FloatArray(8)
    private val flakePosition = PointF()
    private var lastWind = -1L
    private val sleighBody=Path().apply {
        moveTo(-25f,-19f);cubicTo(-22f,-23f,-17f,-21f,-15f,-16f)
        cubicTo(-11f,-9f,4f,-7f,13f,-10f)
        cubicTo(20f,-12f,23f,-17f,28f,-16f)
        cubicTo(33f,-15f,34f,-10f,30f,-7f)
        lineTo(23f,5f);cubicTo(12f,13f,-12f,13f,-21f,5f)
        quadTo(-25f,-4f,-25f,-19f);close()
    }
    private val giftSack=Path().apply {
        moveTo(-22f,-11f);cubicTo(-31f,-17f,-27f,-29f,-19f,-32f)
        quadTo(-15f,-33f,-15f,-36f);lineTo(-8f,-35f)
        lineTo(-11f,-31f);cubicTo(-3f,-28f,1f,-18f,-5f,-11f);close()
    }
    private val santa=Path().apply {
        moveTo(-5f,-8f);cubicTo(-8f,-15f,-4f,-24f,3f,-27f)
        quadTo(0f,-31f,3f,-36f)
        cubicTo(4f,-42f,11f,-43f,15f,-38f)
        lineTo(18f,-30f);lineTo(12f,-32f)
        quadTo(15f,-29f,14f,-26f);lineTo(17f,-24f)
        lineTo(13f,-23f);quadTo(14f,-19f,10f,-18f)
        lineTo(21f,-13f);quadTo(25f,-14f,26f,-11f)
        quadTo(24f,-8f,20f,-9f);lineTo(10f,-13f)
        lineTo(12f,-8f);close()
        addCircle(18f,-29f,1.8f,Path.Direction.CW)
    }
    private val runner=Path().apply {
        moveTo(-30f,12f);cubicTo(-23f,21f,10f,22f,26f,14f)
        cubicTo(34f,10f,37f,4f,33f,2f)
        quadTo(30f,0f,29f,4f)
        moveTo(-16f,8f);lineTo(-13f,18f)
        moveTo(17f,9f);lineTo(19f,16f)
    }
    private fun ink(color:Int,alpha:Int,stroke:Float=0f) {
        paint.shader=null
        paint.color=color
        paint.alpha=alpha.coerceIn(0,255)
        paint.style=if(stroke>0f) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth=stroke
    }
    private fun glow(canvas:Canvas,x:Float,y:Float,r:Float,alpha:Int) {
        if(r<=0f)return
        ink(Color.WHITE,alpha)
        matrix.setScale(r,r);matrix.postTranslate(x,y);orb.setLocalMatrix(matrix)
        paint.shader=orb;canvas.drawCircle(x,y,r,paint);paint.shader=null
    }
    fun drawSurfaceArt(canvas:Canvas,b:RectF,d:Float,alpha:Int,active:Boolean) {
        val w=b.width();val h=b.height();val u=minOf(w,h)
        if(u<1f)return
        val cx=b.left+w*.88f;val cy=b.top+h*.24f
        glow(canvas,cx,cy,u*.67f,alpha)
        glow(canvas,b.left+w*.12f,b.bottom,u*.76f,(alpha*.74f).toInt())
        ink(icy,(alpha*.23f).toInt(),.65f*d)
        canvas.drawCircle(cx,cy,u*.48f,paint)
        val count=if(u>80*d) 10 else 4
        for(i in 0 until count) {
            val n=i.toFloat()
            ink(if(i%4==0)gold else icy,(alpha*(if(active).26f else .19f)).toInt(),.65f*d)
            path.rewind();path.moveTo(b.left-w*.06f,b.top+h*(.70f+n*.05f))
            path.cubicTo(b.left+w*.28f,b.top+h*(1.1f+n*.025f),b.left+w*.58f,b.top+h*(.16f+n*.05f),
                b.right+w*.08f,b.top+h*(.56f+n*.05f))
            canvas.drawPath(path,paint)
        }
        for(i in 0 until (if(u>80*d) 17 else 5)) {
            ink(if(i%4==0)gold else icy,(alpha*.26f).toInt())
            canvas.drawCircle(b.left+w*((i*37+13)%97)/100f,b.top+h*((i*73+19)%97)/100f,
                d*(if(i%5==0)1.2f else .6f),paint)
        }
        if(h>=42*d && w>=44*d) snowflake(canvas,b.right-u*.20f,b.top+u*.29f,u*.16f,(alpha*.26f).toInt())
        if(h>=95*d && w>=150*d) {
            // Festive cable and evergreen silhouette remain in the static cached pass.
            ink(0xFF8DA5A2.toInt(),(alpha*.60f).toInt(),.7f*d)
            path.rewind();path.moveTo(b.left,b.top+5*d)
            path.cubicTo(b.left+w*.18f,b.top+23*d,b.left+w*.35f,b.top-8*d,b.left+w*.5f,b.top+5*d)
            path.cubicTo(b.left+w*.68f,b.top+23*d,b.left+w*.85f,b.top-8*d,b.right,b.top+5*d)
            canvas.drawPath(path,paint)
        }
    }
    private fun snowflake(canvas:Canvas,x:Float,y:Float,r:Float,alpha:Int,
                          angle:Float=0f,tilt:Float=1f) {
        if(r<=0f||alpha<=0)return
        val save=canvas.save();canvas.translate(x,y);canvas.rotate(angle);canvas.scale(r*tilt,r)
        ink(icy,alpha,.12f);canvas.drawPath(flake,paint)
        ink(Color.WHITE,(alpha*.8f).toInt());canvas.drawCircle(0f,0f,.13f,paint)
        canvas.restoreToCount(save)
    }
    private fun snowBank(canvas:Canvas,b:RectF,d:Float,alpha:Int,growth:Float,
                         side:Int,seed:Int,live:Boolean) {
        val w=b.width();val h=b.height()
        val depth=minOf(18*d,h*.26f)*(.12f+.88f*growth)
        if(depth<.5f)return
        val length=minOf(w*.44f,maxOf(22*d,w*(.20f+.22f*growth)))
        val l=b.left;val t=b.top
        val wave=if(live)sin(seed*1.7f)*.12f else 0f
        val save=canvas.save()
        if(side==1){canvas.translate(b.left+b.right,0f);canvas.scale(-1f,1f)}
        path.rewind();path.moveTo(l,t);path.lineTo(l+length,t)
        path.cubicTo(l+length*.96f,t+depth*.04f,l+length*.90f,t+depth*.24f,l+length*.80f,t+depth*.19f)
        path.cubicTo(l+length*.71f,t+depth*.12f,l+length*.68f,t+depth*(.60f+wave),l+length*.57f,t+depth*.46f)
        path.cubicTo(l+length*.45f,t+depth*.30f,l+length*.44f,t+depth*.95f,l+length*.31f,t+depth*.76f)
        path.cubicTo(l+length*.22f,t+depth*.63f,l+length*.16f,t+depth*(1.10f-wave),l,t+depth*.93f)
        path.close()
        ink(0xFF698BAB.toInt(),(alpha*.48f).toInt(),1.4f*d);canvas.drawPath(path,paint)
        ink(Color.WHITE,(alpha*.97f).toInt())
        matrix.setScale(1f,depth.coerceAtLeast(1f));matrix.postTranslate(0f,t)
        bankFill.setLocalMatrix(matrix);paint.shader=bankFill;canvas.drawPath(path,paint);paint.shader=null
        // A subtle crust highlight and tiny fixed ice crystals, clipped inside the snow.
        val snowClip=canvas.save();canvas.clipPath(path)
        ink(Color.WHITE,(alpha*.66f).toInt(),.75f*d)
        path.rewind();path.moveTo(l,t+depth*.20f)
        path.cubicTo(l+length*.18f,t+depth*.38f,l+length*.37f,t+depth*.11f,l+length*.64f,t+depth*.10f)
        canvas.drawPath(path,paint)
        for(i in 0..4) {
            val q=(i+.45f)/5f
            val px=l+length*q*.77f
            val py=t+depth*(.16f+(i*13%7)*.045f)
            ink(Color.WHITE,(alpha*.53f).toInt());canvas.drawCircle(px,py,.5f*d,paint)
        }
        canvas.restoreToCount(snowClip);canvas.restoreToCount(save)
    }
    fun drawSurfaceMotion(canvas:Canvas,b:RectF,d:Float,time:Long,mode:SceneMotion,alpha:Int,
        animateFlakes:Boolean=true,lastTouch:Long=-1L,touchX:Float=.5f,touchY:Float=.10f) {
        if(b.isEmpty||d<=0f)return
        val w=b.width();val h=b.height();val seed=(w/d).toInt().coerceAtLeast(0)%97
        val live=mode!=SceneMotion.STATIC
        if(live) recordWind(time,lastTouch,touchX,touchY)
        if(animateFlakes) falling(canvas,b,d,time,mode,alpha,false)
        if(h>=95*d && w>=150*d) {
            for(i in 0..15) {
                val f=(i+.5f)/16f
                val y=b.top+(5f+8f*sin(f*12.56637f))*d
                lamp(canvas,b.left+w*f,y,1.5f*d,i,if(live)WinterMotion.twinkle(time,i) else .72f,alpha)
            }
        }
        for(side in 0..1) {
            val sideSeed=seed+side*13
            val natural=WinterMotion.bank(time,-1L,sideSeed,live)
            if(live) updateBank(side,time,lastTouch,touchX,touchY)
            val growth=if(live)natural*banks[side].remaining else natural
            snowBank(canvas,b,d,alpha,growth,side,sideSeed,live)
            if(live) drawBankShowers(canvas,b,d,alpha,side,sideSeed,time,mode==SceneMotion.FULL)
        }
    }

    private fun updateBank(side: Int, time: Long, lastTouch: Long, touchX: Float, touchY: Float) {
        val proximity = if (side == 0) 1f - touchX else touchX
        val strength = ((proximity - .42f) / .58f).coerceIn(0f, 1f) * (1f - touchY / .48f).coerceIn(0f, 1f)
        val mass = banks[side].advance(time, lastTouch, strength)
        if (mass <= 0f || mass.isNaN()) return
        // Never restart an existing shower while the finger is moving.
        val slot = burstTimes[side].indexOfFirst { it < 0L || time - it >= WinterMotion.SHED_MS }
        if (slot < 0) return
        burstTimes[side][slot] = time
        burstMass[side][slot] = mass
        burstOrigin[side][slot] = if (side == 0) touchX else 1f - touchX
    }

    private fun drawBankShowers(
        canvas: Canvas,
        b: RectF,
        d: Float,
        alpha: Int,
        side: Int,
        seed: Int,
        time: Long,
        full: Boolean,
    ) {
        WinterMotion.shed(time, -1L, seed)?.let { p ->
            shedBurst(canvas, b, d, alpha, side, p, .65f, full, .16f)
        }
        for (slot in burstTimes[side].indices) {
            val start = burstTimes[side][slot]
            if (start < 0L) continue
            val age = time - start
            if (age in 0L..WinterMotion.SHED_MS) {
                shedBurst(
                    canvas, b, d, alpha, side, age.toFloat() / WinterMotion.SHED_MS,
                    burstMass[side][slot], full, burstOrigin[side][slot],
                )
            }
        }
    }

    // Small powder clusters peel away at staggered intervals, then accelerate
    // under gravity. Their trajectories remain fixed when new input arrives.
    private fun shedBurst(canvas:Canvas,b:RectF,d:Float,alpha:Int,side:Int,p:Float,
                          strength:Float,full:Boolean,originX:Float) {
        val w=b.width();val h=b.height()
        val count=if(full)8 else 4
        val sign=if(side==0)1f else -1f
        val edge=if(side==0)b.left else b.right
        for(i in 0 until count) {
            val delay=(i%5)*.065f
            val q=((p-delay)/(1f-delay)).coerceIn(0f,1f)
            if(p<=delay||q>=1f)continue
            val origin=w*(originX.coerceIn(.05f,.32f)+(i%4-1.5f)*.025f)
            val dx=sign*(origin+(2f+(i*11%13))*d*q-9f*d*q*q)
            val dy=minOf(12*d,h*.20f)+d*((2f+i%3)*q+(35f+(i%4)*13f)*q*q)
            val x=edge+dx;val y=b.top+dy
            if(x>=b.left&&x<=b.right&&y<=b.bottom) {
                val a=(alpha*strength*(1f-q*q)*minOf(1f,q*14f)*.93f).toInt()
                val r=(.60f+i%4*.48f)*d*(1f-.28f*q)
                ink(if(i%3==0)Color.WHITE else icy,a);canvas.drawCircle(x,y,r,paint)
                if(full&&i%4==0)canvas.drawCircle(x+r*.70f,y-r*.40f,r*.48f,paint)
            }
        }
    }
    private fun recordWind(time:Long,touch:Long,x:Float,y:Float) {
        if(touch<=lastWind||touch>time||time-touch>300L)return
        lastWind=touch
        val slot=windTimes.indexOfFirst { it<0L||time-it>=900L }
        if(slot>=0) {
            windTimes[slot]=touch
            windX[slot]=x
            windY[slot]=y
        }
    }

    private fun falling(canvas:Canvas,b:RectF,d:Float,time:Long,mode:SceneMotion,alpha:Int,background:Boolean) {
        val count=WinterMotion.flakes(mode,b.height()/d,background)
        val t=if(mode==SceneMotion.STATIC)0L else time
        val full=mode==SceneMotion.FULL
        val drifts = !background && mode != SceneMotion.STATIC
        for(i in 0 until count) {
            val p=WinterMotion.phase(t,i)
            flakePosition.set(b.left+b.width()*WinterMotion.x(i,p), b.top+b.height()*(-.05f+1.10f*p))
            val flutter=WinterMotion.flutter(t,i)
            val layer=i%5
            if(drifts && layer < 3) applyWind(flakePosition, b, d, t, layer)
            val opacity=when(layer){0->.92f;1,2->.62f;else->.30f}
            val a=(alpha*WinterMotion.alpha(p)*opacity*(.70f+.30f*flutter)).toInt()
            val r = d * flakeRadius(layer, i)
            val detailed = if (layer == 0) full else layer == 1 && i % 3 == 0
            val x = flakePosition.x
            val y = flakePosition.y
            if(detailed) {
                snowflake(canvas,x,y,r*(if(background)1.65f else 1.25f),a,WinterMotion.spin(t,i),flutter)
            } else {
                ink(icy,a);canvas.drawCircle(x,y,r,paint)
            }
        }
    }

    private fun flakeRadius(layer: Int, index: Int): Float = when (layer) {
        0 -> 2f + index % 3 * .65f
        1, 2 -> .95f + index % 4 * .33f
        else -> .35f + index % 4 * .20f
    }

    private fun applyWind(position: PointF, bounds: RectF, density: Float, time: Long, layer: Int) {
        val radius = 44f * density
        val radiusSquared = radius * radius
        val strength = if (layer == 0) 5f else 3f
        var dxTotal = 0f
        var dyTotal = 0f
        for (slot in windTimes.indices) {
            val age = (time - windTimes[slot]) / 1000f
            if (windTimes[slot] < 0L || age <= 0f || age >= .9f) continue
            val dx = position.x - (bounds.left + bounds.width() * windX[slot])
            val dy = position.y - (bounds.top + bounds.height() * windY[slot])
            val distanceSquared = dx * dx + dy * dy
            if (distanceSquared < radiusSquared) {
                val falloff = 1f - distanceSquared / radiusSquared
                val envelope = age * exp(-age * 5f) * (1f - age / .9f)
                val impulse = falloff * falloff * envelope * strength
                dxTotal += dx * impulse
                dyTotal += (dy + 9f * density) * impulse
            }
        }
        val maxOffset = 12f * density
        position.offset(dxTotal.coerceIn(-maxOffset, maxOffset), dyTotal.coerceIn(-maxOffset, maxOffset))
    }

    private fun lamp(canvas:Canvas,x:Float,y:Float,r:Float,i:Int,pulse:Float,alpha:Int) {
        val c=lamps[i%lamps.size]
        ink(c,(alpha*pulse*.19f).toInt());canvas.drawCircle(x,y,r*2.4f,paint)
        ink(c,(alpha*pulse).toInt());canvas.drawCircle(x,y,r,paint)
        ink(Color.WHITE,(alpha*pulse*.75f).toInt());canvas.drawCircle(x-r*.24f,y-r*.28f,r*.32f,paint)
    }
    fun drawSkyArt(canvas:Canvas,b:RectF,d:Float) {
        val w=b.width();val h=b.height()
        if(b.isEmpty)return
        ink(Color.WHITE,255);matrix.setScale(1f,h);matrix.postTranslate(0f,b.top);sky.setLocalMatrix(matrix)
        paint.shader=sky;canvas.drawRect(b,paint);paint.shader=null
        val mx=b.left+w*.79f;val my=b.top+h*.14f;val radius=minOf(w*.13f,h*.12f)
        glow(canvas,mx,my,radius*2.3f,210)
        ink(Color.WHITE,255);matrix.setScale(radius,radius);matrix.postTranslate(mx,my);moon.setLocalMatrix(matrix)
        paint.shader=moon;canvas.drawCircle(mx,my,radius,paint);paint.shader=null
        val save=canvas.save();path.rewind();path.addCircle(mx,my,radius,Path.Direction.CW);canvas.clipPath(path)
        for(i in 0..12) {
            val angle=i*2.39996f
            val dist=radius*(.18f+(i%5)*.14f)
            val x=mx+cos(angle)*dist;val y=my+sin(angle)*dist
            val rr=radius*(.065f+(i%4)*.045f)
            ink(0xFF947D65.toInt(),(27+i%4*9));canvas.drawCircle(x,y,rr,paint)
            ink(0xFFFFF4D0.toInt(),55,.65f*d);canvas.drawArc(x-rr,y-rr,x+rr,y+rr,20f,125f,false,paint)
        }
        canvas.restoreToCount(save)
        for(i in 0 until 68) {
            val x=b.left+w*((i*79+13)%997)/997f;val y=b.top+h*.47f*((i*137+31)%991)/991f
            ink(if(i%6==0)gold else icy,65+i%4*30);canvas.drawCircle(x,y,d*(if(i%9==0)1.25f else .55f),paint)
        }
        // Mountains and snow-covered firs sit behind the functional app content.
        for(layer in 0..1) {
            val base=b.top+h*(.39f+layer*.08f)
            path.rewind();path.moveTo(b.left,base)
            for(i in 0..8)path.lineTo(b.left+w*i/8f,base-h*(.035f+(i*37+layer*11)%13/100f))
            path.lineTo(b.right,b.bottom);path.lineTo(b.left,b.bottom);path.close()
            ink(if(layer==0)0xFF29405E.toInt() else 0xFF111F37.toInt(),255);canvas.drawPath(path,paint)
        }
        for(i in 0..6) {
            val x=b.left+w*(.03f+i*.17f);val y=b.top+h*.44f
            val hh=minOf(w*.14f,h*.15f)*(1f+i%3*.22f)
            fir(canvas,x,y,hh)
        }
        glow(canvas,b.left+w*.06f,b.top+h*.61f,w*.48f,120)
    }
    private fun fir(canvas:Canvas,x:Float,y:Float,h:Float) {
        for(j in 0..2) {
            val top=y-h+j*h*.24f;val half=h*(.18f+j*.09f)
            path.rewind();path.moveTo(x,top);path.lineTo(x-half,top+h*.45f);path.lineTo(x+half,top+h*.45f);path.close()
            ink(0xFF0C192C.toInt(),255);canvas.drawPath(path,paint)
            path.rewind();path.moveTo(x,top);path.lineTo(x-half*.82f,top+h*.36f)
            path.lineTo(x-half*.25f,top+h*.30f);path.lineTo(x+half*.75f,top+h*.38f);path.close()
            ink(0xFFBFD6EE.toInt(),185);canvas.drawPath(path,paint)
        }
    }
    fun drawSkyMotion(canvas:Canvas,b:RectF,d:Float,time:Long,mode:SceneMotion) {
        val w=b.width();val h=b.height();val live=mode!=SceneMotion.STATIC
        falling(canvas,b,d,time,mode,255,true)
        for(i in 0..13) {
            val x=b.left+w*((i*61+11)%97)/100f;val y=b.top+h*.39f*((i*43+7)%97)/100f
            val a=if(live)WinterMotion.twinkle(time,i) else .70f
            lamp(canvas,x,y,d*(if(i%5==0)1.5f else .9f),i,a,220)
            if(i%5==0){
                ink(gold,(a*170).toInt(),.55f*d)
                canvas.drawLine(x-3*d,y,x+3*d,y,paint)
                canvas.drawLine(x,y-3*d,x,y+3*d,paint)
            }
        }
        for(i in 0..11) {
            val x=b.left+w*.88f+sin(i*2.4f)*w*(.007f+i*.003f)
            val y=b.top+h*(.31f+i*.008f)
            lamp(canvas,x,y,1.3f*d,i,if(live)WinterMotion.twinkle(time,i+5) else .72f,230)
        }
        if(live) WinterMotion.flight(time)?.let { p ->
            val s=(w/360f).coerceAtMost(d*1.3f)*.76f
            val x=b.left-w*.60f+w*1.70f*p
            val y=b.top+h*.14f+s*12f+h*.045f*(.72f-p)
            sleigh(canvas,x,y,s,time)
        }
    }
    private fun flightSilhouette(canvas:Canvas,shape:Path) {
        ink(flightEdge,125,1.25f);canvas.drawPath(shape,paint)
        ink(flightInk,255);canvas.drawPath(shape,paint)
    }

    private fun flightLimb(canvas:Canvas,poses:Array<FloatArray>,x:Float,y:Float,phase:Float,far:Boolean) {
        val cycle=(phase%4f+4f)%4f
        val frame=cycle.toInt()
        val t=cycle-frame
        val a=poses[(frame+3)%4];val b=poses[frame]
        val c=poses[(frame+1)%4];val next=poses[(frame+2)%4]
        joints[0]=0f;joints[1]=-2f
        for(i in 0..5) {
            // Periodic Catmull-Rom interpolation keeps velocity continuous at pose boundaries.
            joints[i+2]=.5f*((2f*b[i])+(-a[i]+c[i])*t+
                (2f*a[i]-5f*b[i]+4f*c[i]-next[i])*t*t+
                (-a[i]+3f*b[i]-3f*c[i]+next[i])*t*t*t)
        }
        for(i in 0..3) {
            val before=(i-1).coerceAtLeast(0)*2
            val after=(i+1).coerceAtMost(3)*2
            val dx=joints[after]-joints[before];val dy=joints[after+1]-joints[before+1]
            val length=sqrt(dx*dx+dy*dy).coerceAtLeast(.1f)
            val width=halfWidths[i]*(if(far).83f else 1f)
            normals[i*2]=-dy/length*width
            normals[i*2+1]=dx/length*width
        }
        limb.rewind()
        limb.moveTo(joints[0]+normals[0],joints[1]+normals[1])
        for(i in 1..2) {
            val j=i*2
            limb.quadTo(joints[j]+normals[j],joints[j+1]+normals[j+1],
                (joints[j]+normals[j]+joints[j+2]+normals[j+2])*.5f,
                (joints[j+1]+normals[j+1]+joints[j+3]+normals[j+3])*.5f)
        }
        val hx=joints[6];val hy=joints[7]
        limb.quadTo(hx+normals[6],hy+normals[7],hx+2.1f,hy+1.5f)
        limb.quadTo(hx+3.2f,hy+1.1f,hx+2.1f,hy-.9f)
        limb.lineTo(hx-normals[6],hy-normals[7])
        for(i in 2 downTo 1) {
            val j=i*2
            limb.quadTo(joints[j]-normals[j],joints[j+1]-normals[j+1],
                (joints[j]-normals[j]+joints[j-2]-normals[j-2])*.5f,
                (joints[j+1]-normals[j+1]+joints[j-1]-normals[j-1])*.5f)
        }
        limb.lineTo(joints[0]-normals[0],joints[1]-normals[1]);limb.close()
        val save=canvas.save();canvas.translate(x,y)
        flightSilhouette(canvas,limb)
        canvas.restoreToCount(save)
    }

    private fun sleigh(canvas:Canvas,x:Float,y:Float,s:Float,time:Long) {
        val save=canvas.save();canvas.translate(x,y);canvas.scale(s,s)
        // One continuous harness, behind the silhouettes. Thin warm rim remains legible off the moon.
        ink(flightEdge,155,1.5f)
        path.rewind();path.moveTo(24f,-13f);path.quadTo(40f,-8f,55f,-15f)
        path.lineTo(102f,-19f);path.lineTo(149f,-23f)
        canvas.drawPath(path,paint)
        ink(flightInk,255,.85f);canvas.drawPath(path,paint)

        for(i in 0..2) {
            val phase=(time%960L).toFloat()/960f*4f+i*1.12f
            val lift=sin(phase*1.5707963f)
            val d=canvas.save()
            canvas.translate(55f+i*47f,-7f-i*4f+lift*1.5f)
            canvas.rotate(lift*2.8f)
            // Offset near/far and fore/hind timing: a gallop, not four rigid paddles.
            flightLimb(canvas,hindPoses,-8f,2f,phase+.46f,true)
            flightLimb(canvas,forePoses,9f,0f,phase+1.33f,true)
            flightLimb(canvas,hindPoses,-10f,2f,phase,false)
            flightLimb(canvas,forePoses,10f,0f,phase+.87f,false)
            flightSilhouette(canvas,deer)
            ink(flightEdge,145,2.6f);canvas.drawPath(antlers,paint)
            ink(flightInk,255,1.6f);canvas.drawPath(antlers,paint)
            canvas.restoreToCount(d)
        }

        // Sack and driver sit behind the high curved sidewall of the sleigh.
        flightSilhouette(canvas,giftSack)
        flightSilhouette(canvas,santa)
        flightSilhouette(canvas,sleighBody)
        // Strong silhouette runner, with a restrained golden glint rather than blinking bulbs.
        ink(flightInk,255,3.1f);canvas.drawPath(runner,paint)
        ink(gold,215,1.35f);canvas.drawPath(runner,paint)
        ink(gold,175,1.15f)
        path.rewind();path.moveTo(-21f,-15f)
        path.cubicTo(-15f,-5f,5f,-3f,15f,-9f)
        path.quadTo(24f,-15f,29f,-12f)
        canvas.drawPath(path,paint)
        canvas.restoreToCount(save)
    }
}
