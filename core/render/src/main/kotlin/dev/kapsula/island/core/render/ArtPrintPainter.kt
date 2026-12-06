package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.StudioMaterial
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Original static print artwork shared by the menu, gallery and native overlay. */
@Suppress("MagicNumber", "TooManyFunctions", "LongParameterList")
class ArtPrintPainter {
    enum class Kind { BACKDROP, CARD, CAPSULE, MOTIF }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val paperCut by lazy { PaperDimensionPainter() }
    private val paper = 0xFFF1DFC3.toInt()
    private val ink = 0xFF27231F.toInt()
    private val red = 0xFFB93625.toInt()
    private val mustard = 0xFFDA961D.toInt()
    private val cream = 0xFFF3DAB0.toInt()
    private val shadow = 0xFF2C211B.toInt()
    private val tile = RectF()
    private val paperGradient = LinearGradient(0f, 0f, 1f, 1f, 0xFFFFF0D9.toInt(), paper, Shader.TileMode.CLAMP)
    private val darkGradient = LinearGradient(0f, 0f, 1f, 1f, shadow, 0xFF171512.toInt(), Shader.TileMode.CLAMP)
    private val lacquerGradient = LinearGradient(0f, 0f, 1f, 1f, ink, 0xFF090909.toInt(), Shader.TileMode.CLAMP)
    private val gradientMatrix = android.graphics.Matrix()

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        material: StudioMaterial,
        kind: Kind,
        alpha: Int,
        accent: Boolean = false,
    ) {
        if (bounds.isEmpty || alpha <= 0 || !material.artPrint) return
        if (material == StudioMaterial.PAPER_CUT) {
            paperCut.draw(canvas, bounds, kind, alpha, accent)
            return
        }
        val save = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left, bounds.top)
        val unit = bounds.width() / 100f
        val h = bounds.height() / unit
        canvas.scale(unit, unit)
        if (material == StudioMaterial.SUMI) {
            sumi(canvas, h, kind, alpha, accent)
        } else {
            bauhaus(canvas, h, kind, alpha, accent)
        }
        canvas.restoreToCount(save)
    }

    private fun color(value: Int, alpha: Int) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = value
        paint.alpha = alpha.coerceIn(0, 255)
    }

    private fun gradient(canvas: Canvas, h: Float, top: Int, alpha: Int) {
        color(Color.WHITE, alpha)
        val shader = when (top) {
            ink -> lacquerGradient
            shadow -> darkGradient
            else -> paperGradient
        }
        gradientMatrix.setScale(100f, h.coerceAtLeast(.01f))
        shader.setLocalMatrix(gradientMatrix)
        paint.shader = shader
        canvas.drawRect(0f, 0f, 100f, h, paint)
        paint.shader = null
    }

    private fun sumi(canvas: Canvas, h: Float, kind: Kind, alpha: Int, accent: Boolean) {
        if (kind == Kind.CAPSULE) {
            gradient(canvas, h, ink, alpha)
            brush(canvas, h, cream, alpha / 4)
            return
        }
        if (kind != Kind.MOTIF) gradient(canvas, h, paper, alpha)
        if (kind == Kind.BACKDROP || kind == Kind.MOTIF) {
            landscape(canvas, h, alpha)
            blossom(canvas, 2f, h * .04f, min(h * .30f, 25f), alpha)
        } else {
            val strength = if (accent) alpha / 3 else alpha / 5
            brush(canvas, h, ink, strength)
            blossom(canvas, 94f, h * .17f, min(h * .52f, 16f), strength)
            if (h >= 24f) seal(canvas, h, alpha / 2)
        }
        if (kind != Kind.MOTIF) grain(canvas, h, alpha, kind == Kind.BACKDROP)
    }

    private fun landscape(canvas: Canvas, h: Float, alpha: Int) {
        val height = min(h * .64f, 105f)
        color(red, alpha * 4 / 5)
        canvas.drawCircle(79f, height * .23f, min(12f, height * .16f), paint)
        color(cream, alpha / 5)
        canvas.drawCircle(77f, height * .21f, min(9f, height * .12f), paint)
        mountain(canvas, height, 27, 0xFF998879.toInt(), alpha / 3)
        mountain(canvas, height, 58, 0xFF665D54.toInt(), alpha / 2)
        fuji(canvas, height, alpha)
        torii(canvas,height,alpha)
        foreground(canvas, height, alpha)
    }

    /** Mount Fuji: continuous brush silhouette, snow broken by rock channels. */
    private fun fuji(canvas: Canvas, height: Float, alpha: Int) {
        color(0xFF514A44.toInt(), alpha * 4 / 5)
        path.rewind()
        path.moveTo(14f, height * .84f)
        path.cubicTo(34f,height*.76f,48f,height*.39f,58f,height*.19f)
        path.cubicTo(61f,height*.16f,65f,height*.19f,68f,height*.17f)
        path.cubicTo(74f,height*.34f,82f,height*.69f,100f,height*.82f)
        path.lineTo(100f,height*.92f)
        path.lineTo(14f,height*.92f)
        path.close()
        canvas.drawPath(path, paint)
        color(paper, alpha * 9 / 10)
        path.rewind()
        path.moveTo(49f,height*.39f)
        path.lineTo(58f,height*.19f)
        path.quadTo(63f,height*.16f,68f,height*.17f)
        path.lineTo(77f,height*.43f)
        path.lineTo(69f,height*.36f)
        path.lineTo(67f,height*.44f)
        path.lineTo(62f,height*.32f)
        path.lineTo(59f,height*.39f)
        path.lineTo(55f,height*.33f)
        path.close()
        canvas.drawPath(path,paint)
        color(ink,alpha/5)
        paint.style=Paint.Style.STROKE
        for(i in 0..15) {
            val x=50f+i*1.65f
            paint.strokeWidth=.12f+(i%4)*.09f
            path.rewind()
            path.moveTo(x,height*(.38f+(i%3)*.03f))
            path.quadTo(x+(x-63f)*.36f,height*.58f,x+(x-63f)*.85f,height*.78f)
            canvas.drawPath(path,paint)
        }
        color(paper,alpha*3/4)
        paint.shader=LinearGradient(0f,height*.66f,0f,height*.99f,0x00F1DFC3,paper,Shader.TileMode.CLAMP)
        canvas.drawRect(0f,height*.66f,100f,height*.99f,paint)
        paint.shader=null
    }

    // Foreground ink banks and a mature, asymmetric wind-shaped pine.
    private fun foreground(canvas: Canvas, height: Float, alpha: Int) {
        color(ink,alpha*4/5)
        path.rewind()
        path.moveTo(0f,height*.90f)
        path.cubicTo(10f,height*.84f,18f,height*.95f,31f,height*.91f)
        path.quadTo(16f,height*1.04f,0f,height*1.02f)
        path.close()
        canvas.drawPath(path,paint)
        pine(canvas,11f,height*.94f,height*.64f,alpha)
        val ground = height * .92f
        // Both the pagoda and neighbouring pine stand on this continuous ink bank.
        color(ink, alpha / 5)
        path.rewind()
        path.moveTo(80f, ground + height * .012f)
        path.cubicTo(85f, ground - height * .024f, 94f, ground - height * .016f, 100f, ground)
        path.lineTo(100f, ground + height * .035f)
        path.quadTo(90f, ground + height * .05f, 80f, ground + height * .012f)
        path.close()
        canvas.drawPath(path, paint)
        color(ink, alpha / 3)
        canvas.drawOval(84f, ground - height * .005f, 94f, ground + height * .018f, paint)
        pagoda(canvas, 89f, ground, height * .21f, alpha)
        pine(canvas, 96f, ground, height * .25f, alpha / 2)
        color(ink,alpha/5)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=.16f
        for(i in 0..14) {
            val x=35f+(i*17%57)
            val y=height*(.89f+(i%5)*.023f)
            canvas.drawLine(x,y,x+2f+i%5,y,paint)
        }
    }

    private fun pine(canvas: Canvas, x: Float, y: Float, height: Float, alpha: Int) {
        val save = canvas.save()
        canvas.translate(x,y)
        canvas.scale(height,height)
        color(ink,alpha)
        pineTrunk(canvas)
        val branches=arrayOf(
            floatArrayOf(.02f,-.34f,-.20f,-.49f,-.44f,-.52f,.060f),
            floatArrayOf(.06f,-.52f,.28f,-.63f,.52f,-.62f,.053f),
            floatArrayOf(.16f,-.70f,-.04f,-.80f,-.28f,-.81f,.041f),
            floatArrayOf(.22f,-.84f,.42f,-.90f,.57f,-.86f,.034f),
            floatArrayOf(.24f,-.94f,.17f,-1.03f,.03f,-1.03f,.026f)
        )
        for((index,b) in branches.withIndex()) {
            color(ink,alpha*9/10)
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=b[6]
            path.rewind()
            path.moveTo(b[0],b[1])
            path.quadTo(b[2],b[3],b[4],b[5])
            canvas.drawPath(path,paint)
            for(j in 0..5) {
                val t=(j+1)/6f
                val cx=(1f-t)*(1f-t)*b[0]+2f*(1f-t)*t*b[2]+t*t*b[4]
                val cy=(1f-t)*(1f-t)*b[1]+2f*(1f-t)*t*b[3]+t*t*b[5]
                needleTuft(canvas, cx, cy, index, j, alpha)
            }
            dryBrush(canvas, b, index, alpha)
        }
        color(0xFFB39C80.toInt(),alpha/3)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=.013f
        path.rewind()
        path.moveTo(-.04f,-.01f)
        path.cubicTo(.015f,-.19f,-.03f,-.35f,.038f,-.48f)
        path.quadTo(.13f,-.69f,.24f,-.84f)
        canvas.drawPath(path,paint)
        canvas.restoreToCount(save)
    }

    /** A broad rooted trunk tapers through the bend instead of using a uniform line. */
    private fun pineTrunk(canvas: Canvas) {
        path.rewind()
        path.moveTo(-.16f,.03f)
        path.cubicTo(-.03f,-.14f,-.10f,-.29f,-.04f,-.46f)
        path.cubicTo(.01f,-.62f,.23f,-.73f,.24f,-.98f)
        path.cubicTo(.30f,-.78f,.15f,-.60f,.08f,-.45f)
        path.cubicTo(.02f,-.24f,.11f,-.08f,.17f,.035f)
        path.quadTo(.02f,-.015f,-.16f,.03f)
        path.close()
        canvas.drawPath(path,paint)
    }

    private fun needleTuft(canvas: Canvas, cx: Float, cy: Float, index: Int, j: Int, alpha: Int) {
        val tipX=cx+(j%3-1)*.07f
        val tipY=cy-.065f-(j%2)*.025f
        color(ink,alpha*3/4)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=.014f
        canvas.drawLine(cx,cy,tipX,tipY,paint)
        for(k in 0..8) {
            val angle=3.42f+k*.32f
            val len=.052f+((j*13+k*7+index*3)%7)*.010f
            color(ink,alpha*(4+(k%4))/8)
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=.009f+(k%3)*.003f
            canvas.drawLine(tipX,tipY,tipX+cos(angle)*len,tipY+sin(angle)*len,paint)
        }
    }

    /** Broken, dry-brush needle clusters, not elliptical foliage. */
    private fun dryBrush(canvas: Canvas, b: FloatArray, index: Int, alpha: Int) {
        for(j in 0..20) {
            val dx=((j*37+index*11)%31-15)*.008f
            val dy=((j*19+index*7)%17-8)*.004f
            color(ink,alpha*(3+j%5)/8)
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=.009f+(j%3)*.004f
            canvas.drawLine(b[4]+dx,b[5]-.07f+dy,b[4]+dx+.045f,b[5]-.085f+dy,paint)
        }
    }

    private fun pagoda(canvas: Canvas, x: Float, y: Float, height: Float, alpha: Int) {
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.scale(height, height)
        color(ink, alpha * 3 / 4)
        canvas.drawRect(-.22f, -.61f, .22f, 0f, paint)
        color(ink, alpha * 4 / 5)
        canvas.drawRect(-.27f, -.025f, .27f, .015f, paint)
        for (i in 0..2) {
            val cy = -.83f + i * .24f
            val half = .29f + i * .065f
            color(ink, alpha * 4 / 5)
            path.rewind()
            path.moveTo(-half, cy + .10f)
            path.quadTo(-.12f, cy + .13f, 0f, cy - .09f)
            path.quadTo(.12f, cy + .13f, half, cy + .10f)
            path.lineTo(half * .68f, cy + .19f)
            path.lineTo(-half * .68f, cy + .19f)
            path.close()
            canvas.drawPath(path, paint)
        }
        color(red, alpha)
        canvas.drawRect(-.06f, -.20f, .06f, -.03f, paint)
        canvas.restoreToCount(save)
    }

    private fun torii(canvas: Canvas, height: Float, alpha: Int) {
        color(ink, alpha / 2)
        canvas.drawRect(47f, height * .70f, 48.5f, height * .94f, paint)
        canvas.drawRect(57f, height * .70f, 58.5f, height * .94f, paint)
        canvas.drawRect(44f, height * .67f, 61f, height * .72f, paint)
        canvas.drawRect(46f, height * .77f, 59f, height * .81f, paint)
        color(paper, alpha / 2)
        paint.shader = LinearGradient(
            0f, height * .82f, 0f, height * 1.14f, 0x00F1DFC3, paper, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, height * .82f, 100f, height * 1.14f, paint)
        paint.shader = null
    }

    private fun mountain(canvas: Canvas, height: Float, offset: Int, shade: Int, alpha: Int) {
        color(shade, alpha)
        path.rewind()
        path.moveTo(0f,height)
        val baseline=if(offset==27) .53f else .68f
        path.lineTo(0f,height*(baseline+.06f))
        for(i in 0..7) {
            val x=i*12.5f
            val y=height*(baseline+((i*37+offset)%23-11)*.012f)
            val end=height*(baseline+(((i+1)*37+offset)%23-11)*.012f)
            path.cubicTo(x+3f,y-height*.08f,x+8f,end-height*.04f,x+12.5f,end)
        }
        path.lineTo(100f,height*1.08f)
        path.lineTo(0f,height*1.08f)
        path.close()
        canvas.drawPath(path,paint)
    }

    private fun blossom(canvas: Canvas, x: Float, y: Float, scale: Float, alpha: Int) {
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.scale(if (x > 50f) -scale else scale, scale)
        color(ink, alpha)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .07f
        path.rewind()
        path.moveTo(-.15f, -.10f)
        path.cubicTo(.18f, .36f, .68f, .12f, 1.35f, .72f)
        path.moveTo(.38f, .23f)
        path.quadTo(.48f, -.04f, .82f, -.22f)
        canvas.drawPath(path, paint)
        for (i in 0..7) {
            val px = .20f + i * .145f
            val py = .10f + i * .065f + (i % 3 - 1) * .12f
            color(red, alpha)
            for (j in 0..4) {
                val angle = j * 1.256637f
                canvas.drawCircle(px + cos(angle) * .048f, py + sin(angle) * .048f, .052f, paint)
            }
            color(cream, alpha)
            canvas.drawCircle(px, py, .019f, paint)
        }
        canvas.restoreToCount(save)
    }

    private fun seal(canvas: Canvas, h: Float, alpha: Int) {
        color(red, alpha)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .48f
        canvas.drawRect(91f, h - 7f, 96f, h - 2f, paint)
        canvas.drawLine(93.5f, h - 6f, 93.5f, h - 3f, paint)
        canvas.drawLine(92f, h - 4.5f, 95f, h - 4.5f, paint)
    }

    private fun brush(canvas: Canvas, h: Float, shade: Int, alpha: Int) {
        color(shade, alpha)
        path.rewind()
        path.moveTo(-5f, h * .90f)
        path.cubicTo(8f, h * .35f, 23f, h * .03f, 36f, h * .02f)
        path.cubicTo(21f, h * .23f, 10f, h * .58f, 2f, h)
        path.close()
        canvas.drawPath(path, paint)
        color(shade, alpha / 2)
        paint.style = Paint.Style.STROKE
        for (i in 0..4) {
            paint.strokeWidth = .22f + i * .11f
            path.rewind()
            path.moveTo(-2f + i, h)
            path.quadTo(9f + i, h * .35f, 30f + i, h * .04f)
            canvas.drawPath(path, paint)
        }
    }

    private fun bauhaus(canvas: Canvas, h: Float, kind: Kind, alpha: Int, accent: Boolean) {
        val full = kind == Kind.BACKDROP || kind == Kind.MOTIF
        if (kind != Kind.MOTIF) gradient(canvas, h, shadow, alpha)
        val opacity = if (full) alpha else if (accent) alpha * 2 / 3 else alpha / 3
        val radius = min(h * .52f, 39f)
        if (full) {
            color(cream, opacity)
            canvas.drawRect(0f, 0f, 24f, h * .48f, paint)
            canvas.drawRect(76f, h * .65f, 100f, h, paint)
            color(red, opacity)
            canvas.drawRect(0f, h * .76f, 25f, h, paint)
        }
        color(red, opacity)
        canvas.drawCircle(15f, h * .12f, radius, paint)
        color(mustard, opacity)
        canvas.drawCircle(93f, h * .88f, radius * .77f, paint)
        color(cream, opacity)
        canvas.drawRect(0f, h * .48f, if (full) 19f else 8f, h * .70f, paint)
        color(ink, opacity)
        canvas.drawRect(75f, 0f, 100f, h * .24f, paint)
        if (full) {
            color(red, opacity)
            canvas.drawCircle(88f, h * .45f, radius * .88f, paint)
            color(ink, opacity)
            canvas.drawCircle(38f, h * .78f, radius * .60f, paint)
        }
        color(mustard, opacity)
        tile.set(57f, -radius, 57f + radius * 2f, radius)
        canvas.drawArc(tile, 0f, 180f, true, paint)
        geometryLines(canvas, h, radius, opacity)
        if (full && kind == Kind.BACKDROP) {
            color(shadow, alpha / 4)
            canvas.drawRect(0f, 0f, 100f, h, paint)
        }
        if (!full) {
            color(shadow, alpha / 3)
            canvas.drawRect(0f, 0f, 100f, h, paint)
        }
        if (kind != Kind.MOTIF) grain(canvas, h, alpha, kind == Kind.BACKDROP)
    }

    private fun geometryLines(canvas: Canvas, h: Float, radius: Float, opacity: Int) {
        color(cream, opacity * 3 / 4)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .38f
        for (i in 0..3) {
            val x = 83f + i * 2.1f
            canvas.drawLine(x, h * .02f, x, h * .40f, paint)
        }
        paint.strokeWidth = .7f
        tile.set(5f, h * .48f, 5f + radius, h * .48f + radius)
        canvas.drawArc(tile, 180f, 190f, false, paint)
    }

    private fun grain(canvas: Canvas, h: Float, alpha: Int, full: Boolean) {
        val count = if (full) 700 else 34
        for (i in 0 until count) {
            val x = ((i * 197 + 43) % 997) / 9.97f
            val y = h * ((i * 379 + 71) % 991) / 991f
            color(if (i % 2 == 0) ink else cream, alpha / 13)
            canvas.drawCircle(x, y, .035f + (i % 5) * .023f, paint)
        }
    }
}
