package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.sin

/**
 * Animated decorative media waveform using the currently selected island palette.
 * This is NOT a microphone FFT and does not pretend to measure audio samples.
 */
@Suppress("MagicNumber") // The bars form a stylized waveform silhouette.
internal class IslandWaveformPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private var shader: LinearGradient? = null
    private var shaderBounds: ShaderBounds? = null
    private var paletteStyle: IslandRenderStyle? = null
    private var palette: List<Int> = emptyList()

    /** Cached gradient geometry: rebuilt only when the drawn band actually moves. */
    private data class ShaderBounds(val left: Float, val right: Float, val centerY: Float)

    fun draw(
        canvas: Canvas,
        bounds: RectF?,
        playing: Boolean,
        phase: Float,
        alpha: Int,
        style: IslandRenderStyle,
        density: Float,
    ) {
        val rect = bounds ?: return
        if (rect.isEmpty || alpha <= 0) return
        val n = 42
        val spacing = rect.width() / n
        val cy = rect.centerY()
        val maxAmplitude = rect.height() * 0.43f
        paint.strokeWidth = 1.6f * density
        if (paletteStyle != style) {
            paletteStyle = style
            palette = style.mediaWaveformColors()
            shader = null
        }
        paint.color = palette.first()
        paint.shader = if (palette.size > 1) {
            val band = ShaderBounds(rect.left, rect.right, cy)
            if (shader == null || band != shaderBounds) {
                shaderBounds = band
                shader = LinearGradient(
                    rect.left, cy, rect.right, cy,
                    palette.toIntArray(), null, Shader.TileMode.CLAMP,
                )
            }
            shader
        } else null
        paint.alpha = alpha
        val cycle = phase.coerceIn(0f, 1f) * PI * 2
        repeat(n) { index ->
            val x = rect.left + spacing * (index + 0.5f)
            val fade = sin(PI * index / n).coerceAtLeast(0.0)
            val standing = 0.19 + 0.81 * fade * (
                0.40 + 0.60 * kotlin.math.abs(sin(index * 0.55))
            )
            val motion = if (playing) {
                0.52 + 0.48 * kotlin.math.abs(sin(cycle + index * 0.39))
            } else 0.78
            val amplitude = (maxAmplitude * standing * motion).toFloat().coerceAtLeast(1f * density)
            canvas.drawLine(x, cy - amplitude, x, cy + amplitude, paint)
        }
        paint.shader = null
    }
}

/** Palette selection is independent of the animated phase, including after a live theme switch. */
internal fun IslandRenderStyle.mediaWaveformColors(): List<Int> =
    dualTone?.progressColors?.map { it.toInt() } ?: when {
        isNeon -> listOf(0xFF38E7FF.toInt(), 0xFF708FFF.toInt(), 0xFFE46CFF.toInt())
        isThemed -> listOf(outlineColor, accentColor).distinct()
        else -> listOf(accentColor)
    }

internal fun IslandRenderStyle.mediaGlyphColor(): Int =
    dualTone?.primary?.toInt() ?: if (isThemed) toneColors(NeonTone.VIOLET).light else accentColor
