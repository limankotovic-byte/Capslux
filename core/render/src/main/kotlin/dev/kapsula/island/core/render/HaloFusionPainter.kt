package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import dev.kapsula.island.core.model.HaloFusionEffect
import dev.kapsula.island.core.model.HaloFusionMath
import dev.kapsula.island.core.model.HaloProgress
import kotlin.math.PI
import kotlin.math.sin

/** Bounded decoration over the real progress arc. No new allocations per segment. */
@Suppress("MagicNumber", "LongParameterList")
internal class HaloFusionPainter {
    private val outer = RectF()
    private val spectrum = HaloSpectrumPainter()

    fun draw(canvas: Canvas, v: HaloVisual, oval: RectF, paint: Paint) {
        if (v.arcAlpha <= 0f) return
        val phase = v.wavePhase ?: 0f
        val sweep = sweepDegrees(v)
        if (sweep <= 0f) return
        val start = HaloProgress.START_ANGLE_DEGREES + if (v.indeterminate) phase * 360f else 0f
        paint.shader = null
        paint.strokeCap = Paint.Cap.BUTT
        when (v.fusionEffect) {
            HaloFusionEffect.AURORA, HaloFusionEffect.LIQUID_FLOW ->
                drawWave(canvas, v, oval, paint, start, sweep, phase)
            HaloFusionEffect.TWIN_COMET -> drawTwinComet(canvas, v, oval, paint, start, sweep, phase)
            HaloFusionEffect.PULSE_ECHO -> drawPulseEcho(canvas, v, oval, paint, start, sweep, phase)
            HaloFusionEffect.CRYSTAL -> drawCrystal(canvas, v, oval, paint, start, sweep, phase)
            HaloFusionEffect.SPECTRUM -> spectrum.draw(canvas, v, phase)
            HaloFusionEffect.PRECISION -> drawPrecision(canvas, v, oval, paint, start, sweep, phase)
            HaloFusionEffect.LEGACY -> Unit
        }
        paint.shader = null
    }

    /** Длина дуги: индикатор уведомления замыкает круг, неизвестный прогресс крутится. */
    private fun sweepDegrees(v: HaloVisual): Float = when {
        v.notificationIndicator -> FULL_SWEEP
        v.indeterminate -> HaloVisual.INDETERMINATE_SWEEP_DEGREES
        else -> v.sweepDegrees
    }

    /** Aurora и Liquid Flow: волна по всей дуге, разная амплитуда толщины. */
    private fun drawWave(
        canvas: Canvas,
        v: HaloVisual,
        oval: RectF,
        paint: Paint,
        start: Float,
        sweep: Float,
        phase: Float,
    ) {
        val step = sweep / WAVE_SEGMENTS
        for (i in 0 until WAVE_SEGMENTS) {
            val f = i.toFloat() / WAVE_SEGMENTS
            val wave = 0.5f + 0.5f * sin((f * 3f - phase * 2f) * 2f * PI.toFloat())
            val width = if (v.fusionEffect == HaloFusionEffect.LIQUID_FLOW) {
                0.75f + wave * 0.9f
            } else {
                0.85f + wave * 0.35f
            }
            arc(canvas, v, oval, paint, start + i * step, step, width, 0.35f + wave * 0.6f, color(v, f, phase))
        }
    }

    /** Twin Comet: две кометы навстречу друг другу с затухающим хвостом. */
    private fun drawTwinComet(
        canvas: Canvas,
        v: HaloVisual,
        oval: RectF,
        paint: Paint,
        start: Float,
        sweep: Float,
        phase: Float,
    ) {
        val span = minOf(COMET_SPAN, sweep * 0.5f)
        for (comet in 0..1) {
            val pos = if (comet == 0) phase else 1f - phase
            val head = (sweep - span) * pos
            for (i in 0..COMET_SEGMENTS) {
                val f = i / (COMET_SEGMENTS + 1f)
                val offset = if (comet == 0) head + span * f else head + span * (1f - f)
                val length = minOf(span / (COMET_SEGMENTS + 1f), sweep - offset)
                arc(
                    canvas, v, oval, paint, start + offset, length,
                    0.8f + f * 0.8f, f * f, color(v, comet * 0.5f + f * 0.12f, phase),
                )
            }
        }
    }

