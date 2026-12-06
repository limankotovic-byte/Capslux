package dev.kapsula.island.core.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.RainMotion
import dev.kapsula.island.core.model.SceneMotion

/** Wet glass optical illusion, not a live blur/refraction pass. Shared sprite for every drop. */
@Suppress("MagicNumber","TooManyFunctions")
class RainPainter {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val matrix=Matrix()
    private val dst=RectF()
    private val path=Path()
    private val cyan=0xFFB9F8EF.toInt()
    private val ink=0xFFD5FCFF.toInt()
    private val orb=RadialGradient(0f,0f,1f,intArrayOf(0x66B4EDF3,0x235D84B9,0x005D84B9),null,Shader.TileMode.CLAMP)
    private val warm=RadialGradient(0f,0f,1f,
        intArrayOf(0x99EDC68B.toInt(),0x26EDC68B,0x00EDC68B),null,Shader.TileMode.CLAMP)
    private val violet=RadialGradient(0f,0f,1f,intArrayOf(0x70A5A3F6,0x20A5A3F6,0x00A5A3F6),null,Shader.TileMode.CLAMP)
    private val sky=LinearGradient(0f,0f,0f,1f,
        intArrayOf(0xFF0B212C.toInt(),0xFF06131D.toInt(),0xFF081321.toInt()),null,Shader.TileMode.CLAMP)
    private val streak=LinearGradient(0f,0f,0f,1f,0x00B9F8EF,0x70B9F8EF,Shader.TileMode.CLAMP)
    private val storm=RadialGradient(0f,0f,1f,intArrayOf(0xFF9AB7ED.toInt(),0x7090ACF2,0x0090ACF2),
        floatArrayOf(0f,.35f,1f),Shader.TileMode.CLAMP)
    private val bolt=Path()
    private fun color(c:Int,a:Int,stroke:Float=0f) {
        paint.shader=null;paint.color=c;paint.alpha=a.coerceIn(0,255)
        paint.style=if(stroke>0f) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth=stroke;paint.strokeCap=Paint.Cap.ROUND
    }
    private fun glow(c:Canvas,x:Float,y:Float,r:Float,shader:Shader,a:Int) {
        if(r<=0f)return
        color(Color.WHITE,a);matrix.setScale(r,r);matrix.postTranslate(x,y)
        shader.setLocalMatrix(matrix);paint.shader=shader;c.drawCircle(x,y,r,paint);paint.shader=null
    }
    fun drawDrop(c:Canvas,x:Float,y:Float,r:Float,stretch:Float,alpha:Int) {
        if(r<=0f || alpha<=0)return
        val h=r*1.42f*stretch
        dst.set(x-r*1.25f,y-h*1.2f,x+r*1.25f,y+h*1.2f)
        color(Color.WHITE,alpha)
        c.drawBitmap(dropSprite,null,dst,paint)
    }
    private fun still(c:Canvas,b:RectF,d:Float,a:Int,background:Boolean) {
        val w=b.width();val h=b.height()
        val count=if(background)28 else if(h<48*d)3 else if(h<100*d)5 else 12
        for(i in 0 until count) {
            val x=b.left+w*RainMotion.lane(i+2)
            val y=b.top+h*(.09f+((i*29+13)%83)/100f)
            val r=minOf(h*.11f,d*(if(i%5==0) .85f else 1.25f+(i*7%9)*.42f)*(if(background)1.35f else 1f))
            drawDrop(c,x,y,r,.72f+(i%4)*.08f,(a*(.48f+i%4*.11f)).toInt())
        }
    }
    fun drawSurfaceArt(c:Canvas,b:RectF,d:Float,a:Int,active:Boolean) {
        val w=b.width();val h=b.height();val u=minOf(w,h)
        if(u<1f)return
        glow(c,b.right-w*.10f,b.top+h*.04f,u*.80f,orb,(a*.62f).toInt())
        glow(c,b.left+w*.07f,b.bottom,u*1.05f,violet,(a*.42f).toInt())
        color(ink,(a*.20f).toInt(),.65f*d)
        c.drawCircle(b.right-u*.23f,b.top+u*.20f,u*.47f,paint)
        val n=if(h>90*d)7 else 2
        for(i in 0 until n) {
            val x=b.left+w*RainMotion.lane(i+5)
            val y=b.top+h*(.05f+(i%3)*.16f)
            val length=minOf(h*.70f,(18f+i%4*16f)*d)
            color(cyan,(a*(if(active).19f else .12f)).toInt(),.50f*d)
            path.rewind()
            path.moveTo(x,y)
            path.cubicTo(x+d,y+length*.25f,x-1.5f*d,y+length*.55f,x+.5f*d,y+length)
            c.drawPath(path,paint)
        }
        still(c,b,d,a,false)
    }
    fun drawMoving(c:Canvas,b:RectF,d:Float,time:Long,mode:SceneMotion,a:Int,background:Boolean=false) {
        if(b.isEmpty || d<=0f)return
        val n=RainMotion.count(mode,b.height()/d,background)
        for(i in 0 until n) {
            val p=RainMotion.phase(time,i)
            val y=b.top+b.height()*RainMotion.travel(p)
            val x=b.left+b.width()*RainMotion.lane(i)+d*RainMotion.drift(p,i)
            val alpha=(a*RainMotion.opacity(p)*.92f).toInt()
            if(alpha<=0)continue
            val r=minOf(b.height()*.12f,d*(2.1f+(i%4)*.8f)*(if(background)1.25f else 1f))
            val length=minOf(b.height()*.34f,68*d)*RainMotion.trail(p)
            val tail=x-d*RainMotion.drift((p-.10f).coerceAtLeast(0f),i)*.7f
            path.rewind()
            path.moveTo(tail,y-length)
            path.cubicTo(tail+d*.9f,y-length*.72f,x-d*.6f,y-length*.28f,x,y)
            color(ink,(alpha*.66f).toInt(),.58f*d)
            matrix.setScale(1f,length.coerceAtLeast(1f));matrix.postTranslate(0f,y-length)
            streak.setLocalMatrix(matrix);paint.shader=streak
            c.drawPath(path,paint);paint.shader=null
            drawDrop(c,x,y,r,RainMotion.stretch(p),alpha)
        }
    }
    /** Distant lightning stays in the scene behind text and never on controls. */
    fun drawStorm(c:Canvas,b:RectF,d:Float,time:Long,mode:SceneMotion) {
        val intensity=RainMotion.stormGlow(time,mode)
        if(intensity<=0f || b.isEmpty)return
        val w=b.width();val h=b.height()
        val x=b.left+w*.78f;val y=b.top+h*.16f
        val unit=minOf(w,h)
        glow(c,x,y,unit*.45f,storm,(intensity*255f).toInt())
        bolt.rewind()
        bolt.moveTo(x-unit*.08f,y-unit*.12f)
        bolt.lineTo(x-unit*.025f,y-unit*.035f)
        bolt.lineTo(x+unit*.005f,y-unit*.055f)
        bolt.lineTo(x+unit*.045f,y+unit*.055f)
        bolt.moveTo(x-unit*.025f,y-unit*.035f)
        bolt.lineTo(x-unit*.085f,y+unit*.025f)
        color(0xFFC5D9FF.toInt(),(intensity*155f).toInt(),.8f*d)
        c.drawPath(bolt,paint)
    }
    fun drawSkyArt(c:Canvas,b:RectF,d:Float) {
        if(b.isEmpty)return
        val w=b.width();val h=b.height()
        color(Color.WHITE,255);matrix.setScale(1f,h);matrix.postTranslate(0f,b.top)
        sky.setLocalMatrix(matrix);paint.shader=sky;c.drawRect(b,paint);paint.shader=null
        for(i in 0..10) {
            val x=b.left+w*i/10f
            val y=b.top+h*(.10f+(i*31%17)*.014f)
            color(0xFF060F1B.toInt(),125)
            c.drawRect(x,y,x+w*.075f,b.top+h*.37f,paint)
        }
        glow(c,b.left+w*.85f,b.top+h*.19f,w*.24f,orb,255)
        glow(c,b.left+w*.20f,b.top+h*.28f,w*.18f,warm,220)
        glow(c,b.left+w*.52f,b.top+h*.21f,w*.14f,violet,200)
        glow(c,b.left+w*.91f,b.top+h*.64f,w*.39f,violet,180)
        glow(c,b.left+w*.04f,b.top+h*.75f,w*.38f,orb,170)
        for(i in 0..17) {
            val x=b.left+w*((i*37+11)%97)/100f
            val y=b.top+h*(.14f+(i*29%26)*.010f)
            glow(c,x,y,d*(3f+(i%4)*3f),if(i%3==0)warm else orb,170)
        }
        for(i in 0..29) {
            val x=b.left+w*((i*43+7)%99)/100f
            val y=b.top+h*((i*61)%97)/100f
            color(0xFFABD9E8.toInt(),35,.55f*d)
            c.drawLine(x,y,x-1.3f*d,y+(9+i%6*3)*d,paint)
        }
        still(c,b,d,255,true)
    }

