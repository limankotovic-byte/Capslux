package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import dev.kapsula.island.core.model.CoralTideColors
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloDirection
import dev.kapsula.island.core.model.HaloEffect
import dev.kapsula.island.core.model.HaloEffectKind
import dev.kapsula.island.core.model.HaloPaletteMode
import dev.kapsula.island.core.model.HaloProgress
import dev.kapsula.island.core.model.HaloFusionEffect
import dev.kapsula.island.core.model.HaloColorMotion
import dev.kapsula.island.core.model.HaloFusionMath
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.model.WaterdropGeometry
import kotlin.math.max

/**
 * Геометрия кольца Halo вокруг объектива (ТЗ §3). Чистая арифметика без Android,
 * поэтому проверяется unit-тестом.
 */
object HaloRing {
    /**
     * Радиус осевой линии кольца: явное значение из настроек либо (при 0)
     * «край объектива + зазор + половина толщины». Внутренний край обводки всегда
     * остаётся снаружи отверстия камеры — само отверстие не закрашивается.
     */
    fun radiusPx(
        geometry: IslandGeometry,
        config: HaloConfig,
        thicknessPx: Float,
    ): Float {
        val minimum = minimumRadius(geometry, thicknessPx, config.fitCameraContour)
        if (config.fitCameraContour) return minimum
        val density = geometry.densityPxPerDp
        val requested = config.radiusDp.takeIf { it.isFinite() && it > 0f }?.times(density)
        val gap = config.gapDp.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
        return requested?.coerceAtLeast(minimum) ?: (minimum + gap * density)
    }

    /** Match the same calibrated footprint as compactPlacement(reveal = 0). */
    fun centerX(geometry: IslandGeometry, fitted: Boolean): Float {
        val fittedX = geometry.capsuleLeft + geometry.capsuleWidth / 2f
        return geometry.notch?.tipX ?: if (fitted) fittedX else geometry.cameraCenterX.toFloat()
    }

    fun centerY(geometry: IslandGeometry, fitted: Boolean): Float {
        val fittedY = geometry.capsuleTop + geometry.capsuleHeight / 2f
        return geometry.notch?.tipY ?: if (fitted) fittedY else geometry.cameraCenterY.toFloat()
    }

    internal fun minimumRadius(geometry: IslandGeometry, thicknessPx: Float, fitted: Boolean = false): Float {
        val holeRadius =
            if (fitted) {
                minOf(geometry.capsuleWidth, geometry.capsuleHeight) / 2f
            } else if (geometry.cameraDiameterPx > 0) {
                geometry.cameraDiameterPx / 2f
            } else {
                geometry.capsuleHeight / 2f
            }
        return holeRadius + thicknessPx / 2f
    }

    /** Кольцо целиком помещается в экран: иначе радиус уменьшается. */
    fun fitToScreen(
        centerX: Float,
        centerY: Float,
        radius: Float,
        screenWidthPx: Int,
        screenHeightPx: Int,
        strokeInset: Float = 0f,
    ): Float {
        val limit =
            minOf(
                minOf(centerX, screenWidthPx - centerX),
                minOf(centerY, screenHeightPx - centerY),
            )
        return minOf(radius, limit - strokeInset).coerceAtLeast(0f)
    }
}

/**
 * Один кадр кольца: измеренная доля и её оформление. Декоративная волна двигает
 * только [wavePhase] — длина дуги от неё не зависит (ТЗ §4).
 */
