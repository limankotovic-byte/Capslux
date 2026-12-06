@file:Suppress("MagicNumber")
package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.PurrMotion
import dev.kapsula.island.core.model.SceneMotion

/** Hand-drawn dark cat silhouette with soft spectral edge lighting and a fluttering butterfly. */
@Suppress("TooManyFunctions", "LongParameterList")
internal class PurrVignettePainter {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin=Paint.Join.ROUND
        strokeCap=Paint.Cap.ROUND
    }
    private val outline=LinearGradient(0f,0f,1f,1f,
        intArrayOf(0xFFFFD2A3.toInt(),0xFFE0B1FF.toInt(),0xFF79DFFF.toInt(),0xFFAE82F1.toInt()),
        null,Shader.TileMode.CLAMP)
    private val silhouette=LinearGradient(0f,0f,1f,1f,
        0xFF27213D.toInt(),0xFF0E1027.toInt(),Shader.TileMode.CLAMP)
    private val sitting=Path().apply {
        moveTo(.39f,.92f)
        cubicTo(.31f,.87f,.37f,.83f,.46f,.80f)
        cubicTo(.42f,.71f,.44f,.65f,.48f,.57f)
        cubicTo(.50f,.53f,.45f,.47f,.41f,.41f)
        cubicTo(.34f,.31f,.30f,.25f,.26f,.20f)
        cubicTo(.22f,.14f,.25f,.10f,.29f,.13f)
        cubicTo(.33f,.17f,.38f,.23f,.42f,.27f)
        lineTo(.47f,.21f)
        lineTo(.50f,.13f)
        quadTo(.54f,.15f,.59f,.22f)
        quadTo(.65f,.19f,.70f,.22f)
        lineTo(.77f,.14f)
        quadTo(.80f,.20f,.78f,.30f)
        cubicTo(.80f,.36f,.75f,.42f,.69f,.45f)
        cubicTo(.68f,.56f,.79f,.60f,.81f,.72f)
        cubicTo(.86f,.87f,.76f,.91f,.68f,.91f)
        quadTo(.62f,.96f,.54f,.93f)
        close()
    }
    private val tail=Path().apply {
        moveTo(.72f,.88f)
        cubicTo(.91f,.87f,.96f,.77f,.93f,.67f)
        cubicTo(.90f,.61f,.86f,.59f,.88f,.55f)
        cubicTo(.94f,.51f,1.00f,.64f,.99f,.73f)
        cubicTo(.98f,.89f,.88f,.96f,.73f,.95f)
        close()
    }
    private val stretchCat=Path().apply {
        moveTo(.38f,.95f)
        quadTo(.33f,.91f,.39f,.87f)
        cubicTo(.42f,.74f,.48f,.59f,.48f,.47f)
        quadTo(.41f,.43f,.35f,.35f)
        cubicTo(.27f,.25f,.19f,.19f,.15f,.10f)
        quadTo(.13f,.05f,.18f,.04f)
        quadTo(.22f,.04f,.25f,.10f)
        lineTo(.45f,.26f)
        lineTo(.46f,.17f)
        quadTo(.51f,.16f,.55f,.22f)
        quadTo(.60f,.19f,.65f,.22f)
        lineTo(.73f,.15f)
        quadTo(.77f,.22f,.75f,.29f)
        lineTo(.86f,.15f)
        quadTo(.91f,.09f,.95f,.13f)
        quadTo(.98f,.16f,.94f,.22f)
        cubicTo(.89f,.32f,.78f,.41f,.72f,.45f)
        cubicTo(.73f,.58f,.68f,.72f,.67f,.84f)
        quadTo(.76f,.90f,.70f,.94f)
        lineTo(.57f,.94f)
        lineTo(.53f,.79f)
        lineTo(.50f,.95f)
        close()
    }
    private val stretchTail=Path().apply {
        moveTo(.65f,.75f)
        cubicTo(.93f,.84f,.99f,.63f,.91f,.55f)
        cubicTo(.87f,.52f,.85f,.47f,.90f,.46f)
        cubicTo(1.03f,.52f,1.01f,.76f,.84f,.81f)
        quadTo(.74f,.86f,.65f,.81f)
        close()
    }
    private val inner=Path().apply {
        moveTo(.49f,.58f)
        cubicTo(.54f,.69f,.48f,.79f,.47f,.86f)
        moveTo(.68f,.69f)
        cubicTo(.75f,.72f,.74f,.81f,.66f,.86f)
        moveTo(.51f,.20f);lineTo(.52f,.25f)
        moveTo(.74f,.20f);lineTo(.70f,.26f)
    }
    private val wing=Path().apply {
        moveTo(0f,0f)
        cubicTo(-.17f,-.65f,-.90f,-1.15f,-.90f,-.30f)
        cubicTo(-.89f,.07f,-.42f,.12f,0f,0f)
        cubicTo(-.78f,.03f,-.65f,.68f,-.25f,.48f)
        quadTo(-.08f,.34f,0f,0f)
    }
    private val grass=Path()

    fun draw(canvas: Canvas,bounds: RectF,density: Float,time: Long,mode: SceneMotion,
        alpha: Int,featured: Boolean,stretch: Boolean) {
        if(bounds.isEmpty || density<=0f || alpha<=0)return
        val h=minOf(bounds.height()*.86f, (if(featured)104f else 77f)*density)
        val w=h*.90f
        if(w<22f*density)return
        val saved=canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.right-w-(if(featured)12f else 5f)*density,bounds.bottom-h-3f*density)
        canvas.scale(w,h)
        if(featured) drawGrass(canvas,alpha)
        drawShape(canvas,if(stretch)stretchTail else tail,alpha)
        drawShape(canvas,if(stretch)stretchCat else sitting,alpha)
        if(!stretch) {
            paint.shader=outline;paint.style=Paint.Style.STROKE
            paint.strokeWidth=.008f;paint.alpha=(alpha*.61f).toInt()
            canvas.drawPath(inner,paint)
        }
        val phase=if(mode==SceneMotion.STATIC)0f else PurrMotion.breathe(time*3)
        drawButterfly(canvas,if(stretch).22f else .24f,.075f,phase,alpha)
        paint.shader=null
        canvas.restoreToCount(saved)
    }

    private fun drawShape(canvas:Canvas,path:Path,alpha:Int) {
        paint.style=Paint.Style.FILL;paint.shader=silhouette;paint.alpha=(alpha*.75f).toInt()
        canvas.drawPath(path,paint)
        paint.style=Paint.Style.STROKE;paint.shader=outline
        paint.strokeWidth=.052f;paint.alpha=(alpha*.10f).toInt();canvas.drawPath(path,paint)
        paint.strokeWidth=.024f;paint.alpha=(alpha*.25f).toInt();canvas.drawPath(path,paint)
        paint.strokeWidth=.009f;paint.alpha=(alpha*.94f).toInt();canvas.drawPath(path,paint)
    }

    private fun drawButterfly(canvas:Canvas,x:Float,y:Float,phase:Float,alpha:Int) {
        val saved=canvas.save()
        canvas.translate(x+phase*.015f,y+phase*.026f)
        canvas.rotate(-27f+phase*9f)
        canvas.scale(.105f,.105f)
        paint.shader=null;paint.color=0xFFFFCD91.toInt()
        paint.style=Paint.Style.STROKE;paint.strokeWidth=.14f;paint.alpha=(alpha*.24f).toInt()
        for(i in 0..1) {
            val wingSave=canvas.save()
            canvas.scale((if(i==0)1f else -1f)*(.78f+.22f*phase),1f)
            canvas.drawPath(wing,paint)
            canvas.restoreToCount(wingSave)
        }
        paint.strokeWidth=.045f;paint.alpha=alpha.coerceIn(0,255)
        for(i in 0..1) {
            val wingSave=canvas.save()
            canvas.scale((if(i==0)1f else -1f)*(.78f+.22f*phase),1f)
            canvas.drawPath(wing,paint)
            canvas.restoreToCount(wingSave)
        }
        canvas.drawLine(0f,-.43f,0f,.35f,paint)
        canvas.drawLine(0f,-.43f,-.22f,-.64f,paint)
        canvas.drawLine(0f,-.43f,.22f,-.64f,paint)
        canvas.restoreToCount(saved)
    }

    private fun drawGrass(canvas:Canvas,alpha:Int) {
        paint.shader=outline;paint.style=Paint.Style.STROKE
        paint.strokeWidth=.009f;paint.alpha=(alpha*.55f).toInt()
        for(i in 0..7) {
            val x=.04f+i*.11f
            grass.rewind();grass.moveTo(x,.99f)
            grass.quadTo(x-.03f,.88f,x+(if(i%2==0)-.13f else .08f),.77f+(i%3)*.04f)
            canvas.drawPath(grass,paint)
        }
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=Color.WHITE
        paint.alpha=(alpha*.64f).toInt()
        for(i in 0..7) canvas.drawCircle(.08f+(i*37%89)/100f,.11f+(i*53%77)/100f,.008f,paint)
    }
}
