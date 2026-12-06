package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import dev.kapsula.island.core.model.HaloEffectKind
import dev.kapsula.island.core.model.HaloEffectMath
import dev.kapsula.island.core.model.HaloProgress

/**
 * Декор выбранного эффекта (ТЗ §4). Все проходы двигают блики, яркость и ширину следа,
 * но никогда — длину измеренной дуги: она остаётся честным отражением прогресса.
 */
internal class HaloDecorPainter {
    fun draw(
        canvas: Canvas,
        visual: HaloVisual,
        oval: RectF,
        paint: Paint,
) {
        if (visual.arcAlpha <= 0f) return
        when (visual.effectKind) {
            HaloEffectKind.WAVE_GRADIENT -> drawWave(canvas, visual, oval, paint)
            HaloEffectKind.BREATHING, HaloEffectKind.HEARTBEAT, HaloEffectKind.SOFT_PULSE ->
                drawBreath(canvas, visual, oval, paint)
            HaloEffectKind.COMET_ORBIT, HaloEffectKind.ORBITING_DOTS -> drawOrbit(canvas, visual, oval, paint)
            HaloEffectKind.CIRCLE_TRACE -> drawTraceHead(canvas, visual, oval, paint)
            HaloEffectKind.SEGMENTED_FLOW -> drawSegments(canvas, visual, oval, paint)
            HaloEffectKind.NEON_BLOOM -> drawBloom(canvas, visual, oval, paint)
            HaloEffectKind.MULTI_APP_SEGMENTS -> drawMultiApp(canvas, visual, oval, paint)
        }
    }

