package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.SystemClock
import dev.kapsula.island.core.model.OngoingClock
import dev.kapsula.island.core.model.OngoingClockMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Native Canvas time dial in the same inflated cyan-violet glass language as
 * the reference. Uses real provider-reported values only.
 *
 * When a countdown's original total duration is not available, the ring shows
 * a subtle seconds hand rather than inventing a 0-100% completion percentage.
 */
@Suppress("MagicNumber") // Visual radii, angles, and alpha stops are design tokens.
internal class OngoingClockPainter(assets: android.content.res.AssetManager? = null) {
    private val typefaces = TypefaceCache(assets)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val timeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isSubpixelText = true
    }
    private val hintText = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val circle = RectF()

    /** Resolved colors for one dial frame. */
    private class DialPalette(
        val themed: Boolean,
        val cyan: Int,
        val violet: Int,
        val track: Int,
        val alpha: Int,
    )

    fun draw(
        canvas: Canvas,
        bounds: RectF?,
        content: IslandContent,
        alpha: Int,
        density: Float,
        style: IslandRenderStyle,
    ) {
        val clock = content.clock ?: return
        val dial = bounds?.takeIf { alpha > 0 && it.width() > 0f && it.height() > 0f } ?: return
        val now = SystemClock.elapsedRealtime()
        val time = clock.timeAt(now)
        val diameter = minOf(dial.width(), dial.height())
        val radius = diameter * DIAL_RADIUS_SHARE
        val cx = dial.centerX()
        val cy = dial.centerY()
        circle.set(cx - radius, cy - radius, cx + radius, cy + radius)
        val palette = paletteOf(style, alpha)

        val reveal = (alpha / 255f).coerceIn(0f, 1f)
        val scale = 0.84f + 0.16f * (1f - (1f - reveal) * (1f - reveal))
        val saved = canvas.save()
        canvas.scale(scale, scale, cx, cy)
        drawTrack(canvas, palette, density)
        drawTicks(canvas, palette, cx, cy, radius, density)
        val totalFraction = clock.remainingFraction(now)
        val secondFraction = time?.let { (it % (MILLIS_PER_SECOND * SECONDS_PER_MINUTE)).toFloat() /
            (MILLIS_PER_SECOND * SECONDS_PER_MINUTE) }
        drawProgress(canvas, palette, totalFraction ?: secondFraction, time, cx, cy, density)
        if (time != null && totalFraction == null) {
            drawSecondHand(canvas, palette, time, cx, cy, radius, density)
        }
        drawTimeText(canvas, clock, style, palette, now, cx, cy, density)
        drawHint(canvas, clock, palette, time, cx, cy, radius, density)
        canvas.restoreToCount(saved)
    }

    private fun paletteOf(style: IslandRenderStyle, alpha: Int): DialPalette =
        DialPalette(
            themed = style.isThemed,
            cyan = if (style.isThemed) style.toneColors(NeonTone.BLUE).bright else style.accentColor,
            violet = if (style.isThemed) style.toneColors(NeonTone.VIOLET).bright else style.outlineColor,
            track = style.textSecondaryColor,
            alpha = alpha.coerceIn(0, 255),
        )

    /** The resting dial: a soft outer glow and a muted full ring. */
    private fun drawTrack(canvas: Canvas, palette: DialPalette, density: Float) {
        glow.shader = null
        glow.color = if (palette.themed) palette.cyan else palette.track
        glow.alpha = (palette.alpha * 0.08f).toInt()
        glow.strokeWidth = 12f * density
        canvas.drawArc(circle, START_DEGREES, FULL_SWEEP, false, glow)

        paint.style = Paint.Style.STROKE
        paint.shader = null
        paint.color = palette.track
        paint.alpha = (palette.alpha * 0.23f).toInt()
        paint.strokeWidth = 5.5f * density
        canvas.drawArc(circle, START_DEGREES, FULL_SWEEP, false, paint)
    }

    private fun drawTicks(
        canvas: Canvas, palette: DialPalette, cx: Float, cy: Float, radius: Float, density: Float,
    ) {
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.color = palette.track
        repeat(60) { index ->
            val major = index % 5 == 0
            val angle = (index * 6f - 90f) * PI / 180.0
            val outer = radius - 8f * density
            val inner = outer - (if (major) 5f else 2f) * density
            if (inner > 0f) {
                paint.strokeWidth = (if (major) 1.5f else 0.8f) * density
                paint.alpha = if (major) palette.alpha / 2 else palette.alpha / 5
                val x = cos(angle).toFloat()
                val y = sin(angle).toFloat()
                canvas.drawLine(cx + x * inner, cy + y * inner, cx + x * outer, cy + y * outer, paint)
            }
        }
    }

    /** The provider-reported progress arc, or a minute hand when no total exists. */
    private fun drawProgress(
        canvas: Canvas,
        palette: DialPalette,
        totalFraction: Float?,
        time: Long?,
        cx: Float,
        cy: Float,
        density: Float,
    ) {
        val sweep =
            when {
                totalFraction != null -> FULL_SWEEP * totalFraction
                // This trace is a second hand in the current minute, not a timer
                // completion gauge. The optional total is never extrapolated.
                time != null -> MINUTE_HAND_SWEEP
                else -> 0f
            }
        if (sweep <= 0f) return
        paint.shader =
            if (palette.themed) {
                SweepGradient(
                    cx, cy,
                    intArrayOf(palette.cyan, palette.violet, palette.violet, palette.cyan),
                    floatArrayOf(0f, 0.42f, 0.82f, 1f),
                )
            } else {
                null
            }
        paint.color = palette.cyan
        paint.alpha = palette.alpha
        paint.strokeWidth = 5.5f * density
        paint.style = Paint.Style.STROKE
        canvas.drawArc(circle, START_DEGREES, sweep, false, paint)
        paint.shader = null
    }

    private fun drawSecondHand(
        canvas: Canvas,
        palette: DialPalette,
        time: Long,
        cx: Float,
        cy: Float,
        radius: Float,
        density: Float,
    ) {
        val seconds = (time % (MILLIS_PER_SECOND * SECONDS_PER_MINUTE)).toFloat() / MILLIS_PER_SECOND
        val rotation = seconds / SECONDS_PER_MINUTE
        val angle = (START_DEGREES + FULL_SWEEP * rotation) * PI / 180.0
        val dotX = cx + cos(angle).toFloat() * radius
        val dotY = cy + sin(angle).toFloat() * radius
        paint.style = Paint.Style.FILL
        paint.color = palette.cyan
        paint.alpha = palette.alpha
        canvas.drawCircle(dotX, dotY, 4f * density, paint)
    }

    private fun drawTimeText(
        canvas: Canvas,
        clock: OngoingClock,
        style: IslandRenderStyle,
        palette: DialPalette,
        now: Long,
        cx: Float,
        cy: Float,
        density: Float,
    ) {
        val value = clock.displayAt(now)
        timeText.typeface = typefaces.get(style.typefaceFamily, bold = true)
        timeText.textSize = if (value.length > TIME_TEXT_SHORT_CHARS) 24f * density else 30f * density
        val available = circle.width() * 0.78f
        val measured = timeText.measureText(value)
        if (measured > available && available > 0f) timeText.textSize *= available / measured
        timeText.color = style.textPrimaryColor
        timeText.alpha = palette.alpha
        val baseline = cy - (timeText.ascent() + timeText.descent()) * 0.5f
        canvas.drawText(value, cx, baseline, timeText)
    }

    private fun drawHint(
        canvas: Canvas,
        clock: OngoingClock,
        palette: DialPalette,
        time: Long?,
        cx: Float,
        cy: Float,
        radius: Float,
        density: Float,
    ) {
        hintText.textSize = 9f * density
        hintText.typeface = Typeface.DEFAULT_BOLD
        hintText.color = if (clock.running) palette.cyan else palette.violet
        hintText.alpha = (palette.alpha * 0.80f).toInt()
        val label =
            when {
                time == null -> "—"
                !clock.running -> "II"
                clock.mode == OngoingClockMode.COUNTDOWN -> "↓"
                else -> "●"
            }
        canvas.drawText(label, cx, cy + radius * 0.59f, hintText)
    }

    private companion object {
        const val START_DEGREES = -90f
        const val FULL_SWEEP = 360f
        const val MINUTE_HAND_SWEEP = 300f
        const val DIAL_RADIUS_SHARE = 0.42f
        const val TIME_TEXT_SHORT_CHARS = 5
        const val MILLIS_PER_SECOND = 1_000L
        const val SECONDS_PER_MINUTE = 60L
    }
}
