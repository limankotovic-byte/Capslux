package dev.kapsula.island.core.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.kapsula.island.core.model.CompanionMotion
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.MotionTokens
import dev.kapsula.island.core.model.MotionStyle
import dev.kapsula.island.core.model.CardMotionProfile
import dev.kapsula.island.core.model.CinematicMotion

/** Draws the capsule and expanded card for both the overlay and settings preview. */
@Suppress("TooManyFunctions", "LargeClass")
class IslandRenderer(assets: android.content.res.AssetManager? = null) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true }
    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lyricsPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val titleMetrics = Paint.FontMetrics()
    private val subtitleMetrics = Paint.FontMetrics()
    private val textMetrics = Paint.FontMetrics()

    private val valuePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }

    private val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val cardLayoutEngine = CardLayoutEngine(pillTextPaint)
    private val artworkRect = RectF()
    private val artworkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }

    private val rect = RectF()
    /** Current rendered surface, shared with the Halo outline compositor on the same frame. */
    val currentSurfaceBounds: RectF get() = RectF(rect)
    var joinedCompanionDrawn: Boolean = false
        private set
    var currentSurfaceRadius: Float = 0f
        private set
    private val shadowRect = RectF()
    private val clip = Path()
    private val crt = CrtCardPainter()
    private val cinematic = CinematicCardPainter()
    private var frameStyle = MotionStyle.ACCENT
    private var frameProgress = 1f
    private var activeContour: Path? = null
    private val waterdropContour = WaterdropContour()
    private val waterdropPath = Path()
    private val waterdropCutoutMask = Path()
    private val glyphPainter = IslandGlyphPainter()
    private val typefaces = TypefaceCache(assets)
    private val controls = CardControlsPainter(assets)
    private val clocks = OngoingClockPainter(assets)
    private val waveform = IslandWaveformPainter()
    private val waveformRect = RectF()
    private val themePainters = ThemePainterCache()

    /** Тема сама выбирает характер света: неон или сапфировое стекло. */
    private fun themed(style: IslandRenderStyle): NeonPainter = themePainters.painter(style)
    private val searchPainter = SearchPainter()
    private val heroes = CardHeroPainter()

    /** Вторая капсула рядом с островом (05 §4.1, P-2). */
    val companion = CompanionRenderer(assets)

    // Единый проход отрисовки: компакт/карточка, обмен, компаньон и CRT-ветки в одном кадре.
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    fun render(
        canvas: Canvas,
        geometry: IslandGeometry,
        progress: Float,
        contentAlpha: Float,
        content: IslandContent,
        collapsedStyle: IslandRenderStyle = IslandRenderStyle.Default,
        expandedStyle: IslandRenderStyle = collapsedStyle,
        cardExtraHeightDp: Float = 0f,
        pillReveal: Float = 1f,
        pillContent: IslandContent = content,
        animationPhase: Float = 0f,
        previousLabel: String? = null,
        labelSwap: Float = 1f,
        sheenPhase: Float = animationPhase,
        suppressOutline: Boolean = false,
        exchangeFrom: IslandContent? = null,
        exchangeProgress: Float = 1f,
        companionTransition: CompanionTransition? = null,
        backgroundBlur: ((RectF, Float) -> Boolean)? = null,
        resizedCardBounds: RectF? = null,
        chargePhase: Float = animationPhase,
        motionStyle: MotionStyle = MotionStyle.ACCENT,
        sharedHaloRim: ((Canvas, RectF, Float) -> Unit)? = null,
    ) {
        // Пружина может перелетать цель: до 6 % оставляем, чтобы отскок был виден.
        val phase = progress.coerceIn(0f, MAX_OVERSHOOT)
        frameStyle = motionStyle.effective
        frameProgress = phase
        val pill = interpolatedPillRect(
            geometry, pillContent, collapsedStyle, pillReveal, exchangeFrom, exchangeProgress,
        )
        val cardLayout = if (phase > 0f) layout(geometry, content, cardExtraHeightDp) else null
        val card = resizedCardBounds ?: cardLayout?.card ?: pill
        val crtFrameActive =
            geometry.notch?.horizontalEdge != false && frameStyle == MotionStyle.CRT &&
                phase > 0f && phase < 1f && cardLayout != null
        if (crtFrameActive) {
            val saved = clipPhysicalNotch(canvas, geometry)
            try {
                renderCrt(canvas, geometry, pill, card, cardLayout, content, pillContent, collapsedStyle, expandedStyle,
                    phase, pillReveal, animationPhase, sheenPhase, chargePhase, cardExtraHeightDp,
                    backgroundBlur)
            } finally { canvas.restoreToCount(saved) }
            return
        }
        val cinematicActive =
            geometry.notch?.horizontalEdge != false && CardMotionProfile.isCinematic(frameStyle) &&
                phase > 0f && phase < 1f && cardLayout != null
        if (cinematicActive) {
            val saved = clipPhysicalNotch(canvas, geometry)
            try {
                renderCinematic(
                    canvas, geometry, pill, card, cardLayout, content, pillContent, collapsedStyle, expandedStyle,
                    phase, pillReveal, animationPhase, sheenPhase, chargePhase, cardExtraHeightDp,
                    backgroundBlur,
                )
            } finally { canvas.restoreToCount(saved) }
            return
        }
        // Ширину не перелетаем: 6 % фазы здесь — это больше сотни пикселей.
        val widthTiming = if (frameStyle == MotionStyle.SPRING) ELASTIC_WIDTH_PHASE else WIDTH_PHASE
        val notchMotion = if (geometry.waterdrop && frameStyle != MotionStyle.SPRING)
            dev.kapsula.island.core.model.WaterdropMotion.frame(frameStyle, phase) else null
        val sideNotch = geometry.notch?.horizontalEdge == false
        val widthPhase = notchMotion?.let { if (sideNotch) it.inward else it.along }
            ?: (phase / widthTiming).coerceIn(0f, 1f)
        val heightPhase = notchMotion?.let { if (sideNotch) it.along else it.inward }
            ?: ((phase - HEIGHT_DELAY) / (1f - HEIGHT_DELAY)).coerceIn(0f, MAX_HEIGHT_OVERSHOOT)
        rect.set(
            lerp(pill.left, card.left, widthPhase),
            lerp(pill.top, card.top, heightPhase),
            lerp(pill.right, card.right, widthPhase),
            lerp(pill.bottom, card.bottom, heightPhase).coerceAtMost(geometry.screenHeightPx.toFloat()),
        )
        if (frameStyle == MotionStyle.SPRING && progress < 0f && !geometry.waterdrop) {
            elasticLanding(geometry, pill, progress)
        }
        val pillRadius = (if (progress < 0f && frameStyle == MotionStyle.SPRING) rect.height() else pill.height()) /
            2f * collapsedStyle.cornerRadiusFraction
        val cardRadius = minOf(card.height() / 2f, IslandTokens.CARD_MAX_RADIUS_DP * geometry.densityPxPerDp) *
            expandedStyle.cornerRadiusFraction
        val safetyPhase = if (progress < 0f && frameStyle == MotionStyle.SPRING) 1f else phase
        val radius = cameraSafeRadius(geometry, lerp(pillRadius, cardRadius, phase), safetyPhase, heightPhase)
        currentSurfaceRadius = radius
        activeContour = geometry.notch?.takeUnless { geometry.expandedAsCard && phase >= 1f }?.let {
            waterdropContour.shell(waterdropPath, rect, radius, it)
            waterdropPath
        }
        joinedCompanionDrawn = !geometry.waterdrop && companionTransition != null && phase <= 0f &&
            companion.drawJoined(canvas, geometry, companionTransition, rect, radius, pillContent, collapsedStyle)
        if (!joinedCompanionDrawn) drawIslandSurface(
            canvas, geometry, radius, phase, if (phase < SURFACE_TONE_SWITCH) pillContent else content,
            collapsedStyle, expandedStyle, suppressOutline || sharedHaloRim != null,
            activeContour == null && backgroundBlur?.invoke(rect, radius) == true,
        )

        if (!joinedCompanionDrawn) sharedHaloRim?.invoke(canvas, rect, radius)
        drawBatteryHero(canvas, geometry, phase, content, expandedStyle, radius)
        drawContents(
            canvas, geometry, phase, pillReveal, pillContent, content, collapsedStyle, expandedStyle,
            cardLayout, cardExtraHeightDp, animationPhase, previousLabel, labelSwap,
            exchangeFrom, exchangeProgress, sheenPhase, chargePhase, contentAlpha, radius,
        )
    }

    private fun clipPhysicalNotch(canvas: Canvas, geometry: IslandGeometry): Int {
        val save = canvas.save()
        geometry.notch?.let {
            waterdropContour.trace(waterdropCutoutMask, it, closed = true)
            canvas.clipOutPath(waterdropCutoutMask)
        }
        return save
    }

    private fun setNotchContour(geometry: IslandGeometry, radius: Float, expanded: Boolean) {
        activeContour = geometry.notch?.takeUnless { expanded && geometry.expandedAsCard }?.let {
            waterdropContour.shell(waterdropPath, rect, radius, it)
            waterdropPath
        }
    }

    /** All four effects mask the real card, not a separate mockup or a screenshot. */
    @Suppress("LongParameterList", "MagicNumber")
    private fun renderCinematic(
        canvas: Canvas, geometry: IslandGeometry, pill: RectF, card: RectF,
        layout: IslandCardLayout, content: IslandContent, pillContent: IslandContent,
        collapsedStyle: IslandRenderStyle, expandedStyle: IslandRenderStyle,
        phase: Float, pillReveal: Float, animationPhase: Float, sheenPhase: Float,
        chargePhase: Float, extraHeight: Float,
        backgroundBlur: ((RectF, Float) -> Boolean)?,
    ) {
        activeContour = null
        joinedCompanionDrawn = false
        val compact = CinematicMotion.compact(phase)
        if (compact > 0f) {
            rect.set(pill)
            val pillRadius = pill.height() / 2f * collapsedStyle.cornerRadiusFraction
            setNotchContour(geometry, pillRadius, expanded = false)
            val pad = 12f * geometry.densityPxPerDp
            val saved = canvas.saveLayerAlpha(pill.left - pad, pill.top - pad, pill.right + pad,
                pill.bottom + pad, (compact * MAX_ALPHA).toInt())
            drawIslandSurface(canvas, geometry, pillRadius, 0f, pillContent,
                collapsedStyle, collapsedStyle, false, false)
            drawPillContent(canvas, geometry, pillContent, collapsedStyle,
                (pillReveal * MAX_ALPHA).toInt(), animationPhase, null, 1f)
            canvas.restoreToCount(saved)
        }
        rect.set(card)
        val requested = minOf(card.height() / 2f, IslandTokens.CARD_MAX_RADIUS_DP * geometry.densityPxPerDp) *
            expandedStyle.cornerRadiusFraction
        val radius = cameraSafeRadius(geometry, requested, 1f, 1f)
        currentSurfaceRadius = radius
        setNotchContour(geometry, radius, expanded = true)
        val settled = phase >= CinematicMotion.SETTLED
        val saved = canvas.save()
        clipIsland(canvas, radius)
        cinematic.prepare(frameStyle, rect, pill, radius, geometry, phase)
        if (!settled) canvas.clipPath(cinematic.mask)
        val blur = activeContour == null && settled && backgroundBlur?.invoke(rect, radius) == true
        drawIslandSurface(canvas, geometry, radius, 1f, content, collapsedStyle,
            expandedStyle, !settled, blur)
        drawBatteryHero(canvas, geometry, 1f, content, expandedStyle, radius)
        val contentSave = canvas.save()
        cinematic.transformContent(canvas, frameStyle, phase)
        drawExpandedContents(canvas, geometry, layout, content,
            (CinematicMotion.content(frameStyle, phase) * MAX_ALPHA).toInt(), expandedStyle,
            extraHeight, animationPhase, sheenPhase, chargePhase)
        canvas.restoreToCount(contentSave)
        canvas.restoreToCount(saved)
        val effectSave = canvas.save()
        clipIsland(canvas, radius)
        cinematic.drawDecoration(canvas, frameStyle, expandedStyle, content, phase)
        canvas.restoreToCount(effectSave)
    }

    /** Draw a perimeter first, then a CRT aperture inside the same final rounded card. */
    @Suppress("LongParameterList", "MagicNumber")
    private fun renderCrt(
        canvas: Canvas, geometry: IslandGeometry, pill: RectF, card: RectF,
        layout: IslandCardLayout, content: IslandContent, pillContent: IslandContent,
        collapsedStyle: IslandRenderStyle, expandedStyle: IslandRenderStyle,
        phase: Float, pillReveal: Float, animationPhase: Float, sheenPhase: Float,
        chargePhase: Float, extraHeight: Float,
        backgroundBlur: ((RectF, Float) -> Boolean)?,
    ) {
        activeContour = null
        joinedCompanionDrawn = false
        val compact = CardMotionProfile.crtPill(phase)
        if (compact > 0f) {
            rect.set(pill)
            val pillRadius = pill.height() / 2f * collapsedStyle.cornerRadiusFraction
            setNotchContour(geometry, pillRadius, expanded = false)
            val saved = canvas.saveLayerAlpha(pill.left - 12f, pill.top - 12f, pill.right + 12f,
                pill.bottom + 12f, (compact * MAX_ALPHA).toInt())
            drawIslandSurface(canvas, geometry, pillRadius, 0f, pillContent,
                collapsedStyle, collapsedStyle, false, false)
            drawPillContent(canvas, geometry, pillContent, collapsedStyle,
                (pillReveal * MAX_ALPHA).toInt(), animationPhase, null, 1f)
            canvas.restoreToCount(saved)
        }
        rect.set(card)
        val requested = minOf(card.height() / 2f, IslandTokens.CARD_MAX_RADIUS_DP * geometry.densityPxPerDp) *
            expandedStyle.cornerRadiusFraction
        val radius = cameraSafeRadius(geometry, requested, 1f, 1f)
        currentSurfaceRadius = radius
        setNotchContour(geometry, radius, expanded = true)
        val aperture = CardMotionProfile.crtScreen(phase)
        val line = CardMotionProfile.crtLine(phase)
        if (aperture > 0f) {
            val saved = canvas.save()
            clipIsland(canvas, radius)
            val halfHeight = rect.height() / 2f * aperture
            canvas.clipRect(rect.left, rect.centerY() - halfHeight, rect.right, rect.centerY() + halfHeight)
            val screenReady = aperture >= 1f
            val blur = activeContour == null && screenReady && backgroundBlur?.invoke(rect, radius) == true
            drawIslandSurface(canvas, geometry, radius, 1f, content, collapsedStyle,
                expandedStyle, !screenReady, blur)
            drawBatteryHero(canvas, geometry, 1f, content, expandedStyle, radius)
            drawExpandedContents(canvas, geometry, layout, content,
                (CardMotionProfile.crtContent(phase) * MAX_ALPHA).toInt(), expandedStyle,
                extraHeight, animationPhase, sheenPhase, chargePhase)
            canvas.restoreToCount(saved)
        }
        crt.draw(canvas, rect, radius, geometry, expandedStyle, phase, line, aperture)
    }

    /** Closing overshoot squeezes the free wing without shrinking across the lens. */
    private fun elasticLanding(geometry: IslandGeometry, pill: RectF, progress: Float) {
        val squeeze = (-progress).coerceIn(0f, ELASTIC_MAX_SQUEEZE)
        val anchor = if (geometry.hasCameraAnchor) geometry.cameraCenterX.toFloat() else pill.centerX()
        val stretch = squeeze * pill.height() * ELASTIC_STRETCH
        rect.set(
            lerp(pill.left, anchor, squeeze * ELASTIC_SQUEEZE),
            (pill.top - stretch).coerceAtLeast(0f),
            lerp(pill.right, anchor, squeeze * ELASTIC_SQUEEZE),
            (pill.bottom + stretch).coerceAtMost(geometry.screenHeightPx.toFloat()),
        )
        if (geometry.hasCameraAnchor) includeCameraInBounds(rect, geometry, CameraCardContour.clearance(geometry, 0f))
    }

    /**
     * Keep the complete circle inside the moving card, not just its final frame.
     * Compact geometry and Halo morph remain unchanged at phase zero.
     */
    private fun cameraSafeRadius(
        geometry: IslandGeometry,
        requested: Float,
        phase: Float,
        heightPhase: Float,
    ): Float {
        val radius = requested.coerceIn(0f, minOf(rect.width(), rect.height()).coerceAtLeast(0f) / 2f)
        if (phase <= 0f || !CameraCardContour.applies(geometry)) return radius
        val clearance = CameraCardContour.clearance(geometry, heightPhase)
        val x = geometry.cameraCenterX.toFloat()
        val y = geometry.cameraCenterY.toFloat()
        includeCameraInBounds(rect, geometry, clearance)
        return CameraCardContour.safeRadius(
            radius, minOf(x - rect.left, rect.right - x), minOf(y - rect.top, rect.bottom - y), clearance,
        )
    }

    /** Батарейный герой заменяет обычную заливку в неоне без материала. */
    private fun drawBatteryHero(
        canvas: Canvas,
        geometry: IslandGeometry,
        phase: Float,
        content: IslandContent,
        expandedStyle: IslandRenderStyle,
        radius: Float,
    ) {
        val batteryHero = phase > BATTERY_HERO_PHASE && expandedStyle.isNeon &&
            !expandedStyle.material.enabled && CardHeroPainter.isBattery(content)
        if (!batteryHero) return
        heroes.drawBatteryFrame(
            canvas, rect, radius, geometry.densityPxPerDp,
            ((phase - BATTERY_HERO_PHASE) / (1f - BATTERY_HERO_PHASE)).coerceIn(0f, 1f),
            activeContour,
        )
    }

    /** Компактное содержимое капсулы и раскрытая карточка: рисуются под общей маской. */
    @Suppress("LongParameterList")
    private fun drawContents(
        canvas: Canvas,
        geometry: IslandGeometry,
        phase: Float,
        pillReveal: Float,
        pillContent: IslandContent,
        content: IslandContent,
        collapsedStyle: IslandRenderStyle,
        expandedStyle: IslandRenderStyle,
        cardLayout: IslandCardLayout?,
        cardExtraHeightDp: Float,
        animationPhase: Float,
        previousLabel: String?,
        labelSwap: Float,
        exchangeFrom: IslandContent?,
        exchangeProgress: Float,
        sheenPhase: Float,
        chargePhase: Float,
        contentAlpha: Float,
        radius: Float,
    ) {
        val saved = canvas.save()
        clipIsland(canvas, radius)
        val compactAlpha = MotionTokens.phaseAlpha(pillReveal, COMPACT_REVEAL_PHASE) *
            (1f - (phase / COMPACT_FADE_END).coerceAtMost(1f))
        drawPillWithExchange(
            canvas, geometry, pillContent, collapsedStyle, (compactAlpha * MAX_ALPHA).toInt(),
            animationPhase, previousLabel, labelSwap, exchangeFrom, exchangeProgress,
        )
        if (cardLayout != null) {
            val alpha = (contentAlpha.coerceIn(0f, 1f) * MAX_ALPHA).toInt()
            drawExpandedContents(
                canvas, geometry, cardLayout, content, alpha, expandedStyle, cardExtraHeightDp,
                animationPhase, sheenPhase, chargePhase,
            )
        }
        canvas.restoreToCount(saved)
    }

    private fun interpolatedPillRect(
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle,
        reveal: Float,
        previous: IslandContent?,
        phase: Float,
    ): RectF {
        val target = capsuleRect(geometry, content, style, reveal)
        val origin = previous?.let { capsuleRect(geometry, it, style, reveal) } ?: return target
        val mix = CompanionMotion.exchangeMix(phase)
        return RectF(
            lerp(origin.left, target.left, mix),
            lerp(origin.top, target.top, mix),
            lerp(origin.right, target.right, mix),
            lerp(origin.bottom, target.bottom, mix),
        )
    }

    private fun drawPillWithExchange(
        canvas: Canvas,
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle,
        alpha: Int,
        phase: Float,
        previousLabel: String?,
        labelSwap: Float,
        previous: IslandContent?,
        exchangePhase: Float,
    ) {
        if (previous == null) {
            drawPillContent(canvas, geometry, content, style, alpha, phase, previousLabel, labelSwap)
            return
        }
        val mix = CompanionMotion.exchangeMix(exchangePhase)
        val shift = IslandTokens.VALUE_SWAP_SHIFT_DP * geometry.densityPxPerDp
        val oldSaved = canvas.save()
        canvas.translate(0f, -shift * mix)
        drawPillContent(
            canvas, geometry, previous, style, (alpha * (1f - mix)).toInt(), phase, null, 1f,
        )
        canvas.restoreToCount(oldSaved)
        val nextSaved = canvas.save()
        canvas.translate(0f, shift * (1f - mix))
        drawPillContent(
            canvas, geometry, content, style, (alpha * mix).toInt(), phase, null, 1f,
        )
        canvas.restoreToCount(nextSaved)
    }

    private fun clipIsland(canvas: Canvas, radius: Float) {
        val contour = activeContour
        if (contour != null) {
            canvas.clipPath(contour)
        } else {
            clip.rewind()
            clip.addRoundRect(rect, radius, radius, Path.Direction.CW)
            canvas.clipPath(clip)
        }
    }

    @Suppress("ReturnCount")
    private fun drawIslandSurface(
        canvas: Canvas,
        geometry: IslandGeometry,
        radius: Float,
        phase: Float,
        visibleContent: IslandContent,
        collapsedStyle: IslandRenderStyle,
        expandedStyle: IslandRenderStyle,
        suppressOutline: Boolean,
        systemBlur: Boolean,
    ) {
        val density = geometry.densityPxPerDp
        if (collapsedStyle.isThemed) {
            drawThemedSurface(
                canvas, radius, density, phase, visibleContent, collapsedStyle, suppressOutline, systemBlur,
            )
            return
        }

        val shadow = lerp(collapsedStyle.shadowIntensity, expandedStyle.shadowIntensity, phase)
        if (activeContour == null) drawIslandShadow(canvas, shadowPaint, shadowRect, rect, radius, density, shadow)
        fillPaint.color = lerpArgb(collapsedStyle.surfaceColor, expandedStyle.surfaceColor, phase)
        if (systemBlur) fillPaint.alpha = minOf(fillPaint.alpha, BLUR_ALPHA_CAP)
        drawSurface(canvas, geometry, radius)
        if (collapsedStyle.isThemed) {
            // Тема уже залила корпус — здесь только кромка поверх него.
            themed(collapsedStyle).drawSurface(
                canvas, rect, radius, density, collapsedStyle.toneColors(NeonPalette.tone(visibleContent)),
                drawFill = false,
                glow = collapsedStyle.glow,
                material = collapsedStyle.material,
                tint = if (collapsedStyle.isNeon) 0xFF151B3A.toInt()
                    else collapsedStyle.surfaceColor or 0xFF000000.toInt(),
                drawRim = !suppressOutline,
                contour = activeContour,
            )
            return
        }
        if (suppressOutline) return
        drawOutline(canvas, density, phase, expandedStyle, collapsedStyle, radius)
    }

    /** Кромка: у классики она смешивается между состояниями и подсвечивается при пробуждении. */
    private fun drawOutline(
        canvas: Canvas,
        density: Float,
        phase: Float,
        expandedStyle: IslandRenderStyle,
        collapsedStyle: IslandRenderStyle,
        radius: Float,
    ) {
        strokePaint.color = lerpArgb(collapsedStyle.outlineColor, expandedStyle.outlineColor, phase)
        strokePaint.strokeWidth =
            lerp(collapsedStyle.outlineWidthDp, expandedStyle.outlineWidthDp, phase) * density
        if (strokePaint.strokeWidth > 0f) drawSurfaceShape(canvas, radius, strokePaint)
    }

    /**
     * Тема рисует корпус сама: свой материал, блик и кромка.
     * Минимальная непрозрачность держит контраст текста поверх внешнего контента,
     * который нельзя преломить, — и ослабляется, когда работает системный блюр.
     */
    private fun drawThemedSurface(
        canvas: Canvas,
        radius: Float,
        density: Float,
        phase: Float,
        visibleContent: IslandContent,
        style: IslandRenderStyle,
        suppressOutline: Boolean,
        systemBlur: Boolean,
    ) {
        val floor = when {
            !style.material.enabled -> 0f
            systemBlur -> lerp(BLUR_MIN_OPACITY, BLUR_MAX_OPACITY, phase.coerceIn(0f, 1f))
            else -> lerp(SOLID_MIN_OPACITY, SOLID_MAX_OPACITY, phase.coerceIn(0f, 1f))
        }
        themed(style).drawSurface(
            canvas, rect, radius, density, style.toneColors(NeonPalette.tone(visibleContent)),
            opacity = if (systemBlur) minOf(style.themeOpacity, BLUR_THEME_OPACITY_CAP) else style.themeOpacity,
            frost = style.frost,
            glow = style.glow,
            material = style.material,
            tint = if (style.isNeon) 0xFF151B3A.toInt() else style.surfaceColor or 0xFF000000.toInt(),
            drawRim = !suppressOutline,
            contour = activeContour,
            minimumOpacity = floor,
            studioPhase = phase,
        )
    }

    private fun drawSurface(canvas: Canvas, geometry: IslandGeometry, radius: Float) {
        // В области камеры текст системных часов не должен читаться сквозь остров.
        // Ниже статус-бара сохраняем выставленную пользователем прозрачность карточки.
        if (geometry.hasCameraAnchor && fillPaint.alpha < MAX_ALPHA) {
            val saved = canvas.save()
            canvas.clipRect(rect.left, rect.top, rect.right, geometry.capsuleBottom.toFloat())
            val color = fillPaint.color
            fillPaint.alpha = MAX_ALPHA
            drawSurfaceShape(canvas, radius, fillPaint)
            fillPaint.color = color
            canvas.restoreToCount(saved)
        }
        drawSurfaceShape(canvas, radius, fillPaint)
    }

    private fun drawSurfaceShape(canvas: Canvas, radius: Float, paint: Paint) {
        val contour = activeContour
        if (contour != null) canvas.drawPath(contour, paint)
        else canvas.drawRoundRect(rect, radius, radius, paint)
    }

    private fun drawExpandedContents(
        canvas: Canvas,
        geometry: IslandGeometry,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        expandedStyle: IslandRenderStyle,
        cardExtraHeightDp: Float,
        animationPhase: Float,
        sheenPhase: Float,
        chargePhase: Float,
    ) {
        if (alpha <= 0) return
        if (content.search != null) {
            // Карточка поиска (05 §4.1, P-6): значок и результаты; запрос рисует поле ввода.
            searchPainter.draw(canvas, geometry.densityPxPerDp, layout, content, alpha, expandedStyle, typefaces)
        } else if (cardExtraHeightDp > 0f) {
            // Карточка отдана виджету (05 §4.1, P-4): канва рисует поверхность
            // и строку заголовка с подписью провайдера, сам виджет — своё окно поверх.
            drawCardContent(
                canvas = canvas,
                density = geometry.densityPxPerDp,
                layout = layout,
                content = content.copy(value = "", subtitle = ""),
                alpha = alpha,
                style = expandedStyle,
                animationPhase = animationPhase,
                sheenPhase = sheenPhase,
                showDecoration = false,
            )
        } else {
            drawCardContent(
                canvas = canvas,
                density = geometry.densityPxPerDp,
                layout = layout,
                content = content,
                alpha = alpha,
                style = expandedStyle,
                animationPhase = animationPhase,
                sheenPhase = sheenPhase,
                chargePhase = chargePhase,
            )
        }
    }

    /** Returns the card bounds used by rendering and hit testing. */
    fun layout(
        geometry: IslandGeometry,
        content: IslandContent,
        cardExtraHeightDp: Float = 0f,
    ): IslandCardLayout = cardLayoutEngine.layout(geometry, content, cardExtraHeightDp)

    /**
     * Ширина нарисованной капсулы: контент (значок + значение) может требовать больше места,
     * чем вырез камеры — капсула расширяется в сторону раскрытия (как в оригинале, 04 §4.5).
     * Зона касаний при этом следует за капсулой (см. `OverlayEngine`).
     */
    fun pillWidth(
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle = IslandRenderStyle.Default,
    ): Int = compactPlacementFor(geometry, content, style, 1f).width.toInt()

    private fun compactContentWidth(
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle,
    ): Float {
        if (content.compactLabel.isBlank()) return 0f
        val density = geometry.densityPxPerDp
        setPillTypeface(style, density)
        // Не качаем ширину при каждом шаге громкости — сразу оставляем место для 100 %.
        val label = if (content.value.endsWith('%')) FULL_PERCENT_LABEL else content.compactLabel
        val textWidth = pillTextPaint.measureText(label).coerceAtMost(IslandTokens.MAX_COMPACT_LABEL_DP * density)
        val iconWidth = (IslandTokens.COMPACT_GLYPH_DP + IslandTokens.ICON_GAP_DP) * density
        val insets = geometry.iconInsetPx * 2
        return if (geometry.splitsCompactContent) {
            compactGlyphWing(geometry) + insets + textWidth
        } else {
            insets + iconWidth + textWidth
        }
    }

    private fun compactGlyphWing(geometry: IslandGeometry): Float =
        geometry.iconInsetPx * 2 + minOf(
            IslandTokens.COMPACT_GLYPH_DP * geometry.densityPxPerDp,
            geometry.capsuleHeight * MAX_COMPACT_ICON_FRACTION,
        )

    private fun compactPlacementFor(
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle,
        reveal: Float,
    ): CompactPlacement {
        return compactPlacement(
            geometry,
            compactContentWidth(geometry, content, style),
            reveal,
            compactGlyphWing(geometry),
        )
    }

    /**
     * Прямоугольник нарисованной капсулы. Одна геометрия для отрисовки, зоны касаний
     * и второй капсулы: блокировщик A и вторая капсула стоят ровно по нарисованной капсуле.
     */
    fun capsuleRect(
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle = IslandRenderStyle.Default,
        reveal: Float = 1f,
    ): RectF {
        val placement = compactPlacementFor(geometry, content, style, reveal)
        return RectF(
            placement.left,
            geometry.capsuleTop.toFloat(),
            placement.right,
            geometry.capsuleBottom.toFloat(),
        )
    }

    private fun drawPillContent(
        canvas: Canvas,
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle,
        alpha: Int,
        animationPhase: Float,
        previousLabel: String?,
        labelSwap: Float,
    ) {
        if (alpha <= 0 || content.compactLabel.isBlank()) return
        val layout = pillContentLayout(geometry, content, style) ?: return
        val saved = canvas.save()
        canvas.clipRect(
            layout.placement.contentLeft,
            geometry.capsuleTop.toFloat(),
            layout.placement.contentRight,
            geometry.capsuleBottom.toFloat(),
        )
        drawCompactGlyph(canvas, geometry, content, style, alpha, animationPhase, layout)
        drawCompactLabel(canvas, content, style, alpha, previousLabel, labelSwap, layout, geometry)
        canvas.restoreToCount(saved)
    }

    /** Где внутри капсулы живут значок и подпись; null — места не хватает. */
    private fun pillContentLayout(
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle,
    ): PillContentLayout? {
        val density = geometry.densityPxPerDp
        val placement = compactPlacementFor(geometry, content, style, 1f)
        val inset = geometry.iconInsetPx
        val iconSize = minOf(
            IslandTokens.COMPACT_GLYPH_DP * density,
            geometry.capsuleHeight * MAX_COMPACT_ICON_FRACTION,
        )
        val start = placement.contentLeft + inset
        val end = placement.contentRight - inset
        val glyphEnd = placement.glyphRight - inset
        val textStart = placement.labelLeft?.plus(inset)
            ?: (start + iconSize + IslandTokens.ICON_GAP_DP * density)
        val fits = glyphEnd - start >= iconSize && end > textStart
        return if (fits) PillContentLayout(placement, start, end, textStart, iconSize, density) else null
    }

    /** Значок капсулы: тема рисует бейдж, остальные — простой глиф. */
    private fun drawCompactGlyph(
        canvas: Canvas,
        geometry: IslandGeometry,
        content: IslandContent,
        style: IslandRenderStyle,
        alpha: Int,
        animationPhase: Float,
        layout: PillContentLayout,
    ) {
        val glyphSaved = canvas.save()
        canvas.clipRect(
            layout.placement.contentLeft,
            geometry.capsuleTop.toFloat(),
            layout.placement.glyphRight,
            geometry.capsuleBottom.toFloat(),
        )
        val y = geometry.capsuleCenterY.toFloat()
        val iconX = if (geometry.splitsCompactContent) {
            (layout.placement.contentLeft + layout.placement.glyphRight) / 2f
        } else layout.start + layout.iconSize / 2f
        if (style.isThemed && !(style.isLiquidGlass && style.material.enabled)) {
            val badgeSize = minOf(
                layout.iconSize + COMPACT_BADGE_PADDING_DP * layout.density,
                geometry.capsuleHeight.toFloat(),
            )
            themed(style).drawBadge(
                canvas, iconX, y, badgeSize, layout.density, style.toneColors(NeonPalette.tone(content)), alpha,
                compact = true, material = style.material,
            )
        }
        glyphPainter.draw(
            canvas, displayGlyph(content, style), iconX, y, layout.iconSize,
            glyphColor(content, style), alpha, animationPhase,
        )
        canvas.restoreToCount(glyphSaved)
    }

    /**
     * Подпись с прокруткой при смене значения: старое уезжает вверх, новое
     * приходит снизу, каждое в своём клипе — иначе «61 %» и «62 %» сливаются.
     */
    private fun drawCompactLabel(
        canvas: Canvas,
        content: IslandContent,
        style: IslandRenderStyle,
        alpha: Int,
        previousLabel: String?,
        labelSwap: Float,
        layout: PillContentLayout,
        geometry: IslandGeometry,
    ) {
        setPillTypeface(style, layout.density)
        pillTextPaint.color = style.textPrimaryColor
        if (style.isLiquidGlass || style.material.enabled) {
            pillTextPaint.setShadowLayer(layout.density, 0f, 0f, 0xB0000000.toInt())
        } else {
            pillTextPaint.clearShadowLayer()
        }
        val swap = labelSwap.coerceIn(0f, 1f)
        val old = previousLabel?.takeIf { it.isNotBlank() && it != content.compactLabel && swap < 1f }
        val centerText = (layout.textStart + layout.end) / 2f
        val y = geometry.capsuleCenterY.toFloat()
        pillTextPaint.getFontMetrics(textMetrics)
        val textHeight = textMetrics.descent - textMetrics.ascent
        val shift = maxOf(
            IslandTokens.VALUE_SWAP_SHIFT_DP * layout.density,
            textHeight + VALUE_SWAP_GAP_DP * layout.density,
        )
        val labelSaved = canvas.save()
        canvas.clipRect(layout.textStart, y - shift / 2f, layout.end, y + shift / 2f)
        if (old != null) {
            pillTextPaint.alpha = (alpha * (1f - swap)).toInt()
            drawCenteredText(
                canvas, pillTextPaint, ellipsize(pillTextPaint, old, layout.end - layout.textStart),
                centerText, y - shift * swap,
            )
        }
        pillTextPaint.alpha = if (old == null) alpha else (alpha * swap).toInt()
        val label = ellipsize(pillTextPaint, content.compactLabel, layout.end - layout.textStart)
        drawCenteredText(
            canvas, pillTextPaint, label, centerText,
            if (old == null) y else y + shift * (1f - swap),
        )
        canvas.restoreToCount(labelSaved)
    }

    /** Играющая музыка в компактной капсуле дышит эквалайзером, остальное — своим значком. */
    private fun displayGlyph(content: IslandContent, style: IslandRenderStyle): IslandGlyph =
        when {
            content.playing && content.glyph == IslandGlyph.MUSIC -> IslandGlyph.EQUALIZER
            style.isThemed -> NeonPalette.glyph(content)
            else -> content.glyph
        }

    private fun setPillTypeface(style: IslandRenderStyle, density: Float) {
        pillTextPaint.textSize = style.pillTextSp * density
        pillTextPaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
    }

    private fun glyphColor(
        content: IslandContent,
        style: IslandRenderStyle,
    ): Int {
        if (content.kind?.id == "media" || content.glyph == IslandGlyph.MUSIC ||
            content.glyph == IslandGlyph.EQUALIZER
        ) return style.mediaGlyphColor()
        val fallback = when {
            style.isThemed -> style.toneColors(NeonPalette.tone(content)).light
            content.glyph == IslandGlyph.DOT -> style.accentColor
            else -> style.textPrimaryColor
        }
        return content.accentColorArgb?.toInt() ?: fallback
    }

    private fun drawCardContent(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
        animationPhase: Float,
        sheenPhase: Float,
        showDecoration: Boolean = true,
        chargePhase: Float = animationPhase,
    ) {
        if (alpha <= 0) return
        val card = layout.card
        val inset = IslandTokens.CARD_PADDING_DP * density
        val primaryCenterY = layout.bodyTop + layout.headerHeight / 2f
        val glyph = displayGlyph(content, style)
        val tone = if (style.isThemed) style.toneColors(NeonPalette.tone(content)) else null
        val staged = CardMotionProfile.staged(frameStyle)
        val headerAlpha =
            if (staged) (MAX_ALPHA * CardMotionProfile.layer(frameStyle, frameProgress, 0)).toInt() else alpha
        val bodyAlpha =
            if (staged) (MAX_ALPHA * CardMotionProfile.layer(frameStyle, frameProgress, 1)).toInt() else alpha
        val controlsAlpha =
            if (staged) (MAX_ALPHA * CardMotionProfile.layer(frameStyle, frameProgress, 2)).toInt() else alpha
        val plainCardDecoration = tone != null && showDecoration &&
            !style.isLiquidGlass && layout.hero == null
        if (plainCardDecoration) {
            drawNeonWatermark(canvas, layout, content, glyph, tone, inset, primaryCenterY, headerAlpha, animationPhase)
        }
        val iconWidth =
            drawCardIcon(
                canvas,
                card.left + inset,
                primaryCenterY,
                density,
                content,
                glyph,
                tone,
                headerAlpha,
                style,
                animationPhase,
            )
        val contentLeft = card.left + inset + iconWidth + IslandTokens.ICON_GAP_DP * density
        drawCardLabels(
            canvas, layout, content, style, tone, inset, contentLeft, primaryCenterY, density, headerAlpha,
        )
        val bodySave = canvas.save()
        if (staged) canvas.translate(0f, (1f - bodyAlpha / MAX_ALPHA.toFloat()) * density * BODY_SLIDE_DP)
        drawLyrics(canvas, density, layout, content, bodyAlpha, style, contentLeft)
        drawMessageBody(canvas, density, layout, content, bodyAlpha, style)
        drawDetails(canvas, density, layout, content, bodyAlpha, style)
        clocks.draw(canvas, layout.clockDial, content, bodyAlpha, density, style)
        drawMusicWaveform(canvas, layout, content, bodyAlpha, density, style, animationPhase)
        if (showDecoration) heroes.draw(canvas, layout.hero, content, style, bodyAlpha, chargePhase)
        canvas.restoreToCount(bodySave)
        val controlsSave = canvas.save()
        if (staged) canvas.translate(0f, (1f - controlsAlpha / MAX_ALPHA.toFloat()) * density * CONTROLS_SLIDE_DP)
        controls.draw(canvas, density, layout, content, controlsAlpha, style, sheenPhase)
        canvas.restoreToCount(controlsSave)
    }

    private fun drawNeonWatermark(
        canvas: Canvas,
        layout: IslandCardLayout,
        content: IslandContent,
        glyph: IslandGlyph,
        tone: ToneColors,
        inset: Float,
        centerY: Float,
        alpha: Int,
        animationPhase: Float,
    ) {
        // A decorative arrow/large icon behind a numeric value looks like a
        // second foreground label. Keep the header's numeric column clean.
        val hasLeadingVisual = content.artwork != null || glyph == IslandGlyph.DOT
        val hasNumericValue = content.transfer != null || content.value.isNotBlank()
        if (hasLeadingVisual || hasNumericValue) return
        val size = minOf(layout.headerHeight * WATERMARK_HEIGHT_SHARE, layout.card.width() * WATERMARK_WIDTH_SHARE)
        val strength = WATERMARK_DEFAULT
        glyphPainter.draw(
            canvas, glyph, layout.card.right - inset - size / 2f, centerY, size, tone.core,
            (alpha * strength).toInt(), animationPhase,
        )
    }

    /** Возвращает ширину подложки значка или обложки, чтобы текст не наезжал на неё. */
    private fun drawCardIcon(
        canvas: Canvas,
        left: Float,
        centerY: Float,
        density: Float,
        content: IslandContent,
        glyph: IslandGlyph,
        tone: ToneColors?,
        alpha: Int,
        style: IslandRenderStyle,
        animationPhase: Float,
    ): Float {
        val artwork = content.artwork
        if (artwork != null) {
            val size = IslandTokens.ARTWORK_SIZE_DP * density
            drawArtwork(canvas, artwork, left, centerY, size, alpha, style.isThemed)
            return size
        }
        val glyphSize =
            (if (tone != null) NeonPalette.BADGE_GLYPH_DP else IslandTokens.COMPACT_GLYPH_DP) * density
        val width = if (tone != null) NeonPalette.BADGE_SIZE_DP * density else glyphSize
        val centerX = left + width / 2f
        if (tone != null) {
            themed(
                style).drawBadge(canvas,
                centerX,
                centerY,
                width,
                density,
                tone,
                alpha,
                compact = false,
                material = style.material,
            )
        }
        glyphPainter.draw(canvas, glyph, centerX, centerY, glyphSize, glyphColor(content, style), alpha, animationPhase)
        return width
    }

    private fun prepareLabelPaints(style: IslandRenderStyle, tone: ToneColors?, density: Float) {
        if (style.isLiquidGlass || style.material.enabled) {
            titlePaint.setShadowLayer(density, 0f, 0f, 0xB0000000.toInt())
            subtitlePaint.setShadowLayer(density, 0f, 0f, 0xB0000000.toInt())
            valuePaint.setShadowLayer(density, 0f, 0f, 0xB0000000.toInt())
        } else {
            titlePaint.clearShadowLayer()
            subtitlePaint.clearShadowLayer()
            valuePaint.clearShadowLayer()
        }
        titlePaint.color = style.textPrimaryColor
        titlePaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
        titlePaint.textSize = style.titleSp * density
        subtitlePaint.color = style.textSecondaryColor
        subtitlePaint.typeface = typefaces.get(style.typefaceFamily, bold = false)
        subtitlePaint.textSize = style.subtitleSp * density
        valuePaint.color = tone?.light ?: style.textPrimaryColor
        valuePaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
    }

    /** Header columns and vertical baselines are bounded by the same card-header rect. */
    private fun drawCardLabels(
        canvas: Canvas,
        layout: IslandCardLayout,
        content: IslandContent,
        style: IslandRenderStyle,
        tone: ToneColors?,
        inset: Float,
        contentLeft: Float,
        primaryCenterY: Float,
        density: Float,
        alpha: Int,
    ) {
        val card = layout.card
        prepareLabelPaints(style, tone, density)

        val available = (card.right - inset - contentLeft).coerceAtLeast(0f)
        val numeric = content.value.trim().takeIf { it.endsWith('%') }.orEmpty()
        val room = CardHeaderColumns.valueRoom(available, density)
        valuePaint.textSize = style.valueSp * density
        val fitted = CardHeaderColumns.valueFontSize(
            valuePaint.textSize,
            if (numeric.isEmpty()) 0f else valuePaint.measureText(numeric),
            room,
            density,
        )
        val value = if (fitted != null) numeric else ""
        if (fitted != null) valuePaint.textSize = fitted
        val valueWidth = if (value.isEmpty()) 0f else valuePaint.measureText(value)
        val labelWidth = CardHeaderColumns.labelRoom(available, valueWidth, density)
        val labelRight = contentLeft + labelWidth
        val subtitle = content.subtitle.ifBlank { content.value.trim().takeUnless { it == numeric }.orEmpty() }

        titlePaint.getFontMetrics(titleMetrics)
        subtitlePaint.getFontMetrics(subtitleMetrics)
        val titleFm = titleMetrics
        val subtitleFm = subtitleMetrics
        val titleHeight = if (content.title.isNotBlank()) titleFm.descent - titleFm.ascent else 0f
        val subtitleHeight = if (subtitle.isNotBlank()) subtitleFm.descent - subtitleFm.ascent else 0f
        val gap = if (titleHeight > 0f && subtitleHeight > 0f) HEADER_LINE_GAP_DP * density else 0f
        val stackHeight = titleHeight + subtitleHeight + gap
        val headerBottom = layout.bodyTop + layout.headerHeight
        val stackTop = (primaryCenterY - stackHeight / 2f)
            .coerceAtLeast(layout.bodyTop + HEADER_MIN_INSET_DP * density)

        // Clip each column independently. Oversized user fonts cannot paint over
        // the percentage or over the following progress/slider row.
        if (labelWidth > 0f) {
            val saved = canvas.save()
            canvas.clipRect(contentLeft, layout.bodyTop, labelRight, headerBottom)
            if (titleHeight > 0f) {
                titlePaint.alpha = alpha
                canvas.drawText(
                    ellipsize(titlePaint, content.title, labelWidth),
                    contentLeft, stackTop - titleFm.ascent, titlePaint,
                )
            }
            if (subtitleHeight > 0f) {
                subtitlePaint.alpha = alpha
                canvas.drawText(
                    ellipsize(subtitlePaint, subtitle, labelWidth),
                    contentLeft, stackTop + titleHeight + gap - subtitleFm.ascent, subtitlePaint,
                )
            }
            canvas.restoreToCount(saved)
        }

        if (value.isNotEmpty()) {
            valuePaint.alpha = alpha
            val saved = canvas.save()
            canvas.clipRect(card.right - inset - room, layout.bodyTop, card.right - inset, headerBottom)
            valuePaint.getFontMetrics(textMetrics)
            val valueBaseline = primaryCenterY - (textMetrics.ascent + textMetrics.descent) / 2f
            canvas.drawText(value, card.right - inset, valueBaseline, valuePaint)
            canvas.restoreToCount(saved)
        }
    }

    private fun drawArtwork(
        canvas: Canvas,
        bitmap: Bitmap,
        left: Float,
        centerY: Float,
        size: Float,
        alpha: Int,
        roundCorners: Boolean,
    ) {
        artworkRect.set(left, centerY - size / 2f, left + size, centerY + size / 2f)
        artworkPaint.alpha = alpha
        if (!roundCorners) {
            canvas.drawBitmap(bitmap, null, artworkRect, artworkPaint)
            return
        }
        val saved = canvas.save()
        val radius = size * ARTWORK_CORNER_FRACTION
        clip.rewind()
        clip.addRoundRect(artworkRect, radius, radius, Path.Direction.CW)
        canvas.clipPath(clip)
        canvas.drawBitmap(bitmap, null, artworkRect, artworkPaint)
        canvas.restoreToCount(saved)
    }

    /** Lyrics get their own measured rows below the header, not shared title baselines. */
    private fun drawLyrics(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
        contentLeft: Float,
    ) {
        val visible = content.lyricsLines.drop(content.lyricsIndex.coerceAtLeast(0))
        if (visible.isEmpty()) return
        lyricsPaint.textSize = style.subtitleSp * density
        // Keep lyric baselines within the reserved layout height.
        val lineHeight = IslandTokens.LYRICS_LINE_DP * density
        val inset = IslandTokens.CARD_PADDING_DP * density
        val maxWidth = (layout.card.right - inset - contentLeft).coerceAtLeast(0f)
        if (maxWidth <= 0f) return
        var top = layout.bodyTop + layout.headerHeight
        val saved = canvas.save()
        canvas.clipRect(
            contentLeft, top, layout.card.right - inset,
            top + lineHeight * IslandTokens.LYRICS_MAX_LINES,
        )
        for (index in 0 until minOf(visible.size, IslandTokens.LYRICS_MAX_LINES)) {
            val line = visible[index]
            val current = index == 0 && content.lyricsIndex >= 0
            lyricsPaint.color = if (current) style.accentColor else style.textSecondaryColor
            lyricsPaint.typeface = typefaces.get(style.typefaceFamily, bold = current)
            lyricsPaint.alpha = alpha
            lyricsPaint.getFontMetrics(textMetrics)
            val metrics = textMetrics
            val baseline = top + (lineHeight - (metrics.descent - metrics.ascent)) / 2f - metrics.ascent
            canvas.drawText(ellipsize(lyricsPaint, line, maxWidth), contentLeft, baseline, lyricsPaint)
            top += lineHeight
        }
        canvas.restoreToCount(saved)
    }

    /** Текст сообщения и его пузырь; null — рисовать нечего (пустое тело или нулевая рамка). */
    private data class MessageBubble(val text: String, val rect: RectF)

    private fun messageBubble(
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
    ): MessageBubble? {
        val text = content.messageBody?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val inset = IslandTokens.CARD_PADDING_DP * density
        val gap = MESSAGE_BUBBLE_INSET_DP * density
        val top = layout.bodyTop + layout.headerHeight + cardLayoutEngine.lyricsHeight(content, density)
        val rect =
            RectF(
                layout.card.left + inset,
                top + gap,
                layout.card.right - inset,
                top + IslandTokens.MESSAGE_BODY_DP * density - gap,
            )
        return if (rect.isEmpty) null else MessageBubble(text, rect)
    }

    private fun drawMessageBody(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        val message = messageBubble(density, layout, content) ?: return
        val raw = message.text
        val bubble = message.rect
        val customSurface = style.isCoral || style.isLiquidGlass ||
            style.dualTone != null || style.material.enabled
        if (customSurface) {
            themed(style).drawControl(canvas, bubble, MESSAGE_RADIUS_DP * density, density, alpha,
                selected = false, material = style.material)
        } else {
            fillPaint.color = if (style.isThemed) MESSAGE_NEON_SURFACE else MESSAGE_CLASSIC_SURFACE
            fillPaint.alpha = alpha
            canvas.drawRoundRect(bubble, MESSAGE_RADIUS_DP * density, MESSAGE_RADIUS_DP * density, fillPaint)
        }
        subtitlePaint.color = style.textPrimaryColor
        subtitlePaint.textSize = style.subtitleSp * density
        subtitlePaint.typeface = typefaces.get(style.typefaceFamily, bold = false)
        subtitlePaint.alpha = alpha
        val maxWidth = (bubble.width() - MESSAGE_TEXT_INSET_DP * density * 2f).coerceAtLeast(0f)
        if (maxWidth <= 0f) return
        subtitlePaint.getFontMetrics(subtitleMetrics)
        val lineHeight = (subtitleMetrics.descent - subtitleMetrics.ascent) * MESSAGE_LINE_MULTIPLIER
        var remaining = raw
        val saved = canvas.save()
        canvas.clipRect(bubble)
        repeat(IslandTokens.MESSAGE_LINES_MAX) { index ->
            if (remaining.isEmpty()) return@repeat
            val last = index == IslandTokens.MESSAGE_LINES_MAX - 1
            val count = subtitlePaint.breakText(remaining, true, maxWidth, null)
            if (count <= 0) return@repeat
            val line = if (last) {
                ellipsize(subtitlePaint, remaining, maxWidth)
            } else if (count >= remaining.length) {
                remaining
            } else {
                val boundary = remaining.lastIndexOf(' ', count).takeIf { it >= MIN_WRAP_BOUNDARY } ?: count
                remaining.take(boundary).trimEnd()
            }
            val baseline = bubble.top + MESSAGE_TEXT_TOP_DP * density +
                lineHeight * index - subtitleMetrics.ascent
            canvas.drawText(line, bubble.left + MESSAGE_TEXT_INSET_DP * density, baseline, subtitlePaint)
            remaining = remaining.drop(line.length).trimStart()
        }
        canvas.restoreToCount(saved)
    }

    private fun drawDetails(
        canvas: Canvas,
        density: Float,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        style: IslandRenderStyle,
    ) {
        if (content.details.isEmpty() || alpha <= 0) return
        val inset = IslandTokens.CARD_PADDING_DP * density
        val left = layout.card.left + inset
        val right = layout.card.right - inset
        val total = right - left
        if (total <= 0f) return
        val rowHeight = IslandTokens.DETAIL_ROW_DP * density
        val top = layout.bodyTop + layout.headerHeight +
            cardLayoutEngine.lyricsHeight(content, density) + cardLayoutEngine.messageHeight(content, density)
        val rows = content.details
        val rowCount = minOf(rows.size, IslandTokens.DETAIL_MAX_ROWS)
        if (style.isThemed) {
            val radius = CONTROL_RADIUS_DP * density
            fillPaint.color = style.textSecondaryColor
            fillPaint.alpha = alpha / CONTROL_ALPHA_DIVISOR
            canvas.drawRoundRect(left, top, right, top + rowCount * rowHeight, radius, radius, fillPaint)
        }
        val saved = canvas.save()
        canvas.clipRect(left, top, right, top + rowCount * rowHeight)
        subtitlePaint.textSize = style.subtitleSp * density
        subtitlePaint.typeface = typefaces.get(style.typefaceFamily, bold = false)
        subtitlePaint.color = style.textSecondaryColor
        subtitlePaint.alpha = alpha
        titlePaint.textSize = style.subtitleSp * density
        titlePaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
        titlePaint.color = style.textPrimaryColor
        titlePaint.alpha = alpha
        titlePaint.getFontMetrics(titleMetrics)
        for (index in 0 until rowCount) {
            val detail = rows[index]
            val baseline = top + (index + ROW_CENTER_SHARE) * rowHeight -
                (titleMetrics.ascent + titleMetrics.descent) / 2f
            val labelMax = total * DETAIL_LABEL_SHARE
            val textValueMax = (total - labelMax - DETAIL_COLUMN_GAP_DP * density).coerceAtLeast(0f)
            val rowInset = if (style.isThemed) ROW_INSET_DP * density else 0f
            canvas.drawText(
                ellipsize(
                    subtitlePaint,
                    detail.label,
                    (labelMax - rowInset).coerceAtLeast(0f),
                ), left + rowInset, baseline, subtitlePaint,
            )
            val valueText = ellipsize(titlePaint, detail.value, (textValueMax - rowInset).coerceAtLeast(0f))
            val width = titlePaint.measureText(valueText)
            canvas.drawText(valueText, right - rowInset - width, baseline, titlePaint)
            if (style.isThemed && index < rowCount - 1) {
                fillPaint.color = style.textSecondaryColor
                fillPaint.alpha = alpha / ROW_ALPHA_DIVISOR
                canvas.drawRect(left + rowInset, top + (index + 1) * rowHeight - density * HALF,
                    right - rowInset, top + (index + 1) * rowHeight, fillPaint)
            }
        }
        canvas.restoreToCount(saved)
    }

    private fun drawMusicWaveform(
        canvas: Canvas,
        layout: IslandCardLayout,
        content: IslandContent,
        alpha: Int,
        density: Float,
        style: IslandRenderStyle,
        phase: Float,
    ) {
        if (cardLayoutEngine.musicWaveformHeight(content, density) <= 0f) return
        val top = layout.bodyTop + layout.headerHeight + cardLayoutEngine.lyricsHeight(content, density)
        val inset = IslandTokens.CARD_PADDING_DP * density
        val left = layout.card.left + inset + IslandTokens.MEDIA_WAVEFORM_HORIZONTAL_INSET_DP * density
        val right = layout.card.right - inset - IslandTokens.MEDIA_WAVEFORM_HORIZONTAL_INSET_DP * density
        waveformRect.set(left, top, right, top + IslandTokens.MEDIA_WAVEFORM_ROW_DP * density)
        waveform.draw(
            canvas, waveformRect, content.playing, phase, alpha, style, density,
        )
    }

    /** Обрезка строки по ширине с многоточием: лирика не вылезает за карточку. */
    private fun ellipsize(
        paint: Paint,
        text: String,
        maxWidth: Float,
    ): String {
        val ellipsis = ELLIPSIS
        val available = maxWidth - paint.measureText(ellipsis)
        return when {
            maxWidth <= 0f -> ""
            paint.measureText(text) <= maxWidth -> text
            available <= 0f -> ""
            else -> text.take(paint.breakText(text, true, available, null).coerceAtLeast(0)) + ellipsis
        }
    }

    private companion object {

        const val MAX_ALPHA = 255

        const val ELLIPSIS = "…"
        const val OPAQUE_MASK = 0xFF000000.toInt()
        /** Вертикальный довод элементов при поэтапном появлении (Spring/CRT): заголовок, тело, контролы. */
        const val BODY_SLIDE_DP = 8f
        const val CONTROLS_SLIDE_DP = 12f
        const val WIDTH_PHASE = 0.85f
        const val ELASTIC_WIDTH_PHASE = 0.74f
        const val ELASTIC_MAX_SQUEEZE = 0.15f
        const val ELASTIC_SQUEEZE = 0.75f
        const val ELASTIC_STRETCH = 0.20f
        /** Перелёт виден по нижней кромке, а ширина остаётся ограничена полями. */
        const val MAX_OVERSHOOT = 1.12f
        const val MAX_HEIGHT_OVERSHOOT = 1.10f
        const val HEIGHT_DELAY = 0.10f
        const val COMPACT_FADE_END = 0.48f
        const val COMPACT_REVEAL_PHASE = 0.62f
        const val MAX_COMPACT_ICON_FRACTION = 0.74f
        const val SURFACE_TONE_SWITCH = 0.5f
        const val COMPACT_BADGE_PADDING_DP = 5f
        const val ARTWORK_CORNER_FRACTION = 0.23f
        const val WATERMARK_HEIGHT_SHARE = 0.92f
        const val WATERMARK_WIDTH_SHARE = 0.31f

        const val WATERMARK_DEFAULT = 0.20f
        const val HEADER_MIN_INSET_DP = 4f
        const val HEADER_LINE_GAP_DP = 2f
        const val MESSAGE_NEON_SURFACE = 0xA016284B.toInt()
        const val MESSAGE_CLASSIC_SURFACE = 0x653C3450
        const val MESSAGE_BUBBLE_INSET_DP = 3f
        const val MESSAGE_RADIUS_DP = 15f
        const val MESSAGE_TEXT_INSET_DP = 13f
        const val MESSAGE_TEXT_TOP_DP = 6f
        const val MESSAGE_LINE_MULTIPLIER = 1.32f
        const val DETAIL_LABEL_SHARE = 0.42f
        const val DETAIL_COLUMN_GAP_DP = 12f
        const val VALUE_SWAP_GAP_DP = 2f
        /** Минимальный остаток строки у границы слова при переносе текста сообщения. */
        const val MIN_WRAP_BOUNDARY = 6
        /** Доля высоты строки до её оптического центра. */
        const val ROW_CENTER_SHARE = 0.5f
    }
}