data class HaloVisual(
    val centerX: Float,
    val centerY: Float,
    val radiusPx: Float,
    val thicknessPx: Float,
    val glowPx: Float,
    val glowAlpha: Float,
    val trackAlpha: Float,
    val arcAlpha: Float,
    val primaryColor: Int,
    val secondaryColor: Int,
    val progress: Float?,
    val indeterminate: Boolean,
    val clockwise: Boolean,
    val wavePhase: Float?,
    /** Мягкий импульс завершения 0…1: короткое усиление свечения по всему кольцу. */
    val pulse: Float = 0f,
    /** Вид эффекта: от него зависит декор (ТЗ §4). Длину дуги он не меняет. */
    val effectKind: HaloEffectKind = HaloEffectKind.WAVE_GRADIENT,
    /** Сколько задач активно: нужно цветным сегментам разных событий (ТЗ §7). */
    val segmentCount: Int = 0,
    val middleColor: Int? = null,
    /** Full glowing notification light, never a fabricated measured progress. */
    val notificationIndicator: Boolean = false,
    val fusionEffect: HaloFusionEffect = HaloFusionEffect.LEGACY,
    val colorMotion: HaloColorMotion = HaloColorMotion.STATIC,
    val fourthColor: Int? = null,
    val activityColors: List<Int> = emptyList(),
    val noticeDots: List<Int> = emptyList(),
    val studio: StudioMaterial? = null,
    val studioDecorationPx: Float = 0f,
    val notch: WaterdropGeometry? = null,
    val notchInsetPx: Float = 0f,
) {
    val sweepDegrees: Float get() = HaloProgress.sweepDegrees(progress)

    companion object {
        const val INDETERMINATE_SWEEP_DEGREES: Float = 84f

        private const val WAVE_SWEEP_DEGREES: Float = 46f

        private const val STUDIO_DECORATION_MAX_DP = 5f

        /**
         * Собирает кадр из геометрии и настроек. [progress] = `null` — indeterminate.
         * [phase] — нормированное время эффекта (0…1), из него считается волна.
         */
        @Suppress("LongParameterList")
        fun of(
            geometry: IslandGeometry,
            config: HaloConfig,
            progress: Float?,
            phase: Float,
            effect: HaloEffect = config.effect,
            style: HaloRingStyle = HaloRingStyle.Default,
        ): HaloVisual {
            val density = geometry.densityPxPerDp
            val thickness = max(MIN_THICKNESS_DP, effect.thicknessDp.takeIf { it.isFinite() } ?: 0f) * density
            val centerX = HaloRing.centerX(geometry, config.fitCameraContour)
            val centerY = HaloRing.centerY(geometry, config.fitCameraContour)
            val radius = if (geometry.waterdrop || config.fitCameraContour) {
                // Preserve the calibrated edge even near the display edge: the canvas
                // clips only the outer stroke instead of hiding or shrinking the ring.
                HaloRing.radiusPx(geometry, config, thickness)
            } else HaloRing.fitToScreen(
                    centerX = centerX,
                    centerY = centerY,
                    radius = HaloRing.radiusPx(geometry, config, thickness),
                    screenWidthPx = geometry.screenWidthPx,
                    screenHeightPx = geometry.screenHeightPx,
                    strokeInset = thickness / 2f,
                ).takeIf { it >= HaloRing.minimumRadius(geometry, thickness) } ?: 0f
            val glow = max(0f, effect.glowRadiusDp.takeIf { it.isFinite() } ?: 0f) * density
            val opacity = style.opacity * (effect.opacityPercent / PERCENT_DIVISOR).coerceIn(0f, 1f)
            val indeterminate = progress == null && style.showIndeterminate
            // Фаза нужна любому подвижному декору: волне, дыханию, бегущим бликам и
            // комете неизвестного прогресса (иначе это «застывший» 0 %).
            val wave = if (style.animateWave) phase.mod(1f) else null
            val palette = HaloPalette.resolve(config, effect, style)
            return HaloVisual(
                centerX = centerX,
                centerY = centerY,
                radiusPx = radius,
                thicknessPx = thickness,
                glowPx = glow,
                glowAlpha = opacity * (effect.glowIntensityPercent / PERCENT_DIVISOR).coerceIn(0f, 1f),
                trackAlpha = opacity * style.trackAlphaFraction,
                arcAlpha = opacity,
                primaryColor = palette.primary,
                secondaryColor = palette.secondary,
                middleColor = palette.middle,
                fourthColor = palette.fourth,
                progress = progress,
                indeterminate = indeterminate,
                clockwise = effect.direction == HaloDirection.CLOCKWISE,
                wavePhase = wave,
                effectKind = effect.kind,
                fusionEffect = effect.withoutGeneralSpectrum().fusionEffect,
                colorMotion = effect.colorMotion,
                segmentCount = style.segmentCount,
                notificationIndicator = style.notificationIndicator,
                studio = style.studio?.takeIf { isStudioSurface(config, style) },
                studioDecorationPx = (minOf(centerX, geometry.screenWidthPx - centerX,
                    centerY, geometry.screenHeightPx - centerY) - radius - thickness)
                    .coerceIn(0f, STUDIO_DECORATION_MAX_DP * density),
                notch = geometry.notch,
                notchInsetPx = thickness / 2f + if (config.fitCameraContour) 0f else
                    config.gapDp.takeIf { it.isFinite() }?.coerceAtLeast(0f)?.times(density) ?: 0f,
            )
        }

        fun waveSweepDegrees(): Float = WAVE_SWEEP_DEGREES

        /**
         * Студийный декор на тематической подложке нужен только без явных цветов кольца
         * и собственной fusion-палитры: иначе он спорит с настройками.
         */
        private fun isStudioSurface(config: HaloConfig, style: HaloRingStyle): Boolean {
            val themed = config.useCurrentTheme && config.paletteMode == HaloPaletteMode.THEME
            if (!themed) return false
            val hasExplicitPalette = config.fusionPalette != null || config.customFusionColors.isNotEmpty()
            return !hasExplicitPalette && style.primaryColor == null && style.secondaryColor == null
        }

        private const val MIN_THICKNESS_DP = 0.5f
        private const val PERCENT_DIVISOR = 100f
    }
}