    /** Pulse Echo: три расходящихся кольца, поэтому вырез камеры остаётся чистым. */
    private fun drawPulseEcho(
        canvas: Canvas,
        v: HaloVisual,
        oval: RectF,
        paint: Paint,
        start: Float,
        sweep: Float,
        phase: Float,
    ) {
        for (echo in 0..2) {
            val f = (phase + echo / 3f).mod(1f)
            val growth = v.thicknessPx * f * 2.5f
            outer.set(oval)
            outer.inset(-growth, -growth)
            arc(
                canvas, v, outer, paint, start, sweep,
                0.35f + (1f - f) * 0.4f, (1f - f) * (1f - f) * 0.6f, color(v, echo / 3f, phase),
            )
        }
    }

    /** Crystal: пять коротких бликов, бегущих по дуге. */
    private fun drawCrystal(
        canvas: Canvas,
        v: HaloVisual,
        oval: RectF,
        paint: Paint,
        start: Float,
        sweep: Float,
        phase: Float,
    ) {
        val span = minOf(CRYSTAL_SPAN, sweep / 5f)
        for (facet in 0..4) {
            val f = (phase + facet / 5f).mod(1f)
            arc(
                canvas, v, oval, paint, start + f * (sweep - span), span, 0.7f, 0.85f,
                blend(color(v, f, phase), 0xFFFFFFFF.toInt(), 0.72f),
            )
        }
    }

    /** Precision: короткий плотный штрих на конце измеренной дуги. */
    private fun drawPrecision(
        canvas: Canvas,
        v: HaloVisual,
        oval: RectF,
        paint: Paint,
        start: Float,
        sweep: Float,
        phase: Float,
    ) {
        val span = minOf(PRECISION_SPAN, sweep)
        arc(canvas, v, oval, paint, start + sweep - span, span, 1.25f, 0.95f, color(v, sweep / 360f, phase))
    }

    private fun arc(
        canvas: Canvas,
        v: HaloVisual,
        oval: RectF,
        p: Paint,
        start: Float,
        sweep: Float,
        width: Float,
        alpha: Float,
        color: Int,
    ){
        if (sweep <= 0f) return
        p.strokeWidth = v.thicknessPx * width
        p.color = color
        p.alpha = (255f * v.arcAlpha * alpha).toInt().coerceIn(0, 255)
        canvas.drawArc(oval, start, sweep, false, p)
    }

    private fun color(v: HaloVisual, fraction: Float, phase: Float): Int {
        val position = (fraction + HaloFusionMath.colorRotation(v.colorMotion, phase) / 360f).mod(1f)
        val f = position * 3f
        val mid = v.middleColor ?: blend(v.primaryColor, v.secondaryColor, 0.5f)
        v.fourthColor?.let { fourth ->
            val q = position * 4f
            return when {
                q < 1f -> blend(v.primaryColor, mid, q)
                q < 2f -> blend(mid, fourth, q - 1f)
                q < 3f -> blend(fourth, v.secondaryColor, q - 2f)
                else -> blend(v.secondaryColor, v.primaryColor, q - 3f)
            }
        }
        return when {
            f < 1f -> blend(v.primaryColor, mid, f)
            f < 2f -> blend(mid, v.secondaryColor, f - 1f)
            else -> blend(v.secondaryColor, v.primaryColor, f - 2f)
        }
    }
}

/** Полный круг для индикатора уведомления. */
private const val FULL_SWEEP = 360f

/** Волна рисуется сегментами: больше — плавнее, но дороже. */
private const val WAVE_SEGMENTS = 32
private const val COMET_SPAN = 54f
private const val COMET_SEGMENTS = 9
private const val CRYSTAL_SPAN = 16f
private const val PRECISION_SPAN = 12f