    companion object {
        // 48×64, about 12 KiB, generated once and never regenerated per frame.
        private val dropSprite:Bitmap by lazy {
            val bmp=Bitmap.createBitmap(48,64,Bitmap.Config.ARGB_8888)
            val c=Canvas(bmp);val p=Paint(Paint.ANTI_ALIAS_FLAG)
            val shape=Path().apply {
                moveTo(24f,5f);cubicTo(37f,6f,42f,23f,42f,35f)
                cubicTo(42f,50f,34f,57f,23f,57f)
                cubicTo(11f,57f,5f,47f,6f,33f)
                cubicTo(7f,20f,13f,5f,24f,5f);close()
            }
            p.color=0x48021627;c.save();c.translate(1.4f,2.8f);c.drawPath(shape,p);c.restore()
            p.color=Color.WHITE
            p.shader=RadialGradient(23f,28f,31f,
                intArrayOf(0x127CC3D9,0x307CC3D9,0xAA061A2A.toInt()),
                floatArrayOf(0f,.53f,1f),Shader.TileMode.CLAMP)
            c.drawPath(shape,p);p.shader=null
            val save=c.save();c.clipPath(shape)
            p.shader=RadialGradient(23f,51f,21f,
                intArrayOf(0xB0B8F2F5.toInt(),0x28B8F2F5,0x00B8F2F5),null,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,48f,64f,p);p.shader=null
            p.shader=RadialGradient(16f,15f,12f,
                intArrayOf(0xF0F1FFFF.toInt(),0x66F1FFFF,0x00F1FFFF),null,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,48f,64f,p);p.shader=null
            p.color=0xC0F1FFFF.toInt();c.drawOval(12f,11f,18f,16f,p)
            p.color=0x70D9FCFF;c.drawOval(30f,43f,34f,48f,p)
            c.restoreToCount(save)
            p.style=Paint.Style.STROKE;p.strokeWidth=1.1f;p.color=0x558AE0E8;c.drawPath(shape,p)
            p.strokeWidth=1.6f;p.color=0x99DCFFFF.toInt();c.drawArc(8f,16f,40f,55f,23f,137f,false,p)
            bmp
        }
    }
}