/**
 * Переопределения из темы и режима энергосбережения: цвет темы, отключённая волна
 * и отключённый indeterminate (ТЗ §8.7, §10).
 */
data class HaloRingStyle(
    val primaryColor: Int? = null,
    val secondaryColor: Int? = null,
    val opacity: Float = 1f,
    val trackAlphaFraction: Float = 0.22f,
    val animateWave: Boolean = true,
    val showIndeterminate: Boolean = true,
    val segmentCount: Int = 0,
    val themeAccent: Int = HaloEffect.DEFAULT_PRIMARY_COLOR.toInt(),
    val coralTide: Boolean = false,
    val notificationIndicator: Boolean = false,
    val themeSecondary: Int? = null,
    val themeSpectrum: List<Int> = emptyList(),
    val studio: StudioMaterial? = null,
) {
    companion object {
        val Default = HaloRingStyle()
    }
}

private data class HaloPalette(val primary: Int, val secondary: Int, val middle: Int? = null, val fourth: Int? = null) {
    companion object {
        private fun coralPalette(
            ) = HaloPalette(CoralTideColors.TIDE.toInt(),
            CoralTideColors.CORAL.toInt(),
            0xFFB1C2A4.toInt(),
        )

        /** Пользовательская палитра: 2–4 цвета, средние подставляются по размеру. */
        private fun customPalette(colors: List<Long>) = HaloPalette(
            primary = colors.first().toInt(),
            secondary = colors.last().toInt(),
            middle = colors.getOrNull(1)?.takeIf { colors.size >= MIN_TRIPLE }?.toInt(),
            fourth = colors.getOrNull(2)?.takeIf { colors.size >= MAX_COLORS }?.toInt(),
        )

        fun resolve(config: HaloConfig, effect: HaloEffect, style: HaloRingStyle): HaloPalette {
            val palette = basePalette(config, effect, style)
            return overrideWithStyle(palette, style)
        }

        /** Пользовательская палитра важнее пресета, пресет — важнее режима. */
        private fun basePalette(config: HaloConfig, effect: HaloEffect, style: HaloRingStyle): HaloPalette {
            val custom = config.customFusionColors.takeIf { it.size in MIN_COLORS..MAX_COLORS }
            val preset = config.fusionPalette
            return when {
                custom != null -> customPalette(custom)
                preset != null -> HaloPalette(preset.first.toInt(), preset.last.toInt(), preset.middle.toInt())
                else -> modePalette(config, effect, style)
            }
        }

        private fun modePalette(config: HaloConfig, effect: HaloEffect, style: HaloRingStyle): HaloPalette {
            val primary = effect.primaryColorArgb.toInt()
            return when (config.paletteMode) {
                HaloPaletteMode.THEME -> themePalette(config, style, primary)
                HaloPaletteMode.WAVE_GRADIENT -> wavePalette()
                HaloPaletteMode.SOLID -> HaloPalette(primary, primary)
                HaloPaletteMode.CUSTOM_GRADIENT -> HaloPalette(primary, effect.secondaryColorArgb.toInt())
            }
        }

        private fun themePalette(config: HaloConfig, style: HaloRingStyle, primary: Int): HaloPalette =
            when {
                !config.useCurrentTheme -> HaloPalette(primary, primary)
                style.coralTide -> coralPalette()
                style.themeSpectrum.size in MIN_COLORS..MAX_COLORS -> spectrumPalette(style.themeSpectrum)
                else -> HaloPalette(style.themeAccent, style.themeSecondary ?: style.themeAccent)
            }

        /** Спектр темы: от двух до четырёх цветов, средние берутся по размеру. */
        private fun spectrumPalette(spectrum: List<Int>): HaloPalette = HaloPalette(
            spectrum.first(),
            spectrum.last(),
            spectrum.getOrNull(1)?.takeIf { spectrum.size >= MIN_TRIPLE },
            spectrum.getOrNull(2)?.takeIf { spectrum.size >= MAX_COLORS },
        )

        /** Explicit Wave stays blue-violet independently of the app theme. */
        private fun wavePalette(): HaloPalette =
            HaloPalette(
                HaloEffect.DEFAULT_PRIMARY_COLOR.toInt(),
                HaloEffect.DEFAULT_SECONDARY_COLOR.toInt(),
                HaloEffect.DEFAULT_MID_COLOR.toInt(),
            )

        /** Явные цвета оформления перекрывают палитру, если заданы. */
        private fun overrideWithStyle(palette: HaloPalette, style: HaloRingStyle): HaloPalette {
            if (style.primaryColor == null && style.secondaryColor == null) return palette
            val first = style.primaryColor ?: palette.primary
            val last = style.secondaryColor
                ?: if (palette.primary == palette.secondary) first else palette.secondary
            return HaloPalette(first, last)
        }
    }
}

