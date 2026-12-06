package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.kapsula.island.core.model.CinematicMotion
import dev.kapsula.island.core.model.MotionStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Fixed, geometry-cached emission sites. A fragment is born when the real burn front crosses
 * its site, then moves independently of that front. No per-frame bitmaps, particle objects,
 * random allocations or timers. The reversible motion phase also drives the ash tail.
 */
@Suppress("MagicNumber", "TooManyFunctions", "LongParameterList")
internal class PhoenixAshPainter {
    private val bounds = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chip = Path()
    private val edge = Path()
    private val sitesX = FloatArray(COUNT)
    private val sitesY = FloatArray(COUNT)
    private val born = FloatArray(COUNT)
    private val driftX = FloatArray(COUNT)
    private val driftY = FloatArray(COUNT)
    private val lifetime = FloatArray(COUNT)
    private val sizes = FloatArray(COUNT)
    private val spins = FloatArray(COUNT)
    private var cx = 0f
    private var cy = 0f
    private var lens = 0f
    private var far = 0f
    private var density = 0f
    private var radius = 0f
    private var lastPhase = -1f
    private var opening = true

    fun resetDirection() {
        lastPhase = -1f
    }

    fun prepare(card: RectF, corner: Float, x: Float, y: Float, camera: Float, reach: Float, dp: Float, phase: Float) {
        if (lastPhase < 0f) opening = phase < 0.5f
        else if (abs(phase - lastPhase) > 0.0001f) opening = phase > lastPhase
        lastPhase = phase
        val sameOrigin = cx == x && cy == y && lens == camera
        val sameScale = far == reach && density == dp && radius == corner
        if (bounds == card && sameOrigin && sameScale) return
        bounds.set(card)
        cx = x
        cy = y
        lens = camera
        far = reach
        density = dp
        radius = corner
        for (i in 0 until COUNT) buildSite(i)
    }

    private fun buildSite(i: Int) {
        // Stratified low-discrepancy sites fill the whole paper, including the far corners.
        var x = 0f
        var y = 0f
        for (attempt in 0..12) {
            val seed = i + attempt * COUNT + 1
            x = bounds.left + bounds.width() * fraction(seed * 0.754877666)
            y = bounds.top + bounds.height() * fraction(seed * 0.569840296)
            val insetX = maxOf(bounds.left + radius - x, x - bounds.right + radius, 0f)
            val insetY = maxOf(bounds.top + radius - y, y - bounds.bottom + radius, 0f)
            if (insetX * insetX + insetY * insetY <= radius * radius) break
        }
        sitesX[i] = x
        sitesY[i] = y
        born[i] = crossingPhase(x, y)
        val spark = i >= CHIP_COUNT + DUST_COUNT
        driftX[i] = ((x - cx) / far.coerceAtLeast(1f) * 19f + (seed(i, 1) - 0.5f) * 32f) * density
        driftY[i] = -(if (spark) 22f + seed(i, 2) * 48f else 8f + seed(i, 2) * 26f) * density
        lifetime[i] = if (spark) 0.15f + seed(i, 3) * 0.16f else 0.26f + seed(i, 3) * 0.22f
        sizes[i] = (when {
            spark -> 0.65f + seed(i, 4) * 0.7f
            i < CHIP_COUNT -> 1.8f + seed(i, 4) * 3.4f
            else -> 0.45f + seed(i, 4) * 0.9f
        }) * density
        spins[i] = (seed(i, 5) - 0.5f) * 260f
    }

    private fun crossingPhase(x: Float, y: Float): Float {
        val angle = atan2((y - cy).toDouble(), (x - cx).toDouble())
        val distance = hypot(x - cx, y - cy)
        var low = CinematicMotion.PHOENIX_FRONT_START
        var high = CinematicMotion.PHOENIX_FRONT_END
        repeat(12) {
            val mid = (low + high) * 0.5f
            val reveal = CinematicMotion.reveal(MotionStyle.PHOENIX, mid)
            if (frontRadius(angle, reveal, lens, far, density) < distance) low = mid else high = mid
        }
        return (low + high) * 0.5f
    }

    fun draw(canvas: Canvas, bright: Int, light: Int, phase: Float) {
        val tail = CinematicMotion.range(phase, 0f, 0.08f) *
            (1f - CinematicMotion.range(phase, 0.93f, 1f))
        for (i in 0 until COUNT) {
            val elapsed = if (opening) phase - born[i] else born[i] - phase
            if (elapsed < 0f || elapsed >= lifetime[i]) continue
            drawParticle(canvas, i, elapsed / lifetime[i], tail, bright, light)
        }
    }

