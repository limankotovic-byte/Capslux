package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.kapsula.island.core.model.SakuraPetals
import dev.kapsula.island.core.model.SceneMotion

/** Called only after shell fill, inside the real rounded or morph contour. */
@Suppress("MagicNumber")
internal class SakuraPetalPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val petal = Path().apply {
        moveTo(0f,-1f)
        cubicTo(.75f,-.68f,.88f,.35f,0f,1f)
        cubicTo(-.65f,.55f,-.79f,-.40f,-.19f,-.90f)
        lineTo(0f,-.69f)
        close()
    }
    private val colors = intArrayOf(0xFFEDB0D8.toInt(),0xFFA8D8FF.toInt(),0xFFFFD0A6.toInt(),0xFFB49AEC.toInt())

    fun draw(canvas: Canvas,bounds: RectF,density: Float,time: Long,alpha: Int,reveal: Float,mode: SceneMotion) {
        val height = bounds.height()/density
        val count = SakuraPetals.surfaceCount(height,mode)
        for (i in 0 until count) {
            val p = SakuraPetals.phase(time,i)
            val x = bounds.left + bounds.width()*SakuraPetals.x(i,p)
            val y = bounds.top + bounds.height()*SakuraPetals.y(p)
            val size = (1.6f + (i%3)*.65f)*density*(if(height > 100f) 1.35f else 1f)
            paint.color = colors[i%colors.size]
            paint.alpha = (alpha*(.17f+(i%3)*.035f)*SakuraPetals.fade(p)*(.80f+.20f*reveal.coerceIn(0f,1f))).toInt()
            val save = canvas.save()
            canvas.translate(x,y)
            canvas.rotate(SakuraPetals.angle(i,p))
            canvas.scale(size,size)
            canvas.drawPath(petal,paint)
            canvas.restoreToCount(save)
        }
    }
}