/** Тень приближается несколькими концентрическими заливками: настоящий blur стоит кадров. */
private fun drawIslandShadow(
    canvas: Canvas,
    paint: Paint,
    scratch: RectF,
    target: RectF,
    radius: Float,
    density: Float,
    intensity: Float,
) {
    if (intensity <= 0f) return
    val maxSpread = SHADOW_MAX_DP * density * intensity
    val maxAlpha = (SHADOW_MAX_ALPHA * intensity).toInt().coerceAtLeast(SHADOW_MIN_ALPHA)
    paint.color = Color.BLACK
    var step = SHADOW_STEPS
    while (step >= 1) {
        val t = step / SHADOW_STEPS.toFloat()
        val spread = maxSpread * t
        scratch.set(
            target.left - spread,
            target.top - spread + SHADOW_DROP_DP * density,
            target.right + spread,
            target.bottom + spread + SHADOW_DROP_DP * density,
        )
        paint.alpha = (maxAlpha * (1f - t)).toInt().coerceIn(0, MAX_ALPHA)
        canvas.drawRoundRect(scratch, radius + spread, radius + spread, paint)
        step--
    }
}

private fun lerp(
    from: Float,
    to: Float,
    t: Float,
): Float = from + (to - from) * t

private fun lerpArgb(
    from: Int,
    to: Int,
    t: Float,
): Int {
    val a = lerp(from.channel(SHIFT_ALPHA), to.channel(SHIFT_ALPHA), t)
    val r = lerp(from.channel(SHIFT_RED), to.channel(SHIFT_RED), t)
    val g = lerp(from.channel(SHIFT_GREEN), to.channel(SHIFT_GREEN), t)
    val b = lerp(from.channel(SHIFT_BLUE), to.channel(SHIFT_BLUE), t)
    return (a.toInt() shl SHIFT_ALPHA) or
        (r.toInt() shl SHIFT_RED) or
        (g.toInt() shl SHIFT_GREEN) or
        b.toInt()
}

