@file:Suppress("MagicNumber")

package dev.kapsula.island.core.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.AbyssMotion
import dev.kapsula.island.core.model.SceneMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * Quiet transparent jellyfish with bell contraction and delayed tentacle sway.
 * Unit-space shaders and scratch paths are reused across sizes and frames.
 * No image decoding, render targets, blur or random allocations per frame.
 */
@Suppress("TooManyFunctions", "LongParameterList")
class AbyssPainter {
    companion object {
        const val MENU_FRAME_COUNT = 128
        const val MENU_PERIOD_MS = 5340L
        private const val SPRITE_WIDTH = 144
        private const val SPRITE_HEIGHT = 176
        private const val SPRITE_CENTER = 72f
        private const val SPRITE_RADIUS = 40f
    }

    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spriteBounds = RectF()
    private val planktonLayout by lazy(LazyThreadSafetyMode.NONE) { PlanktonLayout() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bell = Path()
    private val thread = Path()
    private val signal = Path()
    private val measure = PathMeasure()
    private val points = FloatArray(7)
    private val offsets = FloatArray(9 * points.size)
    private val tau = (2.0 * PI).toFloat()
    private val glow = RadialGradient(
        0f, -.18f, 1.55f,
        intArrayOf(0x90638CFF.toInt(), 0x304B78ED, 0x004B78ED),
        floatArrayOf(0f, .53f, 1f), Shader.TileMode.CLAMP,
    )
    private val dome = RadialGradient(
        -.26f, -.52f, 1.35f,
        intArrayOf(0xE0D4F3FF.toInt(), 0xA060B9FF.toInt(), 0x604F62EF, 0x20252D72),
        floatArrayOf(0f, .35f, .72f, 1f), Shader.TileMode.CLAMP,
    )

    private val neonRim = LinearGradient(-1f, -.65f, 1f, .15f,
        intArrayOf(0xFFB5A4FF.toInt(), 0xFF6CA8FF.toInt(), 0xFFD5FCFF.toInt(), 0xFF59E8E4.toInt()),
        null, Shader.TileMode.CLAMP)

    fun drawScene(
        canvas: Canvas,
        bounds: RectF,
        density: Float,
        timeMs: Long,
        mode: SceneMotion,
        alpha: Int,
        hero: Boolean = false,
    ) {
        if (bounds.width() <= 0f || bounds.height() <= 0f || alpha <= 0) return
        val time = if (mode == SceneMotion.STATIC) 0L else timeMs
        val w = bounds.width()
        val h = bounds.height()
        val save = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left, bounds.top)
        drawPlankton(canvas, w, h, density, time, AbyssMotion.planktonCount(mode),
            (alpha * 1.90f).toInt().coerceAtMost(255), false)
        if (hero) {
            val phase = AbyssMotion.phase(time, 1, 9000L)
            val radius = minOf(w * .15f, h * .28f, 54f * density)
            drawJelly(canvas, w * .81f, h * (.36f + sin(phase * tau) * .045f),
                radius, time, 1, alpha)
            canvas.restoreToCount(save)
            return
        }
        repeat(AbyssMotion.jellyCount(mode)) { index ->
            val phase = AbyssMotion.phase(time, index, 32000L + index * 4300L)
            val x = w * if (index % 2 == 0) .79f else .16f
            val drift = sin(phase * 2f * PI.toFloat()) * w * .075f
            val y = h * (1.18f - phase * 1.42f)
            val radius = minOf(w * (.16f - index * .022f), h * .19f, 68f * density)
            val fade = sin(phase * PI.toFloat()).coerceIn(0f, 1f)
            val strength = (alpha * (.5f + fade * .5f) * if (index < 2) 1f else .58f).toInt()
            drawJelly(canvas, x + drift, y, radius, time, index, strength)
        }
        canvas.restoreToCount(save)
    }