    private fun drawParticle(canvas: Canvas, i: Int, age: Float, tail: Float, bright: Int, light: Int) {
        val opacity = tail * (1f - age) * CinematicMotion.range(age, 0f, 0.045f)
        if (opacity <= 0f) return
        val x = sitesX[i] + driftX[i] * age + sin(age * 5f + i) * age * 4f * density
        val y = sitesY[i] + driftY[i] * age
        val size = sizes[i] * (1f - age * 0.72f)
        when {
            i < CHIP_COUNT -> drawChip(canvas, i, x, y, size, age, opacity, bright, light)
            i < CHIP_COUNT + DUST_COUNT -> drawDust(canvas, x, y, size, opacity, light)
            else -> drawSpark(canvas, i, x, y, size, opacity, age)
        }
    }

    private fun drawChip(
        canvas: Canvas, i: Int, x: Float, y: Float, size: Float,
        age: Float, opacity: Float, bright: Int, light: Int,
    ) {
        // Dark torn flakes curl and shrink, then crumble into two tiny ash grains.
        if (age > 0.70f) {
            drawDust(canvas, x - size, y, size * 0.38f, opacity, light)
            drawDust(canvas, x + size, y - size, size * 0.32f, opacity, light)
            return
        }
        val saved = canvas.save()
        canvas.translate(x, y)
        canvas.rotate(seed(i, 6) * 360f + spins[i] * age)
        chip.rewind()
        edge.rewind()
        for (j in 0 until 6) {
            val angle = j * PI / 3
            val r = size * (0.65f + seed(i, j + 9) * 0.55f)
            val px = r * cos(angle).toFloat()
            val py = r * sin(angle).toFloat() * 0.68f
            if (j == 0) chip.moveTo(px, py) else chip.lineTo(px, py)
            if (j == 3) edge.moveTo(px, py)
            if (j > 3) edge.lineTo(px, py)
        }
        chip.close()
        paint.style = Paint.Style.FILL
        paint.color = CHAR
        paint.alpha = alpha(opacity)
        canvas.drawPath(chip, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.7f * density
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = bright
        paint.alpha = alpha(opacity * 0.95f)
        canvas.drawPath(edge, paint)
        paint.color = light
        paint.strokeWidth = 0.38f * density
        paint.alpha = alpha(opacity * (1f - age))
        canvas.drawPath(edge, paint)
        canvas.restoreToCount(saved)
    }

    private fun drawDust(canvas: Canvas, x: Float, y: Float, size: Float, opacity: Float, light: Int) {
        paint.style = Paint.Style.FILL
        paint.color = light
        paint.alpha = alpha(opacity * 0.58f)
        canvas.drawCircle(x, y, size, paint)
    }

    private fun drawSpark(canvas: Canvas, i: Int, x: Float, y: Float, size: Float, opacity: Float, age: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val dx = driftX[i] * 0.10f
        val dy = driftY[i] * 0.10f
        paint.color = GOLD_ORANGE
        paint.strokeWidth = size * 3f
        paint.alpha = alpha(opacity * 0.24f)
        canvas.drawLine(x, y, x - dx, y - dy, paint)
        paint.color = if (age < 0.45f) GOLD_LIGHT else GOLD_ORANGE
        paint.strokeWidth = size
        paint.alpha = alpha(opacity)
        canvas.drawLine(x, y, x - dx, y - dy, paint)
        paint.style = Paint.Style.FILL
        paint.color = GOLD_LIGHT
        paint.alpha = alpha(opacity)
        canvas.drawCircle(x, y, size * 0.68f, paint)
    }

    private fun alpha(value: Float): Int = (value * 255f).toInt().coerceIn(0, 255)

    private fun seed(i: Int, channel: Int): Float = fraction((i + 1) * 0.61803398875 + channel * 0.41421356237)

    private fun fraction(value: Double): Float = (value - kotlin.math.floor(value)).toFloat()

    companion object {
        // 150% of the previous 64-site budget for flakes, plus dust and a full 64 golden sparks.
        private const val CHIP_COUNT = 96
        private const val DUST_COUNT = 96
        private const val SPARK_COUNT = 64
        private const val COUNT = CHIP_COUNT + DUST_COUNT + SPARK_COUNT
        private val CHAR = 0xFF24292B.toInt()
        private val GOLD_ORANGE = 0xFFFF8B29.toInt()
        private val GOLD_LIGHT = 0xFFFFE2A1.toInt()

        fun frontRadius(angle: Double, reveal: Float, lens: Float, far: Float, density: Float): Float {
            val base = lens * 0.90f + (far * 1.20f - lens * 0.90f) * reveal
            val wave = (sin(angle * 5.0 + reveal * 3.0) * 0.43 +
                sin(angle * 11.0 - reveal * 4.0) * 0.25 +
                sin(angle * 23.0 + reveal * 5.0) * 0.17 +
                sin(angle * 47.0 - reveal * 2.0) * 0.10 +
                sin(angle * 79.0 + reveal * 7.0) * 0.05).toFloat()
            return base + wave * minOf(base * 0.22f, 22f * density) * sin(PI * reveal).toFloat()
        }
    }
}
