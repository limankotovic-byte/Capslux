package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.HaloSpectrumStyle
import dev.kapsula.island.core.model.HaloColorMotion
import dev.kapsula.island.core.model.HaloCoordinatedTransition
import dev.kapsula.island.core.model.HaloEffectKind
import dev.kapsula.island.core.model.HaloFusionEffect
import dev.kapsula.island.core.model.HaloFusionMath
import dev.kapsula.island.core.model.HaloLiquidMorph
import dev.kapsula.island.core.model.HaloTransitionMath
import dev.kapsula.island.core.model.WaterdropGeometry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Path-distance effects. Measured progress stays symmetric and independent of decoration. */
@Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")
class WaterdropHaloPainter {
    private val contour = WaterdropContour()
    private val path = Path()
    private val segment = Path()
    private val shell = Path()
    private val measure = PathMeasure()
    private val point = FloatArray(2)
    private val tangent = FloatArray(2)
    private var shader: LinearGradient? = null
    private var lastNotch: WaterdropGeometry? = null
    private var lastPrimary = 0
    private var lastSecondary = 0
    private var lastMiddle: Int? = null
    private var lastFourth: Int? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun draw(canvas: Canvas, v: HaloVisual, visibility: Float = 1f, musicPhase: Float? = null,
             musicStyle: HaloSpectrumStyle = HaloSpectrumStyle.PULSE_DANCE) {
        val notch = v.notch ?: return
        val visible = visibility.coerceIn(0f, 1f)
        if (visible <= 0f || v.arcAlpha <= 0f) return
        contour.trace(path, notch, v.notchInsetPx)
        measure.setPath(path, false)
        val mid = measure.length / 2f
        if (mid > 0f) drawRing(canvas, v, notch, visible, mid, musicPhase, musicStyle)
    }