private fun Int.channel(shift: Int): Float = ((this ushr shift) and CHANNEL_MASK).toFloat()

private const val MAX_ALPHA = 255
private const val CHANNEL_MASK = 0xFF
private const val SHIFT_ALPHA = 24
private const val SHIFT_RED = 16
private const val SHIFT_GREEN = 8
private const val SHIFT_BLUE = 0
private const val SHADOW_STEPS = 4
private const val SHADOW_MAX_DP = 8f
private const val SHADOW_DROP_DP = 2f
private const val SHADOW_MAX_ALPHA = 90
private const val SHADOW_MIN_ALPHA = 2

/** Порог, после которого карточка показывает батарейный герой вместо обычной заливки. */
private const val BATTERY_HERO_PHASE = 0.55f

/** Непрозрачность темы: сверху ограничивает системный блюр, снизу — материал. */
private const val BLUR_THEME_OPACITY_CAP = 0.68f
private const val BLUR_MIN_OPACITY = 0.16f
private const val BLUR_MAX_OPACITY = 0.32f
private const val SOLID_MIN_OPACITY = 0.72f
private const val SOLID_MAX_OPACITY = 0.84f
private const val BLUR_ALPHA_CAP = 174

/** Метрики служебных контролов карточки. */
private const val CONTROL_RADIUS_DP = 10f
private const val CONTROL_ALPHA_DIVISOR = 15
private const val ROW_INSET_DP = 6f
private const val ROW_ALPHA_DIVISOR = 11
private const val HALF = 0.5f

/** Готовые координаты компактной подписи: считаются один раз на кадр. */
private data class PillContentLayout(
    val placement: CompactPlacement,
    val start: Float,
    val end: Float,
    val textStart: Float,
    val iconSize: Float,
    val density: Float,
)

/** Ширина считается под самый широкий процент, чтобы капсула не дёргалась. */
private const val FULL_PERCENT_LABEL = "100 %"
