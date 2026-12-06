package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Matrix
import android.graphics.RectF
import dev.kapsula.island.core.model.SakuraOrnament

/** Reuses paths, shaders and matrix inside the shell's existing clip. No bitmap or extra frame clock. */
@Suppress("MagicNumber")
internal class SakuraGlassPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val matrix = Matrix()
    private val orb = RadialGradient(0f,0f,1f,intArrayOf(0x55EDB0D8,0x249D86D6,0x009D86D6),null,Shader.TileMode.CLAMP)
    private val cool = RadialGradient(0f,0f,1f,0x44A8D8FF,0x00A8D8FF,Shader.TileMode.CLAMP)
    private val branchPaths = SakuraOrnament.branches.map { c ->
        Path().apply { moveTo(c.x,c.y); cubicTo(c.c1x,c.c1y,c.c2x,c.c2y,c.endX,c.endY) } to c.width
    }
    private val flower = Path().apply {
        moveTo(0f,.06f); cubicTo(-.47f,-.20f,-.48f,-.75f,-.14f,-.91f)
        lineTo(0f,-.76f); lineTo(.14f,-.91f)
        cubicTo(.48f,-.75f,.47f,-.20f,0f,.06f); close()
    }
    fun draw(canvas: Canvas,b: RectF,density: Float,alpha: Int) {
        val w=b.width(); val h=b.height(); val unit=minOf(w,h)
        if (unit<8f*density) return
        paint.style=Paint.Style.FILL
        paint.color=android.graphics.Color.WHITE
        paint.alpha=alpha
        matrix.setScale(unit*.75f,unit*.75f)
        matrix.postTranslate(b.left+w*.86f,b.top+h*.23f)
        orb.setLocalMatrix(matrix); paint.shader=orb
        canvas.drawRect(b,paint)
        matrix.setScale(unit*.9f,unit*.9f)
        matrix.postTranslate(b.left+w*.14f,b.bottom)
        cool.setLocalMatrix(matrix); paint.shader=cool
        canvas.drawRect(b,paint); paint.shader=null
        paint.color=0xFFDBC2F0.toInt(); paint.alpha=(alpha*.24f).toInt()
        paint.style=Paint.Style.STROKE; paint.strokeWidth=.65f*density
        canvas.drawCircle(b.left+w*.88f,b.top+h*.24f,unit*.55f,paint)
        val count=if(unit>=80f*density) 10 else 4
        for(i in 0 until count) {
            val n=i.toFloat()
            path.rewind()
            path.moveTo(b.left-w*.12f,b.top+h*(.69f+n*.045f))
            path.cubicTo(b.left+w*.21f,b.top+h*(1.12f+n*.025f),
                b.left+w*.49f,b.top+h*(.20f+n*.046f),b.left+w*1.12f,b.top+h*(.56f+n*.043f))
            paint.color=if(i%3==0) 0xFFA8D8FF.toInt() else 0xFFB49AEC.toInt()
            paint.alpha=(alpha*.20f).toInt()
            canvas.drawPath(path,paint)
        }
        paint.style=Paint.Style.FILL
        for(i in 0 until (if(unit>=80f*density) 18 else 5)) {
            paint.color=if(i%3==0) 0xFFFFD0A6.toInt() else 0xFFD9C5FF.toInt()
            paint.alpha=(alpha*.22f).toInt()
            canvas.drawCircle(b.left+w*((i*73+19)%97)/100f,b.top+h*((i*47+13)%97)/100f,
                density*(if(i%5==0) 1.1f else .55f),paint)
        }
        if (h<86f*density || w<136f*density) return
        val scale=minOf(w*.44f,h*.86f)
        val save=canvas.save()
        canvas.translate(b.right-scale*.96f,b.top+h*.04f); canvas.scale(scale,scale)
        paint.style=Paint.Style.STROKE
        for((line,width) in branchPaths) {
            paint.color=0xFFB980A1.toInt();paint.alpha=(alpha*.39f).toInt();paint.strokeWidth=width
            canvas.drawPath(line,paint)
        }
        paint.style=Paint.Style.FILL
        for(f in SakuraOrnament.blossoms) {
            val blossom=canvas.save()
            canvas.translate(f.x,f.y);canvas.scale(f.radius,f.radius)
            canvas.rotate(f.angle)
            paint.color=0xFFF4B9D7.toInt();paint.alpha=(alpha*.44f).toInt()
            repeat(5) { canvas.drawPath(flower,paint);canvas.rotate(72f) }
            paint.color=0xFFFFD0A6.toInt();paint.alpha=(alpha*.62f).toInt()
            canvas.drawCircle(0f,0f,.13f,paint)
            canvas.restoreToCount(blossom)
        }
        canvas.restoreToCount(save)
    }
}