    /** Дуга и её декор; [mid] — расстояние до середины контура, уже проверенное на > 0. */
    private fun drawRing(
        canvas: Canvas,
        v: HaloVisual,
        notch: WaterdropGeometry,
        visible: Float,
        mid: Float,
        musicPhase: Float?,
        musicStyle: HaloSpectrumStyle,
    ) {
        val span = visible * mid
        val rawPhase = v.wavePhase ?: 0f
        val phase = if (v.clockwise) rawPhase else (1f - rawPhase).mod(1f)
        val progress = v.progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        val known = progress != null || v.notificationIndicator || !v.indeterminate
        val reach = minOf(span, mid * (progress ?: if (known) 1f else 0f))
        val wave = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())
        val breath = if (v.wavePhase == null) 1f else when {
            v.effectKind == HaloEffectKind.HEARTBEAT && v.fusionEffect == HaloFusionEffect.LEGACY ->
                0.55f + 0.45f * abs(sin(phase * 4f * PI.toFloat()))
            (v.effectKind == HaloEffectKind.BREATHING || v.effectKind == HaloEffectKind.SOFT_PULSE) &&
                v.fusionEffect == HaloFusionEffect.LEGACY -> 0.55f + 0.45f * wave
            v.colorMotion == HaloColorMotion.BREATHING -> 0.60f + 0.40f * wave
            else -> 1f
        }
        paint.shader = null
        stroke(canvas, mid - span, mid + span, v.primaryColor, v.thicknessPx, v.trackAlpha * visible)
        if (reach > 0f) {
            paint.shader = paletteShader(notch, v)
            stroke(canvas, mid - reach, mid + reach, v.primaryColor, v.thicknessPx + v.glowPx * 0.6f,
                v.glowAlpha * visible * 0.4f * breath)
            stroke(canvas, mid - reach, mid + reach, v.primaryColor, v.thicknessPx, v.arcAlpha * visible * breath)
            paint.shader = null
            decorate(canvas, v, mid, reach, phase, visible)
        } else if (!known) {
            // Two traveling highlights, not a fabricated measured percentage.
            val head = span * (0.18f + 0.82f * phase)
            paired(canvas, mid, (head - span * 0.23f).coerceAtLeast(0f), head,
                v.secondaryColor, v.thicknessPx * 1.25f, v.arcAlpha * visible)
        }
        if (v.pulse > 0f) paired(canvas, mid, 0f, span, v.secondaryColor,
            v.thicknessPx + v.glowPx * v.pulse, v.arcAlpha * visible * v.pulse * 0.5f)
        if (musicPhase != null && musicPhase.isFinite()) {
            bars(canvas, v, notch, mid, span, musicPhase, visible, musicStyle)
        }
        if (visible > 0.95f) noticeDots(canvas, v, notch)
    }

    private fun noticeDots(canvas: Canvas, v: HaloVisual, notch: WaterdropGeometry) {
        if (v.noticeDots.isEmpty()) return
        val dot = (v.thicknessPx * 0.52f).coerceAtLeast(1f)
        val pitch = dot * 3.4f
        val offset = v.notchInsetPx + v.thicknessPx * 2.5f
        val sign = if (notch.horizontalEdge) {
            if (notch.tipY >= notch.edgeY) 1f else -1f
        } else if (notch.tipX >= notch.edgeX) 1f else -1f
        paint.shader = null
        paint.style = Paint.Style.FILL
        v.noticeDots.forEachIndexed { index, color ->
            val shift = (index - (v.noticeDots.size - 1) / 2f) * pitch
            val x = notch.tipX + if (notch.horizontalEdge) shift else sign * offset
            val y = notch.tipY + if (notch.horizontalEdge) sign * offset else shift
            val inside = x >= dot && x <= canvas.width - dot && y >= dot && y <= canvas.height - dot
            if (inside) {
                paint.color = color
                paint.alpha = (v.arcAlpha * 255f).toInt().coerceIn(0, 255)
                canvas.drawCircle(x, y, dot, paint)
            }
        }
        paint.style = Paint.Style.STROKE
    }

    private fun decorate(canvas: Canvas, v: HaloVisual, mid: Float, reach: Float, phase: Float, visible: Float) {
        val alpha = v.arcAlpha * visible
        val moving = v.wavePhase != null
        val mode = v.fusionEffect
        val kind = v.effectKind
        val colorShift = HaloFusionMath.colorRotation(v.colorMotion, phase) / 360f
        val auroraFlow = moving &&
            (mode == HaloFusionEffect.AURORA || mode == HaloFusionEffect.LIQUID_FLOW ||
                mode == HaloFusionEffect.LEGACY && kind == HaloEffectKind.WAVE_GRADIENT ||
                v.colorMotion != HaloColorMotion.STATIC && v.colorMotion != HaloColorMotion.ADAPTIVE)
        if (auroraFlow) {
            for (i in 0 until 12) {
                val t = i / 12f
                val wave = 0.5f + 0.5f * sin((t * 2f - phase) * 2f * PI.toFloat())
                paired(canvas, mid, reach * t, reach * (i + 1) / 12f,
                    color(v, (t + colorShift).mod(1f)),
                    v.thicknessPx * (0.65f + wave * if (mode == HaloFusionEffect.LIQUID_FLOW) 0.8f else 0.35f),
                    alpha * wave * 0.65f)
            }
        }
        when {
            mode == HaloFusionEffect.TWIN_COMET ||
                mode == HaloFusionEffect.LEGACY && kind == HaloEffectKind.COMET_ORBIT -> {
                val head = reach * phase
                for (i in 0 until 6) {
                    val end = head - reach * i / 22f
                    if (end > 0f) paired(canvas, mid, (end - reach / 22f).coerceAtLeast(0f), end,
                        color(v, i / 6f), v.thicknessPx * (1.5f - i / 8f), alpha * (1f - i / 6f))
                }
            }
            mode == HaloFusionEffect.PULSE_ECHO -> {
                for (i in 0..2) {
                    val t = (phase + i / 3f).mod(1f)
                    paired(canvas, mid, 0f, reach, color(v, t), v.thicknessPx * (1f + t * 2f),
                        alpha * (1f - t) * 0.20f)
                }
            }
            mode == HaloFusionEffect.CRYSTAL ||
                mode == HaloFusionEffect.LEGACY && kind == HaloEffectKind.ORBITING_DOTS -> {
                for (i in 0 until 5) {
                    val t = (phase + i / 5f).mod(1f)
                    val d = reach * t
                    paired(canvas, mid, d, minOf(reach, d + reach * 0.035f),
                        if (mode == HaloFusionEffect.CRYSTAL) blend(color(v, t), -1, 0.6f) else color(v, t),
                        v.thicknessPx * 1.5f, alpha)
                }
            }
            mode == HaloFusionEffect.PRECISION || mode == HaloFusionEffect.SPECTRUM ->
                paired(canvas, mid, reach * 0.88f, reach, v.secondaryColor, v.thicknessPx * 1.35f, alpha)
            mode == HaloFusionEffect.LEGACY &&
                (kind == HaloEffectKind.SEGMENTED_FLOW || kind == HaloEffectKind.MULTI_APP_SEGMENTS) -> {
                val count = if (kind == HaloEffectKind.MULTI_APP_SEGMENTS) v.segmentCount.coerceIn(2, 8) else 6
                for (i in 0 until count) {
                    val t = i.toFloat() / count
                    paired(canvas, mid, reach * (t + 0.12f / count), reach * (t + 0.82f / count),
                        v.activityColors.getOrNull(i) ?: color(v, (t + phase).mod(1f)),
                        v.thicknessPx * 1.4f, alpha * 0.8f)
                }
            }
            mode == HaloFusionEffect.LEGACY && kind == HaloEffectKind.NEON_BLOOM ->
                paired(canvas, mid, 0f, reach, v.secondaryColor, v.thicknessPx + v.glowPx * 0.4f, alpha * 0.18f)
        }
    }

    /** Only the media owner may supply musicPhase. Bars are decorative, not audio samples. */
    private fun bars(canvas: Canvas, v: HaloVisual, notch: WaterdropGeometry, mid: Float, span: Float,
                     phase: Float, visible: Float, style: HaloSpectrumStyle) {
        for (i in 0 until 20) {
            val d = mid - span + 2f * span * (i + 0.5f) / 20f
            if (!measure.getPosTan(d, point, tangent)) continue
            var nx = -tangent[1]
            var ny = tangent[0]
            if (nx * (point[0] - notch.edgeX) + ny * (point[1] - notch.edgeY) < 0f) {
                nx = -nx; ny = -ny
            }
            val pulse = if (style == HaloSpectrumStyle.CLASSIC_WAVE)
                0.5f + 0.5f * sin(phase * 6f * PI.toFloat() + i * 0.72f)
            else HaloDanceMath.amplitude(style, phase, i, 20)
            val length = v.thicknessPx *
                (if (style == HaloSpectrumStyle.PULSE_DANCE) 0.65f + 3.5f * pulse else 1f + 2.3f * pulse)
            val gap = v.thicknessPx * 1.2f
            paint.shader = null
            paint.color = color(v, i / 20f)
            paint.alpha = alpha(v.arcAlpha * visible * 0.8f)
            paint.strokeWidth = (v.thicknessPx * 0.55f).coerceAtLeast(1f)
            canvas.drawLine(point[0] + nx * gap, point[1] + ny * gap,
                point[0] + nx * (gap + length), point[1] + ny * (gap + length), paint)
        }
    }

    /** Reversible V handoff. The same cutout-aware shell path is used by the island. */
    fun drawLiquid(
        canvas: Canvas, v: HaloVisual, bounds: RectF, radius: Float, coverage: Float,
        shellVisual: HaloVisual = v,
    ) {
        val notch = v.notch ?: return
        val t = HaloLiquidMorph.railAmount(coverage)
        if (t < 1f) draw(canvas, v, 1f - t)
        if (t <= 0f || bounds.isEmpty) return
        contour.shell(shell, bounds, radius, notch)
        paint.color = shellVisual.primaryColor
        paint.shader = paletteShader(notch, shellVisual)
        paint.strokeWidth = v.thicknessPx
        paint.alpha = alpha(v.arcAlpha * t)
        canvas.drawPath(shell, paint)
        paint.shader = null
    }

    fun drawTransition(canvas: Canvas, v: HaloVisual, mode: HaloCoordinatedTransition,
                       coverage: Float, targetX: Float, targetY: Float) {
        val notch = v.notch ?: return
        val a = HaloTransitionMath.envelope(coverage) * v.arcAlpha
        if (a <= 0f) return
        paint.shader = null
        val t = HaloTransitionMath.fraction(coverage)
        when (mode) {
            HaloCoordinatedTransition.RIPPLE -> for (i in 0..1) {
                contour.trace(segment, notch, v.notchInsetPx + v.thicknessPx * t * (2f + i * 2f))
                paint.color = color(v, i.toFloat())
                paint.strokeWidth = v.thicknessPx * 0.65f
                paint.alpha = alpha(a * if (i == 0) 0.65f else 0.32f)
                canvas.drawPath(segment, paint)
            }
            HaloCoordinatedTransition.PARTICLES -> {
                contour.trace(path, notch, v.notchInsetPx)
                measure.setPath(path, false)
                paint.style = Paint.Style.FILL
                for (i in 0 until 12) {
                    if (!measure.getPosTan(measure.length * (i + 0.5f) / 12f, point, null)) continue
                    val travel = HaloTransitionMath.particleTravel(coverage, i, 12)
                    paint.color = color(v, i / 12f)
                    paint.alpha = alpha(a)
                    canvas.drawCircle(point[0] + (targetX - point[0]) * travel,
                        point[1] + (targetY - point[1]) * travel, (v.thicknessPx * 0.6f).coerceAtLeast(0.7f), paint)
                }
                paint.style = Paint.Style.STROKE
            }
            else -> Unit
        }
    }

    private fun paired(canvas: Canvas, mid: Float, from: Float, to: Float, color: Int, width: Float, opacity: Float) {
        if (to <= from) return
        stroke(canvas, mid - to, mid - from, color, width, opacity)
        stroke(canvas, mid + from, mid + to, color, width, opacity)
    }

    private fun stroke(canvas: Canvas, start: Float, end: Float, color: Int, width: Float, opacity: Float) {
        if (end <= start || opacity <= 0f) return
        segment.rewind()
        if (!measure.getSegment(start, end, segment, true)) return
        paint.color = color
        paint.strokeWidth = width.coerceAtLeast(0.5f)
        paint.alpha = alpha(opacity)
        canvas.drawPath(segment, paint)
    }

    private fun color(v: HaloVisual, value: Float): Int {
        val t = value.coerceIn(0f, 1f)
        val mid = v.middleColor ?: return blend(v.primaryColor, v.secondaryColor, t)
        val fourth = v.fourthColor
        return if (fourth != null) when {
            t < 1f / 3f -> blend(v.primaryColor, mid, t * 3f)
            t < 2f / 3f -> blend(mid, fourth, t * 3f - 1f)
            else -> blend(fourth, v.secondaryColor, t * 3f - 2f)
        } else if (t < 0.5f) blend(v.primaryColor, mid, t * 2f)
        else blend(mid, v.secondaryColor, t * 2f - 1f)
    }

    private fun paletteShader(notch: WaterdropGeometry, v: HaloVisual): LinearGradient? {
        val stale = shader == null || notch != lastNotch || v.primaryColor != lastPrimary ||
            v.secondaryColor != lastSecondary || v.middleColor != lastMiddle || v.fourthColor != lastFourth
        if (stale) {
            val colors = listOfNotNull(v.primaryColor, v.middleColor, v.fourthColor, v.secondaryColor)
            val dx = if (notch.horizontalEdge) 0f else notch.tipX - notch.edgeX
            val dy = if (notch.horizontalEdge) notch.tipY - notch.edgeY else 0f
            shader = LinearGradient(notch.edgeX + dx, notch.edgeY + dy, notch.edgeX, notch.edgeY,
                colors.toIntArray(), null, Shader.TileMode.CLAMP)
            lastNotch = notch
            lastPrimary = v.primaryColor
            lastSecondary = v.secondaryColor
            lastMiddle = v.middleColor
            lastFourth = v.fourthColor
        }
        return shader
    }

    private fun alpha(value: Float) = (value.coerceIn(0f, 1f) * 255f).toInt()
}