/**
 * Рисует кольцо вокруг объектива на той же канве, что и остров: неподвижный трек 360°,
 * заполненная дуга от «12 часов» по часовой стрелке и мягкое свечение одним-двумя
 * проходами. Комета для неизвестного процента двигается по фазе, но не выдаёт процент.
 */
// Отдельные проходы (трек, дуга, свечение, пульс, активности, точки) держим рядом:
// это один painter кольца, дробление по файлам разорвало бы общий RectF и краску.
@Suppress("MagicNumber", "TooManyFunctions")
class HaloPainter {
    private val decor = HaloDecorPainter()
    private val fusion = HaloFusionPainter()
    private val studioDecor = StudioHaloPainter()
    private val oval = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val matrix = Matrix()
    private var shader: SweepGradient? = null
    private var shaderKey: Long = 0L
    private var shaderMiddle: Int? = null
    private var shaderFourth: Int? = null
    private val activityOval = RectF()
    private var shaderCenterX: Float = Float.NaN
    private var shaderCenterY: Float = Float.NaN

    private val notchPainter = WaterdropHaloPainter()

    fun draw(
        canvas: Canvas,
        visual: HaloVisual,
    ) {
        if (visual.notch != null) {
            notchPainter.draw(canvas, visual)
            return
        }
        if (visual.radiusPx <= 0f || visual.thicknessPx <= 0f) return
        // Canvas.drawArc принимает только положительную дугу по часовой стрелке.
        // Отражаем весь рисунок, чтобы градиент и все эффекты сменили направление вместе.
        val save = if (visual.clockwise) null else canvas.save()
        if (save != null) canvas.scale(-1f, 1f, visual.centerX, visual.centerY)
        drawClockwise(canvas, visual)
        if (save != null) canvas.restoreToCount(save)
    }

    private fun drawClockwise(canvas: Canvas, visual: HaloVisual) {
        oval.set(
            visual.centerX - visual.radiusPx,
            visual.centerY - visual.radiusPx,
            visual.centerX + visual.radiusPx,
            visual.centerY + visual.radiusPx,
        )
        if (visual.trackAlpha > 0f) drawTrack(canvas, visual)
        if (visual.indeterminate) {
            drawIndeterminate(canvas, visual)
        } else {
            drawProgress(canvas, visual)
        }
        if (visual.fusionEffect == HaloFusionEffect.LEGACY) decor.draw(canvas, visual, oval, paint)
        else fusion.draw(canvas, if (visual.fusionEffect == HaloFusionEffect.SPECTRUM)
            visual.copy(fusionEffect = HaloFusionEffect.PRECISION) else visual, oval, paint)
        drawPulse(canvas, visual)
        drawActivities(canvas, visual)
        studioDecor.draw(canvas, visual)
        drawNoticeDots(canvas, visual)
    }

