package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min
import kotlin.math.sin

/** Cut-paper relief, with bounded geometry and painted contact shadows (no runtime blur). */
@Suppress("MagicNumber", "TooManyFunctions", "LongParameterList")
internal class PaperDimensionPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val dark = 0xFF102B30.toInt()
    private val teal = 0xFF19565B.toInt()
    private val jade = 0xFF3A7979.toInt()
    private val mist = 0xFF82B2A6.toInt()
    private val sand = 0xFFCEB58D.toInt()
    private val cream = 0xFFF1DAB1.toInt()
    private val moon = 0xFFFFD88F.toInt()

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        kind: ArtPrintPainter.Kind,
        alpha: Int,
        light: Boolean,
    ) {
        if (bounds.isEmpty || alpha <= 0) return
        val save = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left, bounds.top)
        val scale = bounds.width() / 100f
        canvas.scale(scale, scale)
        val h = bounds.height() / scale
        val backdrop = kind == ArtPrintPainter.Kind.BACKDROP
        val motif = kind == ArtPrintPainter.Kind.MOTIF
        val capsule = kind == ArtPrintPainter.Kind.CAPSULE
        val creamTile = light && !backdrop && !capsule && !motif
        val base = if (creamTile) cream else dark
        if (!motif) {
            color(base, alpha)
            canvas.drawRect(0f, 0f, 100f, h, paint)
        }
        if (backdrop || motif) {
            landscape(canvas, h, alpha, backdrop)
        } else {
            cardFace(canvas, h, alpha, creamTile, capsule)
        }
        if (!motif && !capsule) grain(canvas, h, alpha, backdrop, creamTile)
        textVeil(canvas, h, alpha, kind, backdrop, creamTile)
        canvas.restoreToCount(save)
    }

    /** Full-screen artwork sits behind headings; cards can carry text across their entire width.
     * A final veil limits contrast of every decorative layer, including overlapping highlights.
     */
    private fun textVeil(
        canvas: Canvas,
        h: Float,
        alpha: Int,
        kind: ArtPrintPainter.Kind,
        backdrop: Boolean,
        creamTile: Boolean,
    ) {
        if (backdrop && h > 110f) {
            color(dark, alpha * 68 / 100)
            canvas.drawRect(0f, 0f, 100f, h, paint)
        } else if (kind == ArtPrintPainter.Kind.CARD) {
            cardReadability(canvas, h, alpha, creamTile)
        }
    }

    private fun cardFace(
        canvas: Canvas,
        h: Float,
        alpha: Int,
        creamTile: Boolean,
        capsule: Boolean,
    ) {
        cutFrame(canvas, h, alpha, creamTile)
        if (!capsule && h >= 12f) {
            val side = min(h * .94f, 34f)
            val saved = canvas.save()
            canvas.translate(99f - side, h * .5f - side * .5f)
            canvas.scale(side / 100f, side / 100f)
            islandScene(canvas, alpha, false)
            canvas.restoreToCount(saved)
        }
        if (capsule) {
            val r = min(h * .22f, 5.5f)
            color(moon, alpha / 3)
            canvas.drawCircle(68f, h * .37f, r, paint)
            clouds(canvas, 68f, h * .54f, r * .55f, alpha / 3)
        }
    }

    private fun cardReadability(canvas: Canvas, h: Float, alpha: Int, light: Boolean) {
        val base = if (light) cream else dark
        // The left edge only needs to calm the paper rim. The right edge carries labels,
        // values and sometimes switches, so keep its artwork at watermark strength.
        val left = (base and 0x00FFFFFF) or ((if (light) 184 else 177) shl 24)
        val right = (base and 0x00FFFFFF) or ((if (light) 198 else 191) shl 24)
        color(base, alpha)
        paint.shader = LinearGradient(
            0f, 0f, 100f, 0f, intArrayOf(left, left, right),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, 100f, h, paint)
        paint.shader = null
    }

    private fun color(value: Int, alpha: Int, stroke: Float = 0f) {
        paint.color = value
        paint.alpha = alpha.coerceIn(0, 255)
        paint.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke
    }

    private fun landscape(canvas: Canvas, h: Float, alpha: Int, backdrop: Boolean) {
        val scene = min(if (backdrop) h * .66f else h, 112f)
        val saved = canvas.save()
        val scale = min(scene / 100f, 1f)
        canvas.translate(50f - 50f * scale, 0f)
        canvas.scale(scale, scale)
        islandScene(canvas, alpha, true)
        canvas.restoreToCount(saved)
        if (backdrop && h > 110f) {
            ridge(canvas, h * .89f, h * .035f, h, teal, alpha, 2)
            ridge(canvas, h * .96f, h * .025f, h, jade, alpha, 3)
        }
    }

    private fun polygon(canvas: Canvas, shade: Int, alpha: Int, vararg xy: Float) {
        color(shade, alpha)
        path.rewind()
        path.moveTo(xy[0], xy[1])
        for (i in 2 until xy.size step 2) path.lineTo(xy[i], xy[i + 1])
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun islandScene(canvas: Canvas, alpha: Int, sky: Boolean) {
        if (sky) {
            color(teal, alpha)
            paint.shader = LinearGradient(
                0f, 0f, 0f, 100f, intArrayOf(dark, teal, dark), floatArrayOf(0f, .58f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, 100f, 100f, paint)
            paint.shader = null
        }
        color(moon, alpha / 8)
        canvas.drawCircle(72f, 26f, 19f, paint)
        color(sand, alpha)
        canvas.drawCircle(72f, 26f, 15.2f, paint)
        color(moon, alpha)
        canvas.drawCircle(71.5f, 25.4f, 14.6f, paint)
        color(cream, alpha / 4)
        canvas.drawCircle(68f, 22f, 10f, paint)
        for (i in 0..16) {
            val x = 8f + ((i * 37) % 83)
            val y = 8f + ((i * 17) % 29)
            if ((x - 72f) * (x - 72f) + (y - 26f) * (y - 26f) > 350f) {
                color(cream, alpha / 2)
                canvas.drawCircle(x, y, if (i % 5 == 0) .43f else .20f, paint)
            }
        }
        distantRidges(canvas, alpha, sky)
        clouds(canvas, 20f, 43f, 9f, alpha * 2 / 3)
        clouds(canvas, 81f, 47f, 7f, alpha / 2)
        islandFaces(canvas, alpha)
        // Small stepping stones, illuminated by the windows.
        for (i in 0..3) {
            color(cream, alpha)
            val x = 55f + i * 2.2f
            val y = 61f + i * 1.1f
            canvas.drawOval(x - 1.1f, y - .3f, x + 1.1f, y + .45f, paint)
        }
    }

    /** Distant paper silhouettes, with their own exposed paper edges. */
    private fun distantRidges(canvas: Canvas, alpha: Int, sky: Boolean) {
        val depthAlpha = if (sky) alpha else alpha / 3
        polygon(
            canvas, mist, depthAlpha * 3 / 4,
            0f, 54f, 12f, 44f, 21f, 48f, 34f, 35f, 48f, 49f,
            60f, 40f, 77f, 54f, 100f, 43f, 100f, 72f, 0f, 72f,
        )
        polygon(
            canvas, jade, depthAlpha,
            0f, 61f, 14f, 51f, 26f, 57f, 39f, 46f, 55f, 61f,
            71f, 48f, 86f, 58f, 100f, 52f, 100f, 85f, 0f, 85f,
        )
        color(dark, depthAlpha / 2)
        canvas.drawOval(12f, 85f, 89f, 94f, paint)
    }

    /** Suspended island: layered faces meet at a single grounded silhouette. */
    private fun islandFaces(canvas: Canvas, alpha: Int) {
        polygon(canvas, dark, alpha, 17f,64f,28f,57f,65f,54f,88f,63f,85f,74f,65f,85f,53f,97f,37f,86f,21f,76f)
        polygon(canvas, teal, alpha, 17f,64f,31f,67f,48f,72f,53f,94f,36f,84f,23f,76f)
        polygon(canvas, jade, alpha, 31f,67f,66f,64f,84f,66f,78f,76f,64f,82f,53f,94f,48f,72f)
        polygon(canvas, sand, alpha, 17f,63f,32f,55f,59f,52f,79f,56f,88f,63f,72f,69f,49f,73f,29f,69f)
        polygon(canvas, cream, alpha, 17f,61f,33f,53f,59f,50f,79f,54f,88f,61f,71f,66f,49f,70f,29f,66f)
        polygon(canvas, mist, alpha, 21f,61f,35f,55f,59f,52f,77f,56f,83f,61f,70f,64f,49f,68f,32f,64f)
        color(cream, alpha * 3 / 4, .34f)
        canvas.drawLine(30f, 69f, 49f, 73f, paint)
        canvas.drawLine(49f, 73f, 72f, 69f, paint)
        color(dark, alpha / 4)
        canvas.drawOval(32f, 57f, 70f, 64f, paint)
        pine(canvas, 27f, 61f, 20f, alpha)
        pine(canvas, 80f, 61f, 15f, alpha)
        pine(canvas, 73f, 58f, 11f, alpha * 4 / 5)
        house(canvas, 53f, 60f, 20f, alpha)
    }

    private fun cutFrame(canvas: Canvas, h: Float, alpha: Int, light: Boolean) {
        val edge = min(h * .075f, 5f)
        // Keep the center clear for real glyphs. The rim itself is the cut-paper artwork.
        for (i in 0..2) {
            val shade = if (light) {
                when (i) { 0 -> teal; 1 -> mist; else -> sand }
            } else {
                when (i) { 0 -> cream; 1 -> sand; else -> jade }
            }
            ridge(canvas, h - edge * (1.12f - i * .31f), edge * .36f, h, shade, alpha, i)
        }
        topEdge(canvas, edge * .62f, alpha, if (light) sand else jade)
        // The island scene already contains its own moon; avoid a second overlapping disc.
    }

    private fun ridge(
        canvas: Canvas, y: Float, amplitude: Float, bottom: Float,
        shade: Int, alpha: Int, seed: Int,
    ) {
        path.rewind()
        path.moveTo(0f, y)
        for (i in 0..4) {
            val x = i * 20f
            val a = y + amplitude * sin(i * 1.7f + seed * .93f)
            val b = y + amplitude * sin((i + 1) * 1.7f + seed * .93f)
            path.cubicTo(x + 6f, a - amplitude * .36f, x + 13f, b, x + 20f, b)
        }
        path.lineTo(100f, bottom)
        path.lineTo(0f, bottom)
        path.close()
        val save = canvas.save()
        canvas.translate(0f, -min(amplitude * .23f, 1.1f))
        color(dark, alpha / 3)
        canvas.drawPath(path, paint)
        canvas.restoreToCount(save)
        color(shade, alpha)
        canvas.drawPath(path, paint)
        // A narrow illuminated paper edge; avoid a glossy plastic finish.
        color(cream, alpha / 4, min(.27f, amplitude * .10f))
        canvas.drawPath(path, paint)
    }

    private fun topEdge(canvas: Canvas, depth: Float, alpha: Int, shade: Int) {
        path.rewind()
        path.moveTo(0f, 0f)
        path.lineTo(100f, 0f)
        path.lineTo(100f, depth * .7f)
        path.cubicTo(80f, depth * .15f, 76f, depth * 1.3f, 57f, depth * .65f)
        path.cubicTo(37f, 0f, 23f, depth * 1.4f, 0f, depth)
        path.close()
        color(dark, alpha / 3)
        val save = canvas.save()
        canvas.translate(0f, depth * .16f)
        canvas.drawPath(path, paint)
        canvas.restoreToCount(save)
        color(shade, alpha)
        canvas.drawPath(path, paint)
    }

    private fun clouds(canvas: Canvas, x: Float, y: Float, r: Float, alpha: Int) {
        color(sand, alpha)
        canvas.drawOval(x - r, y, x + r * 1.8f, y + r * .24f, paint)
        color(cream, alpha)
        canvas.drawCircle(x, y, r * .32f, paint)
        canvas.drawCircle(x + r * .45f, y + r * .05f, r * .43f, paint)
        canvas.drawOval(x - r * .8f, y, x + r * 1.5f, y + r * .17f, paint)
    }

    private fun pine(canvas: Canvas, x: Float, y: Float, size: Float, alpha: Int) {
        val saved = canvas.save()
        canvas.translate(x, y)
        canvas.scale(size, size)
        color(sand, alpha, .045f)
        canvas.drawLine(0f, -.04f, 0f, -.91f, paint)
        for (i in 0..3) {
            val top = -.99f + i * .20f
            val width = .15f + i * .072f
            polygon(
                canvas, dark, alpha,
                0f, top, -width, top + .32f, -width * .34f, top + .27f, 0f, top + .37f,
                width * .40f, top + .28f, width, top + .32f,
            )
            polygon(canvas, teal, alpha, 0f,top,-width,top+.32f,-width*.34f,top+.27f,0f,top+.37f)
            color(mist, alpha / 2, .012f)
            canvas.drawLine(0f, top+.04f, -width*.84f, top+.29f, paint)
        }
        canvas.restoreToCount(saved)
    }

    private fun house(canvas: Canvas, x: Float, y: Float, s: Float, alpha: Int) {
        val saved = canvas.save()
        canvas.translate(x, y)
        canvas.scale(s, s)
        polygon(canvas, dark, alpha / 2, -.75f,.03f,.38f,-.06f,.83f,.15f,.04f,.28f)
        polygon(canvas, cream, alpha, -.60f,-.64f,.17f,-.52f,.17f,.04f,-.60f,-.08f)
        polygon(canvas, sand, alpha, .17f,-.52f,.59f,-.75f,.59f,-.19f,.17f,.04f)
        polygon(canvas, teal, alpha, -.77f,-.62f,-.27f,-1.06f,.31f,-.58f,.17f,-.48f,-.27f,-.92f,-.60f,-.55f)
        polygon(canvas, dark, alpha, -.27f,-1.06f,.15f,-1.28f,.77f,-.81f,.31f,-.58f)
        polygon(canvas, jade, alpha, -.27f,-1.06f,.15f,-1.28f,.72f,-.85f,.30f,-.63f)
        color(cream, alpha / 2, .016f)
        for (i in 0..4) {
            val t = i / 5f
            canvas.drawLine(-.27f+.57f*t,-1.06f+.43f*t,.15f+.57f*t,-1.28f+.43f*t,paint)
        }
        polygon(canvas, dark, alpha, .36f,-1.08f,.47f,-1.14f,.47f,-.88f,.36f,-.82f)
        polygon(canvas, sand, alpha, -.22f,-.34f,-.02f,-.31f,-.02f,.015f,-.22f,-.015f)
        color(dark, alpha)
        canvas.drawRect(-.19f,-.30f,-.05f,0f,paint)
        color(dark, alpha)
        canvas.drawRect(-.52f,-.44f,-.30f,-.20f,paint)
        color(moon, alpha)
        canvas.drawRect(-.50f,-.42f,-.32f,-.22f,paint)
        color(teal, alpha, .014f)
        canvas.drawLine(-.41f,-.42f,-.41f,-.22f,paint)
        canvas.drawLine(-.50f,-.32f,-.32f,-.32f,paint)
        polygon(canvas, dark, alpha, .28f,-.49f,.49f,-.60f,.49f,-.35f,.28f,-.24f)
        polygon(canvas, moon, alpha, .30f,-.48f,.47f,-.57f,.47f,-.36f,.30f,-.27f)
        color(cream, alpha, .014f)
        canvas.drawLine(.385f,-.525f,.385f,-.315f,paint)
        canvas.restoreToCount(saved)
    }

    private fun grain(canvas: Canvas, h: Float, alpha: Int, backdrop: Boolean, light: Boolean) {
        val count = if (backdrop) 820 else 65
        for (i in 0 until count) {
            val x = ((i * 197 + 43) % 997) / 9.97f
            val y = h * ((i * 379 + 71) % 991) / 991f
            color(if (light) sand else mist, alpha / 10)
            canvas.drawLine(x, y, x + .13f + i % 3 * .07f, y + .07f, paint)
        }
    }
}
