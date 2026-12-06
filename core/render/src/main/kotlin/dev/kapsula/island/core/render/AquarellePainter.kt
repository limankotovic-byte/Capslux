@file:Suppress("MagicNumber")
package dev.kapsula.island.core.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.roundToInt
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Original high-resolution pigment, built only on first use and shared across surfaces. */
object AquarelleTexture {
    private val image: Bitmap? by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        runCatching { PigmentArtwork().render() }.getOrNull()
    }
    @Suppress("UNUSED_PARAMETER")
    fun install(context: Context) = Unit
    internal fun bitmap(): Bitmap? = image
}

private class PigmentArtwork {
    private val random = Random(81725)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val matrix = Matrix()
    private val colors = intArrayOf(
        0xFFB0E7E3.toInt(), 0xFF52B9CB.toInt(), 0xFF167F9E.toInt(),
        0xFF15527A.toInt(), 0xFF193866.toInt(), 0xFF416EA9.toInt(),
        0xFF6D71BA.toInt(), 0xFF9D85CF.toInt(), 0xFF713D91.toInt(),
        0xFFB64899.toInt(), 0xFFD367AA.toInt(), 0xFFE77D9D.toInt(),
        0xFFF3A38F.toInt(), 0xFFFFC9A2.toInt(), 0xFFF8CE89.toInt(),
        0xFFC07BBC.toInt(), 0xFF6555A4.toInt(),
    )

    fun render(): Bitmap {
        val bitmap = Bitmap.createBitmap(2304, 1024, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.scale(bitmap.width / 1000f, bitmap.height / 444f)
        paint.shader = LinearGradient(
            0f, 60f, 1000f, 390f, colors,
            null, Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, 1000f, 444f, paint)
        paint.shader = null
        paintWashes(c, 92, fine = false)
        paintWashes(c, 94, fine = true)
        paintGranules(c)
        paintGold(c)
        return bitmap
    }

    private fun pigmentIndex(x: Float, y: Float): Int =
        ((x + (y - 222f) * .62f) / 1000f * colors.lastIndex)
            .roundToInt().coerceIn(0, colors.lastIndex)

    private fun paintWashes(canvas: Canvas, count: Int, fine: Boolean) {
        for (i in 0 until count) {
            val x = random.nextFloat() * 1240f - 120f
            val y = random.nextFloat() * 564f - 60f
            val band = pigmentIndex(x, y)
            val offset = if (fine) random.nextInt(-3, 4) else random.nextInt(-2, 3)
            val pigment = colors[(band + offset).coerceIn(0, colors.lastIndex)]
            val radius = if (fine) 24f + random.nextFloat() * 95f else 64f + random.nextFloat() * 139f
            val ratio = if (fine) .12f + random.nextFloat() * .23f else .22f + random.nextFloat() * .37f
            val saved = canvas.save()
            canvas.translate(x, y)
            canvas.rotate(-30f + random.nextFloat() * 18f)
            val opacity = if (fine) 45 + random.nextInt(108) else 40 + random.nextInt(110)
            wash(canvas, radius, radius * ratio, pigment, opacity)
            canvas.restoreToCount(saved)
        }
    }

    private fun paintGranules(canvas: Canvas) {
        for (i in 0 until 32000) {
            val x = random.nextFloat() * 1000f
            val y = random.nextFloat() * 444f
            val band = pigmentIndex(x, y)
            paint.color = if (i % 5 == 0) 0xFFFFE7D1.toInt() else colors[band]
            paint.alpha = 10 + random.nextInt(42)
            canvas.drawCircle(x, y, .16f + random.nextFloat() * .79f, paint)
        }
    }

    private fun paintGold(canvas: Canvas) {
        for (i in 0 until 86) {
            val x = random.nextFloat() * 1000f
            val y = random.nextFloat() * 444f
            val r = if (i % 16 == 0) 4.8f else .45f + random.nextFloat() * 2.6f
            paint.color = if (i % 3 == 0) 0xFFE7B25F.toInt() else 0xFFFFD899.toInt()
            paint.alpha = 95 + random.nextInt(130)
            if (i % 5 == 0) {
                path.rewind()
                path.moveTo(x - r, y + r * .25f)
                path.lineTo(x - r * .28f, y - r * .64f)
                path.lineTo(x + r * .8f, y - r * .43f)
                path.lineTo(x + r, y + r * .12f)
                path.lineTo(x + r * .12f, y + r * .58f)
                path.close()
                canvas.drawPath(path, paint)
            } else {
                canvas.drawOval(x - r, y - r * .55f, x + r, y + r * .55f, paint)
            }
            paint.color = 0xFFFFF0C8.toInt()
            paint.alpha = 155
            canvas.drawCircle(x - r * .25f, y - r * .2f, r * .22f, paint)
        }
    }

    private fun wash(canvas: Canvas, rx: Float, ry: Float, pigment: Int, alpha: Int) {
        val points=64
        val radii=FloatArray(points) { .76f+random.nextFloat()*.34f }
        val xs=FloatArray(points) { cos(it*6.2831855f/points)*rx*radii[it] }
        val ys=FloatArray(points) { sin(it*6.2831855f/points)*ry*radii[it] }
        path.rewind()
        path.moveTo((xs.last()+xs[0])*.5f,(ys.last()+ys[0])*.5f)
        for(i in 0 until points) {
            val j=(i+1)%points
            path.quadTo(xs[i],ys[i],(xs[i]+xs[j])*.5f,(ys[i]+ys[j])*.5f)
        }
        path.close()
        paint.style=Paint.Style.FILL
        paint.color=pigment
        paint.alpha=alpha
        canvas.drawPath(path,paint)
        val edge=RadialGradient(0f,0f,rx,
            intArrayOf(pigment and 0x00FFFFFF,pigment and 0x00FFFFFF,
                (pigment and 0x00FFFFFF) or (100 shl 24)),
            floatArrayOf(0f,.50f,1f),Shader.TileMode.CLAMP)
        matrix.setScale(1f,ry/rx)
        edge.setLocalMatrix(matrix)
        paint.shader=edge
        paint.alpha=alpha
        canvas.drawPath(path,paint)
        paint.shader=null
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=.45f
        paint.alpha=alpha/3
        canvas.drawPath(path,paint)
        paint.style=Paint.Style.FILL
    }
}

/** Original watercolor pigment beneath independent optical highlights. No continuous clock. */
@Suppress("TooManyFunctions")
class AquarellePainter {
    enum class Kind(val shade: Float) {
        ART(.04f), BACKDROP(.54f), CARD(.50f), ICON(.35f), CAPSULE(.73f), HERO(.11f), OFF(.86f),
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val target = RectF()
    private val matrix = Matrix()
    private val fallback = LinearGradient(0f,0f,1f,1f,
        intArrayOf(0xFF12668F.toInt(),0xFF436AB2.toInt(),0xFF8D3592.toInt(),0xFFE4809A.toInt(),0xFFE8AD6B.toInt()),
        null, Shader.TileMode.CLAMP)
    private val glaze = LinearGradient(0f,0f,0f,1f,
        intArrayOf(0x8BFFFFFF.toInt(),0x16D8F7FF,0x00FFFFFF,0x00FFFFFF,0x32FFC9ED),
        floatArrayOf(0f,.09f,.24f,.79f,1f), Shader.TileMode.CLAMP)
    private val inkSpot = RadialGradient(0f,0f,1f,
        intArrayOf(0xA009142B.toInt(),0x6B09142B,0x0009142B),
        floatArrayOf(0f,.45f,1f),Shader.TileMode.CLAMP)