    /**
     * Волна — локальное смещение максимума яркости вдоль **уже измеренной** дуги.
     * Длина дуги не меняется (ТЗ §4).
     */
    private fun drawWave(
        canvas: Canvas,
        visual: HaloVisual,
        oval: RectF,
        paint: Paint,
    ) {
        val phase = visual.wavePhase ?: return
        val sweep = visual.sweepDegrees
        if (sweep <= 0f) return
        val wave = HaloVisual.waveSweepDegrees().coerceAtMost(sweep)
        val travel = sweep - wave
        val start = HaloProgress.START_ANGLE_DEGREES + phase * travel
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = visual.thicknessPx
        paint.color = WAVE_HIGHLIGHT
        paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * WAVE_ALPHA_SHARE * MAX_ALPHA).toInt()
        canvas.drawArc(oval, start, wave, false, paint)
    }

    /** «Дыхание», «пульс» и «удар сердца»: яркость и ширина дуги без движения по кольцу. */
    private fun drawBreath(
        canvas: Canvas,
        visual: HaloVisual,
        oval: RectF,
        paint: Paint,
    ) {
        val phase = visual.wavePhase ?: return
        val value = HaloEffectMath.pulse(visual.effectKind, phase) ?: return
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = visual.thicknessPx * (1f + BREATH_WIDTH_SHARE * value)
        paint.color = visual.primaryColor
        val breath = BREATH_FLOOR + (1f - BREATH_FLOOR) * value
        paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * breath * MAX_ALPHA).toInt()
        canvas.drawArc(oval, HaloProgress.START_ANGLE_DEGREES, visual.sweepDegrees, false, paint)
    }

    /** Комета и орбитальные точки: блики бегут по кольцу, дуга остаётся измеренной. */
    private fun drawOrbit(
        canvas: Canvas,
        visual: HaloVisual,
        oval: RectF,
        paint: Paint,
    ) {
        val phase = visual.wavePhase ?: return
        val count = HaloEffectMath.marks(visual.effectKind)
        val sweep = visual.sweepDegrees
        if (count <= 0 || sweep <= 0f) return
        val mark = (ORBIT_SWEEP_DEGREES / count).coerceAtMost(sweep / count)
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        for (index in 0 until count) {
            val offset = (phase + index.toFloat() / count).mod(1f) * (sweep - mark)
            paint.strokeWidth = visual.thicknessPx * (1f + ORBIT_WIDTH_SHARE * index.coerceAtMost(1))
            paint.color = if (index == 0) visual.secondaryColor else visual.primaryColor
            paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * ORBIT_ALPHA_SHARE * MAX_ALPHA).toInt()
            val start = HaloProgress.START_ANGLE_DEGREES + offset
            canvas.drawArc(oval, start, mark, false, paint)
        }
    }

    /** Яркая голова на границе дуги: показывает текущее положение без изменения длины. */
    private fun drawTraceHead(
        canvas: Canvas,
        visual: HaloVisual,
        oval: RectF,
        paint: Paint,
    ) {
        val sweep = visual.sweepDegrees
        if (sweep <= 0f) return
        val trace = TRACE_SWEEP_DEGREES.coerceAtMost(sweep)
        val start = HaloProgress.START_ANGLE_DEGREES + sweep - trace
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = visual.thicknessPx * TRACE_WIDTH_SCALE
        paint.color = visual.secondaryColor
        paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * TRACE_ALPHA_SHARE * MAX_ALPHA).toInt()
        canvas.drawArc(oval, start, trace, false, paint)
    }

    /** Сегментный поток: дуга дробится на равные сегменты и «течёт» по фазе. */
    private fun drawSegments(
        canvas: Canvas,
        visual: HaloVisual,
        oval: RectF,
        paint: Paint,
    ) {
        val sweep = visual.sweepDegrees
        if (sweep <= 0f) return
        val count = HaloEffectMath.marks(visual.effectKind).coerceAtLeast(1)
        val step = sweep / count
        val gap = step * SEGMENT_GAP_SHARE
        val drift = (visual.wavePhase ?: 0f).mod(1f) * gap
        paint.shader = null
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeWidth = visual.thicknessPx
        for (index in 0 until count) {
            val start = HaloProgress.START_ANGLE_DEGREES + index * step + drift
            paint.color = if (index % 2 == 0) visual.primaryColor else visual.secondaryColor
            paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * SEGMENT_ALPHA_SHARE * MAX_ALPHA).toInt()
            canvas.drawArc(oval, start, step - gap, false, paint)
        }
    }

    /** Неоновое свечение: широкий мягкий обод вокруг измеренной дуги. */
    private fun drawBloom(
        canvas: Canvas,
        visual: HaloVisual,
        oval: RectF,
        paint: Paint,
    ) {
        val sweep = if (visual.notificationIndicator) HaloProgress.FULL_SWEEP_DEGREES else visual.sweepDegrees
        if (sweep <= 0f) return
        val glow = visual.glowPx * HaloEffectMath.glowScale(visual.effectKind)
        if (glow <= 0f) return
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = visual.thicknessPx + glow
        paint.color = visual.primaryColor
        paint.alpha = (visual.glowAlpha.coerceIn(0f, 1f) * BLOOM_ALPHA_SHARE * MAX_ALPHA).toInt()
        canvas.drawArc(oval, HaloProgress.START_ANGLE_DEGREES, sweep, false, paint)
    }

    /**
     * Цветные сегменты нескольких событий (ТЗ §7): это отметки числа задач, а не процент,
     * поэтому измеренная дуга рисуется отдельно и ничего не подменяет.
     */
    private fun drawMultiApp(
        canvas: Canvas,
        visual: HaloVisual,
        oval: RectF,
        paint: Paint,
    ) {
        val count = visual.segmentCount.coerceAtLeast(1)
        if (count <= 1) return
        val step = HaloProgress.FULL_SWEEP_DEGREES / count
        paint.shader = null
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeWidth = visual.thicknessPx * MULTI_APP_WIDTH_SCALE
        for (index in 0 until count) {
            paint.color = if (index == 0) visual.primaryColor else visual.secondaryColor
            paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * MULTI_APP_ALPHA_SHARE * MAX_ALPHA).toInt()
            val start = HaloProgress.START_ANGLE_DEGREES + index * step + step * MULTI_APP_GAP_SHARE
            val sweep = step * (1f - 2f * MULTI_APP_GAP_SHARE)
            canvas.drawArc(oval, start, sweep, false, paint)
        }
    }

    private companion object {
        const val MAX_ALPHA = 255f
        const val WAVE_ALPHA_SHARE = 0.5f
        const val WAVE_HIGHLIGHT = 0xFFEAF7FF.toInt()
        const val BREATH_WIDTH_SHARE = 0.35f
        const val BREATH_FLOOR = 0.35f
        const val ORBIT_WIDTH_SHARE = 0.5f
        const val ORBIT_ALPHA_SHARE = 0.85f
        const val ORBIT_SWEEP_DEGREES = 42f
        const val TRACE_WIDTH_SCALE = 1.6f
        const val TRACE_ALPHA_SHARE = 0.9f
        const val TRACE_SWEEP_DEGREES = 26f
        const val SEGMENT_GAP_SHARE = 0.35f
        const val SEGMENT_ALPHA_SHARE = 0.95f
        const val BLOOM_ALPHA_SHARE = 0.3f
        const val MULTI_APP_WIDTH_SCALE = 0.65f
        const val MULTI_APP_ALPHA_SHARE = 0.26f
        const val MULTI_APP_GAP_SHARE = 0.03f
    }
}