    /** Small source dots on the inward-facing side of the camera, independent of progress. */
    private fun drawNoticeDots(canvas: Canvas, v: HaloVisual) {
        if (v.noticeDots.isEmpty()) return
        val dot = (v.thicknessPx * 0.52f).coerceAtLeast(1f)
        val pitch = dot * 3.4f
        val offset = v.radiusPx + v.thicknessPx * 2.5f
        val y = if (v.centerY < canvas.height / 2f) v.centerY + offset else v.centerY - offset
        if (y - dot < 0f || y + dot > canvas.height) return
        val spread = pitch * (v.noticeDots.size - 1) / 2f
        val center = v.centerX.coerceIn(dot + spread, (canvas.width - dot - spread).coerceAtLeast(dot + spread))
        paint.shader = null
        paint.style = Paint.Style.FILL
        v.noticeDots.forEachIndexed { i, color ->
            paint.color = color
            paint.alpha = (v.arcAlpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(center + (i - (v.noticeDots.size - 1) / 2f) * pitch, y, dot, paint)
        }
        paint.style = Paint.Style.STROKE
    }

    /** Thin outer rail distinct from the measured arc, bounded by the viewport. */
    private fun drawActivities(canvas: Canvas, v: HaloVisual) {
        if (v.activityColors.size < 2) return
        val r = v.radiusPx + v.thicknessPx * 1.8f
        if (r + v.thicknessPx > minOf(v.centerX, v.centerY, canvas.width - v.centerX, canvas.height - v.centerY)) return
        activityOval.set(v.centerX - r, v.centerY - r, v.centerX + r, v.centerY + r)
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = v.thicknessPx * 0.58f
        val step = 360f / v.activityColors.size
        v.activityColors.forEachIndexed { i, color ->
            paint.color = color
            paint.alpha = (v.arcAlpha * 220f).toInt().coerceIn(0, 255)
            canvas.drawArc(activityOval, -90f + i * step + 6f, step - 12f, false, paint)
        }
    }

    /** Импульс завершения: круг 360° чуть ярче и шире, затем возвращается к норме. */
    private fun drawPulse(canvas: Canvas, visual: HaloVisual) {
        if (visual.pulse <= 0f) return
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = visual.thicknessPx + visual.glowPx * visual.pulse
        paint.color = visual.secondaryColor
        paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * visual.pulse.coerceIn(0f, 1f) * MAX_ALPHA).toInt()
        canvas.drawArc(oval, HaloProgress.START_ANGLE_DEGREES, HaloProgress.FULL_SWEEP_DEGREES, false, paint)
    }

    private fun drawTrack(canvas: Canvas, visual: HaloVisual) {
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = visual.thicknessPx
        paint.color = visual.primaryColor
        paint.alpha = (visual.trackAlpha.coerceIn(0f, 1f) * MAX_ALPHA).toInt()
        canvas.drawArc(oval, HaloProgress.START_ANGLE_DEGREES, HaloProgress.FULL_SWEEP_DEGREES, false, paint)
    }