    fun drawCard(
        canvas: Canvas,
        bounds: RectF,
        density: Float,
        timeMs: Long,
        mode: SceneMotion,
        alpha: Int,
        runningSignal: Boolean = true,
        menuSprite: Bitmap? = null,
    ) {
        val w = bounds.width()
        val h = bounds.height()
        if (w < 64f * density || h < 22f * density || alpha <= 0) return
        val time = if (mode == SceneMotion.STATIC) 0L else timeMs
        val save = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left, bounds.top)
        val phase = AbyssMotion.phase(time, 2, 18000L)
        val y = h * (.33f + sin(phase * 2f * PI.toFloat()) * .08f)
        val radius = minOf(w * .17f, h * .23f, 34f * density)
        if (menuSprite != null && alpha == 100 && runningSignal) {
            drawMenuSprite(canvas, menuSprite, w * .83f, y, radius)
        } else {
            drawJelly(canvas, w * .83f, y, radius, time, 2, alpha, runningSignal)
        }
        canvas.restoreToCount(save)
    }

    /** Build a small transparent frame using the original geometry and neon. */
    fun createMenuSpriteFrame(frame: Int): Bitmap {
        require(frame in 0 until MENU_FRAME_COUNT)
        val bitmap = Bitmap.createBitmap(SPRITE_WIDTH, SPRITE_HEIGHT, Bitmap.Config.ARGB_8888)
        val time = frame.toLong() * MENU_PERIOD_MS / MENU_FRAME_COUNT
        drawJelly(Canvas(bitmap), SPRITE_CENTER, SPRITE_CENTER, SPRITE_RADIUS, time, 2, 100)
        return bitmap
    }

    private fun drawMenuSprite(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, radius: Float) {
        val scale = radius / SPRITE_RADIUS
        val left = x - SPRITE_CENTER * scale
        val top = y - SPRITE_CENTER * scale
        spriteBounds.set(left, top, left + bitmap.width * scale, top + bitmap.height * scale)
        canvas.drawBitmap(bitmap, null, spriteBounds, spritePaint)
    }

    /** Sparkles only, independent of jellyfish, for buttons, cards and capsule. */
    fun drawSurfacePlankton(
        canvas: Canvas, bounds: RectF, density: Float, timeMs: Long,
        mode: SceneMotion, alpha: Int,
    ) {
        val w = bounds.width()
        val h = bounds.height()
        if (w < 4f || h < 4f) return
        if (density <= 0f || alpha <= 0) return
        val compact = w < 80f * density || h < 44f * density
        val time = if (mode == SceneMotion.STATIC) 0L else timeMs
        val count = AbyssMotion.surfacePlanktonCount(mode, compact, w * h / (density * density))
        val save = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left, bounds.top)
        drawPlankton(canvas, w, h, density, time, count, alpha, compact)
        canvas.restoreToCount(save)
    }

    private fun drawJelly(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        time: Long,
        index: Int,
        alpha: Int,
        runningSignal: Boolean = true,
    ) {
        if (radius < 1f || alpha <= 0) return
        val phase = AbyssMotion.phase(time, index, 4800L + index * 270L)
        val pulse = AbyssMotion.pulse(phase)
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius, radius)
        canvas.rotate(sin(phase * 2f * PI.toFloat()) * 8f)
        paint.style = Paint.Style.FILL
        paint.shader = glow
        paint.alpha = (alpha * (.65f + .35f * pulse)).toInt()
        canvas.drawCircle(0f, -.18f, 1.55f, paint)
        paint.shader = null
        val span = .94f - pulse * .13f
        drawThreads(canvas, phase, span, alpha, runningSignal)
        drawBell(canvas, pulse, phase, alpha, runningSignal)
        canvas.restoreToCount(save)
    }

    private fun drawBell(canvas: Canvas, pulse: Float, phase: Float, alpha: Int, runningSignal: Boolean) {
        val span = .94f - pulse * .13f
        val crown = .63f + pulse * .16f
        bell.rewind()
        bell.moveTo(-span, 0f)
        bell.cubicTo(-span, -crown * .83f, -span * .53f, -crown, 0f, -crown)
        bell.cubicTo(span * .53f, -crown, span, -crown * .83f, span, 0f)
        bell.cubicTo(span * .53f, .20f, -span * .53f, .20f, -span, 0f)
        bell.close()
        paint.style = Paint.Style.FILL
        paint.shader = dome
        paint.alpha = alpha
        canvas.drawPath(bell, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.color = 0xFF528EFF.toInt()
        paint.strokeWidth = .090f
        paint.alpha = (alpha * (.17f + pulse * .17f)).toInt()
        canvas.drawPath(bell, paint)
        paint.shader = neonRim
        paint.strokeWidth = .033f
        paint.alpha = (alpha * (.77f + pulse * .23f)).toInt()
        canvas.drawPath(bell, paint)
        paint.shader = null
        val saved = canvas.save()
        canvas.clipPath(bell)
        drawRibs(canvas, span, crown, phase, alpha, runningSignal)
        canvas.restoreToCount(saved)
    }

    private fun drawRibs(
        canvas: Canvas, span: Float, crown: Float, phase: Float, alpha: Int, runningSignal: Boolean,
    ) {
        paint.style = Paint.Style.STROKE
        for (i in 0..8) {
            val x = (i - 4f) * span * .21f
            val rootY = .145f * (1f - (x / span) * (x / span))
            thread.rewind()
            thread.moveTo(x * .10f, -crown * .91f)
            thread.cubicTo(x * .30f, -crown * .80f, x * 1.04f, -crown * .34f, x, rootY)
            paint.color = 0xFF639EFF.toInt()
            paint.strokeWidth = .044f
            paint.alpha = (alpha * .12f).toInt()
            canvas.drawPath(thread, paint)
            paint.color = 0xFF9ADFFF.toInt()
            paint.strokeWidth = .013f
            paint.alpha = (alpha * .78f).toInt()
            canvas.drawPath(thread, paint)
            if (runningSignal) drawSignal(canvas, phase * 2.1f, .25f, alpha)
        }
    }

    /** Cubic Hermite spans share exactly the same tangent at each join.
     * Six monotone vertical spans, no doubled-back short tentacles or kinks.
     */
    private fun drawThreads(canvas: Canvas, phase: Float, span: Float, alpha: Int, runningSignal: Boolean) {
        paint.style = Paint.Style.STROKE
        val delayed = AbyssMotion.pulse(phase - .12f)
        AbyssMotion.fillTentacleOffsets(phase, points.size, offsets)
        for (i in 0..8) {
            val root = (i - 4f) * span * .21f
            val rootY = .145f * (1f - (root / span) * (root / span))
            val length = (1.17f + ((i * 7) % 5) * .17f) * (1f - .11f * delayed)
            for (j in points.indices) {
                val u = j / 6f
                points[j] = root + root * .27f * u * u +
                    offsets[i * points.size + j]
            }
            thread.rewind()
            thread.moveTo(points[0], rootY)
            val dy = length / 6f
            for (j in 0 until 6) {
                val a = points[j]
                val b = points[j + 1]
                val ta = if (j == 0) 0f else (points[j + 1] - points[j - 1]) * .5f
                val tb = if (j == 5) b - a else (points[j + 2] - points[j]) * .5f
                val y = rootY + j * dy
                thread.cubicTo(a + ta / 3f, y + dy / 3f,
                    b - tb / 3f, y + dy * 2f / 3f, b, y + dy)
            }
            paint.color = if (i % 3 == 0) 0xFFB9A7FA.toInt() else 0xFF639EFF.toInt()
            paint.strokeWidth = .045f
            paint.alpha = (alpha * .17f).toInt()
            canvas.drawPath(thread, paint)
            paint.color = 0xFF9CDFFF.toInt()
            paint.strokeWidth = if (i % 2 == 0) .017f else .010f
            paint.alpha = (alpha * if (i % 2 == 0) .67f else .42f).toInt()
            canvas.drawPath(thread, paint)
            if (runningSignal) drawSignal(canvas, phase * 2.1f - .74f, .32f, (alpha * .75f).toInt())
        }
    }

    /** One smooth pulse runs from crown through ribs and down the tentacles.
     * Off-path parts are clipped by PathMeasure rather than flashing at endpoints.
     */
    private fun drawSignal(canvas: Canvas, position: Float, width: Float, alpha: Int) {
        val head = position.coerceIn(0f, 1f)
        val tail = (position - width).coerceIn(0f, 1f)
        if (head <= tail) return
        measure.setPath(thread, false)
        val length = measure.length
        signal.rewind()
        if (length > 0f && measure.getSegment(tail * length, head * length, signal, true)) {
            drawSignalPulse(canvas, head, tail, width, alpha)
        }
    }

    private fun drawSignalPulse(canvas: Canvas, head: Float, tail: Float, width: Float, alpha: Int) {
        val fade = ((head - tail) / width).coerceIn(0f, 1f)
        paint.color = 0xFF4FAEFF.toInt()
        paint.strokeWidth = .062f
        paint.alpha = (alpha * fade * .29f).toInt()
        canvas.drawPath(signal, paint)
        paint.color = 0xFFBEEFFF.toInt()
        paint.strokeWidth = .018f
        paint.alpha = (alpha * fade * .96f).toInt()
        canvas.drawPath(signal, paint)
    }

    private fun drawPlankton(
        canvas: Canvas, w: Float, h: Float, density: Float, time: Long,
        count: Int, alpha: Int, compact: Boolean,
    ) {
        paint.style = Paint.Style.FILL
        paint.shader = null
        val seed = (w / density).toInt() * 13 + (h / density).toInt() * 7
        val layout = planktonLayout
        layout.prepare(seed, count, compact)
        val driftX = minOf(4f * density, w * .02f)
        val driftY = minOf(5f * density, h * .03f)
        repeat(count) { i ->
            val drift = layout.driftPhase(time, i) * tau
            val blink = layout.blinkPhase(time, i)
            val x = if (compact) w * layout.x[i] else w * layout.x[i] + sin(drift) * driftX
            val y = h * layout.y[i] + sin(drift + i) * driftY
            val light = AbyssMotion.sparkle(blink)
            drawSparkle(canvas, x, y, density * layout.radius[i], blink, light, i, alpha)
        }
    }

    /** Fixed particle positions, sizes and phase offsets. Reuse arrays even during resizing. */
    private class PlanktonLayout {
        private val capacity = AbyssMotion.planktonCount(SceneMotion.FULL)
        val x = FloatArray(capacity)
        val y = FloatArray(capacity)
        val radius = FloatArray(capacity)
        private val driftPeriods = LongArray(capacity) { 19000L + it * 467L }
        private val blinkPeriods = LongArray(capacity) { 2300L + it % 11 * 317L }
        private val driftOffsets = LongArray(capacity)
        private val blinkOffsets = LongArray(capacity)
        private var lastSeed = 0
        private var lastCount = -1
        private var lastCompact = false

        fun prepare(seed: Int, count: Int, compact: Boolean) {
            if (seed == lastSeed && count == lastCount && compact == lastCompact) return
            lastSeed = seed
            lastCount = count
            lastCompact = compact
            repeat(count) { i ->
                val px = ((i * 53 + 11 + seed) % 113) / 113f
                val py = ((i * 71 + 23 + seed) % 127) / 127f
                x[i] = if (compact) {
                    if (i % 2 == 0) .10f + px * .15f else .75f + px * .15f
                } else .04f + px * .92f
                y[i] = .07f + py * .86f
                radius[i] = if (compact) .65f + i % 3 * .20f else .48f + i % 5 * .23f
                driftOffsets[i] = ((i + seed).toLong() * 7919L) % driftPeriods[i]
                blinkOffsets[i] = ((i * 3 + seed).toLong() * 7919L) % blinkPeriods[i]
            }
        }

        fun driftPhase(time: Long, index: Int): Float =
            phase(time, driftOffsets[index], driftPeriods[index])

        fun blinkPhase(time: Long, index: Int): Float =
            phase(time, blinkOffsets[index], blinkPeriods[index])

        private fun phase(timeMs: Long, offset: Long, period: Long): Float {
            val time = ((timeMs % period) + period) % period
            return ((time + offset + period) % period).toFloat() / period
        }
    }

    /** Neighbouring blue, aqua and violet hues travel continuously through the glow. */
    private fun drawSparkle(canvas: Canvas, x: Float, y: Float, radius: Float,
        phase: Float, light: Float, index: Int, alpha: Int) {
        val hue = AbyssMotion.pulse(phase + index * .071f)
        val red = (if (index % 3 == 0) 115f + 70f * hue else 65f + 55f * hue).toInt()
        val green = (if (index % 3 == 0) 125f + 65f * hue else 177f + 64f * hue).toInt()
        val blue = (if (index % 3 == 0) 255f else 245f + 10f * hue).toInt()
        paint.color = Color.rgb(red, green, blue)
        paint.alpha = (alpha * light * .30f).toInt()
        canvas.drawCircle(x, y, radius * 2.9f, paint)
        paint.alpha = (alpha * light).toInt()
        canvas.drawCircle(x, y, radius, paint)
        if (index % 7 == 0) {
            paint.color = 0xFFE5F9FF.toInt()
            paint.alpha = (alpha * light).toInt()
            canvas.drawCircle(x, y, radius * .48f, paint)
            if (light > .72f) {
                val reach = radius * (1.4f + light)
                paint.strokeWidth = radius * .24f
                paint.alpha = (alpha * (light - .72f) * 2.2f).toInt()
                canvas.drawLine(x - reach, y, x + reach, y, paint)
                canvas.drawLine(x, y - reach, x, y + reach, paint)
            }
        }
    }
}