    fun draw(canvas: Canvas,bounds: RectF,kind: Kind,alpha: Int,variant: Int = 0) {
        val w=bounds.width()
        val h=bounds.height()
        if(w<1f || h<1f || alpha<=0)return
        val opacity=alpha.coerceIn(0,255)
        val saved=canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left,bounds.top)
        paint.style=Paint.Style.FILL
        drawPigment(canvas,w,h,opacity,variant)
        paint.shader=null
        paint.color=0xFF10182F.toInt()
        paint.alpha=(opacity*kind.shade).toInt()
        canvas.drawRect(0f,0f,w,h,paint)
        if(kind == Kind.ICON) {
            matrix.setScale(w*.54f,h*.54f)
            matrix.postTranslate(w*.5f,h*.5f)
            inkSpot.setLocalMatrix(matrix)
            paint.shader=inkSpot
            paint.alpha=opacity
            canvas.drawRect(0f,0f,w,h,paint)
            paint.shader=null
        }
        if(kind != Kind.ART && kind != Kind.BACKDROP) {
            matrix.setScale(w,h)
            glaze.setLocalMatrix(matrix)
            paint.shader=glaze
            paint.alpha=(opacity*if(kind == Kind.OFF).18f else .70f).toInt()
            canvas.drawRect(0f,0f,w,h,paint)
            paint.shader=null
        }
        canvas.restoreToCount(saved)
    }

    private fun drawPigment(canvas: Canvas,w: Float,h: Float,alpha: Int,variant: Int) {
        val bitmap=AquarelleTexture.bitmap()
        if(bitmap == null) {
            matrix.setScale(w,h)
            fallback.setLocalMatrix(matrix)
            paint.shader=fallback
            paint.alpha=alpha
            canvas.drawRect(0f,0f,w,h,paint)
            paint.shader=null
            return
        }
        // Portrait uses the same painting turned ninety degrees rather than
        // stretching a horizontal brush stroke. Cards crop an aspect-correct area.
        val portrait=h>w*1.45f
        val dw=if(portrait)h else w
        val dh=if(portrait)w else h
        val bw=bitmap.width
        val bh=bitmap.height
        val aspect=dw/dh
        val cropW=minOf(bw.toFloat(),bh*aspect).roundToInt().coerceIn(1,bw)
        val cropH=minOf(bh.toFloat(),bw/aspect).roundToInt().coerceIn(1,bh)
        val bias=if(variant==0).5f else ((variant and 0x7fffffff)%101)/100f
        val left=((bw-cropW)*bias).roundToInt()
        val top=(bh-cropH)/2
        source.set(left,top,left+cropW,top+cropH)
        target.set(-dw*.5f,-dh*.5f,dw*.5f,dh*.5f)
        val saved=canvas.save()
        canvas.translate(w*.5f,h*.5f)
        if(portrait)canvas.rotate(90f)
        paint.shader=null
        paint.color=Color.WHITE
        paint.alpha=alpha
        canvas.drawBitmap(bitmap,source,target,paint)
        canvas.restoreToCount(saved)
    }
}