    private fun drawProgress(canvas: Canvas, visual: HaloVisual) {
        val sweep = if (visual.notificationIndicator) 360f
            else visual.sweepDegrees
        if (sweep <= 0f) return
        val start = HaloProgress.START_ANGLE_DEGREES
        if (visual.glowPx > 0f && visual.glowAlpha > 0f) {
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = visual.thicknessPx + visual.glowPx
            paint.color = visual.primaryColor
            paint.alpha = (visual.glowAlpha.coerceIn(0f, 1f) * GLOW_ALPHA_SHARE * MAX_ALPHA).toInt()
            canvas.drawArc(oval, start, sweep, false, paint)
        }
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = visual.thicknessPx
        paint.color = visual.primaryColor
        paint.shader = gradient(visual)
        paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * MAX_ALPHA).toInt()
        canvas.drawArc(oval, start, sweep, false, paint)
        paint.shader = null
    }

    /** Неизвестный процент: движущаяся дуга без цифры и без псевдозаполнения (ТЗ §2.2). */
    private fun drawIndeterminate(canvas: Canvas, visual: HaloVisual) {
        val phase = (visual.wavePhase ?: 0f).mod(1f)
        val sweep = HaloVisual.INDETERMINATE_SWEEP_DEGREES
        val start = HaloProgress.START_ANGLE_DEGREES + phase * HaloProgress.FULL_SWEEP_DEGREES
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = visual.thicknessPx
        paint.color = visual.primaryColor
        paint.shader = gradient(visual)
        paint.alpha = (visual.arcAlpha.coerceIn(0f, 1f) * MAX_ALPHA).toInt()
        canvas.drawArc(oval, start, sweep, false, paint)
        paint.shader = null
    }

    /** Same angular palette for the ring and the morph rail. */
    internal fun contourGradient(visual: HaloVisual): SweepGradient? {
        val shader = gradient(visual) ?: return null
        if (!visual.clockwise) {
            matrix.postScale(-1f, 1f, visual.centerX, visual.centerY)
            shader.setLocalMatrix(matrix)
        }
        return shader
    }

    private fun gradient(visual: HaloVisual): SweepGradient? {
        val flat = visual.primaryColor == visual.secondaryColor &&
            visual.middleColor == null && visual.fourthColor == null
        if (flat) return null
        val key = visual.primaryColor.toLong() shl 32 or (visual.secondaryColor.toLong() and 0xFFFFFFFFL)
        val result = shader?.takeIf { isReusable(key, visual) } ?: createGradient(visual, key)
        matrix.setRotate(
            HaloProgress.START_ANGLE_DEGREES + HaloFusionMath.colorRotation(visual.colorMotion, visual.wavePhase ?: 0f),
            visual.centerX,
            visual.centerY,
        )
        result.setLocalMatrix(matrix)
        return result
    }

    private fun createGradient(visual: HaloVisual, key: Long): SweepGradient {
        val mid = visual.middleColor ?: blend(visual.primaryColor, visual.secondaryColor, MID_COLOR_FRACTION)
        val fourth = visual.fourthColor
        val colors = if (
            fourth == null) intArrayOf(visual.primaryColor,
            mid,
            visual.secondaryColor,
            visual.primaryColor,
        )
            else intArrayOf(visual.primaryColor, mid, fourth, visual.secondaryColor, visual.primaryColor)
        val positions = if (fourth == null) floatArrayOf(0f, MID_POSITION, SECONDARY_POSITION, 1f)
            else floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val created = SweepGradient(visual.centerX, visual.centerY, colors, positions)
        // SweepGradient начинается с «3 часов»: поворачиваем шейдер на −90°, чтобы
        // начало градиента совпало с точкой «12 часов», как и сама дуга.
        matrix.setRotate(HaloProgress.START_ANGLE_DEGREES, visual.centerX, visual.centerY)
        created.setLocalMatrix(matrix)
        shader = created
        shaderKey = key
        shaderMiddle = visual.middleColor
        shaderFourth = visual.fourthColor
        shaderCenterX = visual.centerX
        shaderCenterY = visual.centerY
        return created
    }

    private fun isReusable(key: Long, visual: HaloVisual): Boolean =
        key == shaderKey && visual.middleColor == shaderMiddle && visual.fourthColor == shaderFourth &&
            visual.centerX == shaderCenterX && visual.centerY == shaderCenterY

    private companion object {
        const val MAX_ALPHA = 255f
        const val GLOW_ALPHA_SHARE = 0.45f
        const val MID_COLOR_FRACTION = 0.5f
        const val MID_POSITION = 0.33f
        const val SECONDARY_POSITION = 0.66f
    }
}

/** Линейная интерполяция ARGB: нужна для середины градиента по умолчанию. */
@Suppress("MagicNumber")
internal fun blend(from: Int, to: Int, fraction: Float): Int {
    val t = fraction.coerceIn(0f, 1f)
    val a = ((from ushr 24 and 0xFF) + ((to ushr 24 and 0xFF) - (from ushr 24 and 0xFF)) * t).toInt()
    val r = ((from ushr 16 and 0xFF) + ((to ushr 16 and 0xFF) - (from ushr 16 and 0xFF)) * t).toInt()
    val g = ((from ushr 8 and 0xFF) + ((to ushr 8 and 0xFF) - (from ushr 8 and 0xFF)) * t).toInt()
    val b = ((from and 0xFF) + ((to and 0xFF) - (from and 0xFF)) * t).toInt()
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

/** Палитра кольца принимает от двух до четырёх цветов. */
private const val MIN_COLORS = 2
private const val MIN_TRIPLE = 3
private const val MAX_COLORS = 4
