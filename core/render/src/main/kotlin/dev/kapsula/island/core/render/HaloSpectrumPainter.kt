package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import dev.kapsula.island.core.model.HaloSpectrumStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural Music Halo: short radial light bars dance around the camera.
 *
 * MediaSession does not expose an audio spectrum. This is deliberately
 * a visualizer-like animation, not a claim to analyze the actual audio.
 * No microphone, MediaProjection or extra permission is required.
 */
@Suppress("MagicNumber")
class HaloSpectrumPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // Cache unit vectors; do not create Paths or compute trigonometry for
    // all the bar positions on every animation frame.
    private val directions = Array(BAR_COUNT) { index ->
        val angle = index.toDouble() * (2.0 * PI / BAR_COUNT)
        cos(angle).toFloat() to sin(angle).toFloat()
    }

    fun draw(
        canvas: Canvas, visual: HaloVisual, phase: Float, growingRight: Boolean? = null,
        style: HaloSpectrumStyle = HaloSpectrumStyle.PULSE_DANCE,
    ) {
        // The outer spectrum runs independently of the inner measured progress ring.
        if (!phase.isFinite()) return
        if (visual.radiusPx <= 0f || visual.arcAlpha <= 0f) return
        val saved = canvas.save()
        if (growingRight != null) {
            // Opposite half keeps dancing while the other half grows into Island.
            val seam = visual.thicknessPx * 0.25f
            if (growingRight) {
                canvas.clipRect(0f, 0f, visual.centerX + seam, canvas.height.toFloat())
            } else {
                canvas.clipRect(visual.centerX - seam, 0f, canvas.width.toFloat(), canvas.height.toFloat())
            }
        }
        paint.shader = null
        paint.strokeWidth = (visual.thicknessPx * BAR_THICKNESS_SHARE).coerceAtLeast(1f)
        paint.color = visual.primaryColor
        val startRadius = visual.radiusPx + visual.thicknessPx / 2f + BAR_GAP_DP * visual.thicknessPx
        val amplitude = visual.thicknessPx * MAX_BAR_LENGTH_MULTIPLIER
        for (i in directions.indices) {
            val (dx, dy) = directions[i]
            val pulse = HaloDanceMath.amplitude(style, phase, i, BAR_COUNT)
            if (style == HaloSpectrumStyle.PULSE_DANCE) {
                paint.color = danceColor(visual, (dx + 1f) / 2f)
            }
            val length = visual.thicknessPx * (if (style == HaloSpectrumStyle.PULSE_DANCE) 0.65f else 1f) +
                amplitude * pulse
            paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) *
                (0.45f + 0.55f * pulse.coerceIn(0f, 1f)) * MAX_ALPHA).toInt()
            canvas.drawLine(
                visual.centerX + dx * startRadius,
                visual.centerY + dy * startRadius,
                visual.centerX + dx * (startRadius + length),
                visual.centerY + dy * (startRadius + length),
                paint,
            )
        }
        canvas.restoreToCount(saved)
    }

    private fun danceColor(v: HaloVisual, fraction: Float): Int {
        val middle = v.middleColor
        val first = if (middle != null && fraction >= 0.5f) middle else v.primaryColor
        val last = if (middle != null && fraction < 0.5f) middle else v.secondaryColor
        val t = if (middle == null) fraction else (fraction * 2f).mod(1f).let {
            if (fraction >= 1f) 1f else it
        }
        fun channel(a: Int, b: Int) = (a + (b - a) * t).toInt().coerceIn(0, 255)
        return Color.rgb(channel(Color.red(first), Color.red(last)),
            channel(Color.green(first), Color.green(last)), channel(Color.blue(first), Color.blue(last)))
    }

    private companion object {
        const val BAR_COUNT = 48
        const val BAR_THICKNESS_SHARE = 0.65f
        const val MAX_BAR_LENGTH_MULTIPLIER = 3.5f
        const val BAR_GAP_DP = 0.7f
        const val MAX_ALPHA = 255f
    }
}

/** Shared beat envelope for round cameras and waterdrop contours. All motion is synthetic. */
@Suppress("MagicNumber")
object HaloDanceMath {
    fun amplitude(style: HaloSpectrumStyle, phase: Float, index: Int, count: Int): Float {
        if (!phase.isFinite() || count <= 0) return 0f
        val t = phase.mod(1f) * (2f * PI.toFloat())
        return if (style == HaloSpectrumStyle.CLASSIC_WAVE) {
            ((0.5f + 0.5f * sin(t * 3f + index * 0.47f)) *
                (0.66f + 0.34f * sin(t * 1.7f - index * 0.21f))).coerceIn(0f, 1f)
        } else {
            val angle = index.toFloat() / count * (2f * PI.toFloat())
            val beat = cos(t * 2f).coerceAtLeast(0f)
            val bass = beat * beat * beat * beat
            val band = 0.3f + 0.7f * (0.5f + 0.5f * sin(angle * 13f + 0.6f))
            val treble = (sin(t * 4f + angle * 17f)).coerceAtLeast(0f)
            (0.08f + 0.68f * (0.15f + 0.85f * bass) * band + 0.24f * treble).coerceIn(0f, 1f)
        }
    }
}
