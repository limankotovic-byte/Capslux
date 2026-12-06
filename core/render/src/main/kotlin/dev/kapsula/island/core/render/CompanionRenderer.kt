package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import dev.kapsula.island.core.model.CompanionConfig
import dev.kapsula.island.core.model.CompanionMotion
import dev.kapsula.island.core.model.CompanionMotionFrame
import dev.kapsula.island.core.model.CompanionShape
import dev.kapsula.island.core.model.CompanionSeparation
import dev.kapsula.island.core.model.IslandGeometry

/** Renders the companion shell; [rect] also supplies its touch bounds. */
@Suppress("TooManyFunctions") // Отрисовка и хит-зоны одной и той же капсулы.
class CompanionRenderer(assets: android.content.res.AssetManager? = null) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.LEFT }
    private val textMetrics = Paint.FontMetrics()
    private val glyphPainter = IslandGlyphPainter()
    private val neck = Path()
    private val parentContour = Path()
    private val dropletContour = Path()
    private val joinedContour = Path()
    private val movingRect = RectF()
    private val joinedBounds = RectF()
    private val neckRims = Path()
    private val rect = RectF()
    private val ringRect = RectF()
    private val animatedBounds = RectF()
    private val contour = Path()
    private val contourSegment = Path()
    private val contourMeasure = PathMeasure()
    private val typefaces = TypefaceCache(assets)
    private val themePainters = ThemePainterCache()

    /** Tries the opposite side before reducing the capsule to an icon-only width. */
    fun rect(
        geometry: IslandGeometry,
        config: CompanionConfig,
        pill: RectF? = null,
        content: IslandContent? = null,
    ): RectF {
        val height = geometry.capsuleHeight * COMPANION_SCALE
        val gap = config.gapDp * geometry.densityPxPerDp
        val anchorLeft = pill?.left ?: geometry.capsuleLeft.toFloat()
        val anchorRight = pill?.right ?: geometry.capsuleRight.toFloat()
        val top = (geometry.capsuleCenterY - height / HALF + config.verticalOffsetDp * geometry.densityPxPerDp)
            .coerceIn(0f, (geometry.screenHeightPx - height).coerceAtLeast(0f))
        var width = desiredWidth(geometry, content, height)
        var left = CompanionPlacement.leftForWidth(
            config.side, anchorLeft, anchorRight, gap, width, geometry.screenWidthPx,
        )
        if (left.isNaN() && width != height) {
            width = height
            left = CompanionPlacement.leftForWidth(
                config.side, anchorLeft, anchorRight, gap, width, geometry.screenWidthPx,
            )
        }
        if (left.isNaN()) {
            rect.setEmpty()
            return rect
        }
        rect.set(left, top, left + width, top + height)
        return rect
    }

    private fun desiredWidth(
        geometry: IslandGeometry,
        content: IslandContent?,
        height: Float,
    ): Float {
        val density = geometry.densityPxPerDp
        val label = companionValue(content, density, textPaint)
        if (label.isEmpty()) return height
        textPaint.textSize = IslandTokens.COMPANION_TEXT_SP * density
        val text = textPaint.measureText(label)
        val needed =
            height * COMPANION_GLYPH_SHARE +
                IslandTokens.COMPANION_TEXT_GAP_DP * density +
                text +
                IslandTokens.COMPANION_PADDING_DP * density * HALF
        return maxOf(height, needed)
    }

    /**
     * Рисует вторую капсулу: фон, форму, контур, значок и кольцо прогресса.
     * [reveal] — 0…1 появление доли: она чуть подрастает и проявляется, а не «включается».
     */
    fun render(
        canvas: Canvas,
        geometry: IslandGeometry,
        config: CompanionConfig,
        content: IslandContent,
        style: IslandRenderStyle,
        alpha: Int,
        pill: RectF? = null,
        reveal: Float = 1f,
        attached: Boolean = true,
        exchangeFrom: IslandContent? = null,
        exchangeProgress: Float = 1f,
        backgroundBlur: ((RectF, Float) -> Boolean)? = null,
        fixedBounds: RectF? = null,
    ) {
        val frame = CompanionMotion.frame(reveal, config.separation)
        val surfaceAlpha = (alpha * frame.shellAlpha).toInt().coerceIn(0, MAX_ALPHA)
        if (surfaceAlpha <= 0) return
        val density = geometry.densityPxPerDp
        val bounds = fixedBounds ?: animatedBounds(geometry, config, pill, content, exchangeFrom, exchangeProgress)
        if (bounds.isEmpty) return
        val offset = attachmentOffset(
            canvas, pill, bounds, style, frame, attached, exchangeFrom != null,
            exchangeProgress, alpha, density, config.separation,
        )
        val saved = canvas.save()
        if (pill != null && shouldClipToPill(attached, config.separation, reveal)) {
            canvas.clipOutRect(pill)
        }
        canvas.translate(offset, 0f)
        val pulse = if (exchangeFrom != null) CompanionMotion.exchangePulse(exchangeProgress) else 0f
        canvas.scale(
            frame.scaleX * (1f + EXCHANGE_SWELL * pulse),
            frame.scaleY * (1f - EXCHANGE_SQUASH * pulse),
            bounds.centerX(), bounds.centerY(),
        )
        // Only a stationary round-rect may use a compositor window. The animated
        // droplet and beard keep their exact Canvas contour instead.
        val systemBlur = isSystemBlur(
            reveal, exchangeFrom, offset, frame, bounds,
            cornerRadius(bounds.height(), config.shape), backgroundBlur,
        )
        drawCompanionShell(canvas, config, content, bounds, density, style, surfaceAlpha, systemBlur)
        val payloadAlpha = (alpha * frame.contentAlpha).toInt().coerceIn(0, MAX_ALPHA)
        if (payloadAlpha > 0) {
            drawCompanionPayload(
                canvas, config, bounds, content, style, density,
                payloadAlpha, exchangeFrom, exchangeProgress,
            )
        }
        canvas.restoreToCount(saved)
    }

    /**
     * Draw the parent and its emerging bud as a single material and outer contour.
     * Called before primary payload, so neither the camera nor its glyph is obscured.
     * Once the neck pinches off, the ordinary two-shell renderer resumes.
     */
    // Морф-контур: каждый ранний выход отсекает кадр, который физически нечего рисовать.
    @Suppress("MagicNumber", "LongParameterList", "ReturnCount")
    fun drawJoined(
        canvas: Canvas,
        geometry: IslandGeometry,
        transition: CompanionTransition,
        pill: RectF,
        parentRadius: Float,
        primary: IslandContent,
        style: IslandRenderStyle,
    ): Boolean {
        if (transition.exchangeFrom != null && transition.exchangeProgress < 1f) {
            return drawLiquidExchange(canvas, geometry, transition, pill, parentRadius, primary, style)
        }
        val t = transition.reveal
        if (transition.config.separation != CompanionSeparation.DROP || t <= 0f || t >= 1f) return false
        val frame = CompanionMotion.frame(t, CompanionSeparation.DROP)
        val target = rect(geometry, transition.config, pill, transition.content)
        if (target.isEmpty || RectF.intersects(target, pill)) return false
        val halfHeight = placeDroplet(pill, target, frame) ?: return false
        if (!buildJoinedContour(pill, parentRadius, halfHeight, frame)) return false
        joinedBounds.set(pill)
        joinedBounds.union(movingRect)
        drawJoinedSurface(canvas, geometry, primary, style, parentRadius)
        return true
    }

    /**
     * Trade events inside a real single shell. Until contact the two rounded paths
     * remain separate; after contact a filled union/neck replaces both rims.
     * At peak fusion there is exactly one continuous round-rect, then the
     * same geometry runs in reverse with the new payloads.
     */
    private fun drawLiquidExchange(
        canvas: Canvas,
        geometry: IslandGeometry,
        transition: CompanionTransition,
        pill: RectF,
        parentRadius: Float,
        primary: IslandContent,
        style: IslandRenderStyle,
    ): Boolean {
        val old = transition.exchangeFrom ?: return false
        val progress = transition.exchangeProgress
        val config = transition.config
        val target = animatedBounds(geometry, config, pill, transition.content, old, progress)
        val fusion = CompanionMotion.exchangeFusion(progress)
        val contourReady = !target.isEmpty && buildExchangeContour(pill, target, parentRadius, fusion, config)
        if (contourReady) {
            drawJoinedSurface(canvas, geometry, primary, style, parentRadius)
            // The secondary glyph sinks into the liquid as the shared shell forms.
            // Primary content is drawn by IslandRenderer on the same exchange clock.
            val payloadAlpha = ((1f - fusion) * MAX_ALPHA).toInt()
            if (payloadAlpha > 0) {
                val save = canvas.save()
                canvas.clipPath(joinedContour)
                drawCompanionPayload(canvas, config, movingRect, transition.content, style,
                    geometry.densityPxPerDp, payloadAlpha, old, progress)
                canvas.restoreToCount(save)
            }
        }
        return contourReady
    }

    /**
     * Общий контур обмена: союз двух скруглений, шея на контакте и стягивание в одну
     * капсулу в конце. Каждый шаг отсекается по короткой схеме, как в исходной отрисовке.
     */
    private fun buildExchangeContour(
        pill: RectF,
        target: RectF,
        parentRadius: Float,
        fusion: Float,
        config: CompanionConfig,
    ): Boolean {
        val side = if (target.centerX() > pill.centerX()) 1f else -1f
        val edge = if (side > 0f) pill.right else pill.left
        val width = target.width()
        val center = target.centerX() +
            (edge - side * width * EXCHANGE_CENTER_PULL_SHARE - target.centerX()) * fusion
        val h = target.height() + (pill.height() - target.height()) * fusion
        movingRect.set(center - width / 2f, pill.centerY() - h / 2f, center + width / 2f, pill.centerY() + h / 2f)
        val dropletRadius = cornerRadius(target.height(), config.shape)
        val radius = dropletRadius + (parentRadius - dropletRadius) * fusion
        joinedBounds.set(pill)
        joinedBounds.union(movingRect)
        parentContour.rewind()
        parentContour.addRoundRect(pill, parentRadius, parentRadius, Path.Direction.CW)
        dropletContour.rewind()
        dropletContour.addRoundRect(movingRect, radius, radius, Path.Direction.CW)
        val near = if (side > 0f) movingRect.left else movingRect.right
        val touching = (near - edge) * side < parentRadius * EXCHANGE_NECK_CONTACT_SHARE && fusion > 0f
        return joinedContour.op(parentContour, dropletContour, Path.Op.UNION) &&
            (!touching || buildNeck(pill, h / 2f, CompanionMotionFrame(0f, 1f, 1f, 1f, 0f, fusion))) &&
            fuseExchangeCore(parentRadius, fusion)
    }

    /** Smooth the last portion into one capsule rather than leaving an interior seam. */
    private fun fuseExchangeCore(parentRadius: Float, fusion: Float): Boolean {
        if (fusion >= EXCHANGE_BLEND_START) {
            val t = ((fusion - EXCHANGE_BLEND_START) / EXCHANGE_BLEND_SPAN).coerceIn(0f, 1f)
            val blend = t * t * (EXCHANGE_SMOOTH_PEAK - 2f * t)
            // RoundRect is a true shared outer path; union a widening core before the final frame.
            val inset = (1f - blend) * joinedBounds.height() * EXCHANGE_CORE_INSET_SHARE
            val coreRadius = parentRadius * (1f - EXCHANGE_CORE_RADIUS_SHARE * (1f - blend))
            neck.rewind()
            neck.addRoundRect(joinedBounds.left, joinedBounds.top + inset,
                joinedBounds.right, joinedBounds.bottom - inset,
                coreRadius, coreRadius, Path.Direction.CW)
            if (blend >= EXCHANGE_BLEND_SINGLE) {
                joinedContour.set(neck)
            } else if (!joinedContour.op(neck, Path.Op.UNION)) {
                return false
            }
        }
        return true
    }

    /** Ставит каплю по её центру и возвращает половину высоты; null — рисовать нечего. */
    private fun placeDroplet(pill: RectF, target: RectF, frame: CompanionMotionFrame): Float? {
        val center = liquidCenter(pill, target, frame)
        val halfWidth = target.width() * frame.scaleX / 2f
        val halfHeight = target.height() * frame.scaleY / 2f
        movingRect.set(
            center - halfWidth,
            target.centerY() - halfHeight,
            center + halfWidth,
            target.centerY() + halfHeight,
        )
        val side = if (target.centerX() > pill.centerX()) 1f else -1f
        val edge = if (side > 0f) pill.right else pill.left
        val near = center - side * halfWidth
        val distance = (near - edge) * side
        if (distance > 0f && frame.neckAlpha <= 0f) return null
        return halfHeight
    }

    /** Объединяет родителя, каплю и (пока жива) перемычку в один контур. */
    private fun buildJoinedContour(
        pill: RectF,
        parentRadius: Float,
        halfHeight: Float,
        frame: CompanionMotionFrame,
    ): Boolean {
        parentContour.rewind()
        parentContour.addRoundRect(pill, parentRadius, parentRadius, Path.Direction.CW)
        dropletContour.rewind()
        dropletContour.addRoundRect(movingRect, halfHeight, halfHeight, Path.Direction.CW)
        if (!joinedContour.op(parentContour, dropletContour, Path.Op.UNION)) return false
        return buildNeck(pill, halfHeight, frame)
    }

    /** Перемычка — кубическая шейка между родителем и каплей; гаснет вместе с neckAlpha. */
    private fun buildNeck(pill: RectF, halfHeight: Float, frame: CompanionMotionFrame): Boolean {
        val side = if (movingRect.centerX() > pill.centerX()) 1f else -1f
        val edge = if (side > 0f) pill.right else pill.left
        val near = movingRect.centerX() - side * movingRect.width() / HALF
        val distance = (near - edge) * side
        if (distance <= -halfHeight || frame.neckAlpha <= 0f) return true
        val tip = movingRect.centerX()
        val root = edge - side * pill.height() * NECK_ROOT_SHARE
        val waist = root + (tip - root) * NECK_WAIST_SHARE
        val y = pill.centerY()
        val rootHalf = pill.height() * NECK_ROOT_HALF_SHARE
        val tipHalf =
            halfHeight * NECK_TIP_HALF_SHARE * (NECK_TIP_MIN_SHARE + NECK_TIP_SPAN_SHARE * frame.neckAlpha)
        val waistHalf = minOf(rootHalf, tipHalf) * frame.neckAlpha * frame.neckAlpha * NECK_TAPER
        val tangent = (tip - root) * NECK_TANGENT_SHARE
        neck.rewind()
        neck.moveTo(root, y - rootHalf)
        neck.cubicTo(root + tangent, y - rootHalf, waist - tangent, y - waistHalf, waist, y - waistHalf)
        neck.cubicTo(waist + tangent, y - waistHalf, tip - tangent, y - tipHalf, tip, y - tipHalf)
        neck.lineTo(tip, y + tipHalf)
        neck.cubicTo(tip + tangent, y + tipHalf, waist + tangent, y + waistHalf, waist, y + waistHalf)
        neck.cubicTo(waist - tangent, y + waistHalf, root + tangent, y + rootHalf, root, y + rootHalf)
        neck.close()
        return joinedContour.op(neck, Path.Op.UNION)
    }

    /** Тема рисует материал по общему контуру; классика — плоскую заливку с кромкой. */
    private fun drawJoinedSurface(
        canvas: Canvas,
        geometry: IslandGeometry,
        primary: IslandContent,
        style: IslandRenderStyle,
        parentRadius: Float,
    ) {
        val density = geometry.densityPxPerDp
        if (!style.isThemed) {
            fillPaint.color = style.surfaceColor
            if (geometry.hasCameraAnchor) fillPaint.alpha = MAX_ALPHA
            canvas.drawPath(joinedContour, fillPaint)
            strokePaint.color = style.outlineColor
            strokePaint.strokeWidth = style.outlineWidthDp * density
            if (strokePaint.strokeWidth > 0f) canvas.drawPath(joinedContour, strokePaint)
            return
        }
        // Контур анимируется, поэтому compositor-окно ему не достаётся.
        themePainters.painter(style).drawSurface(
            canvas, joinedBounds, parentRadius, density, style.toneColors(NeonPalette.tone(primary)),
            opacity = style.themeOpacity, frost = style.frost, glow = style.glow,
            material = style.material,
            tint = if (style.isNeon) 0xFF151B3A.toInt() else style.surfaceColor or 0xFF000000.toInt(),
            contour = joinedContour,
            minimumOpacity = if (style.material.enabled) 0.72f else 0f,
        )
    }

    /** Move the inner edge rather than sliding a finished pill out of the parent. */
    private fun liquidCenter(pill: RectF, target: RectF, frame: CompanionMotionFrame): Float {
        val side = if (target.centerX() > pill.centerX()) 1f else -1f
        val edge = if (side > 0f) pill.right else pill.left
        val targetNear = if (side > 0f) target.left else target.right
        val gap = (targetNear - edge) * side
        val near = CompanionMotion.liquidNearOffset(pill.height(), target.width(), gap, frame.travel)
        return edge + side * (near + target.width() * frame.scaleX / 2f)
    }

    private fun animatedBounds(
        geometry: IslandGeometry,
        config: CompanionConfig,
        pill: RectF?,
        content: IslandContent,
        previous: IslandContent?,
        progress: Float,
    ): RectF {
        val target = rect(geometry, config, pill, content)
        animatedBounds.set(target)
        if (previous != null) {
            val origin = rect(geometry, config, pill, previous)
            if (origin.isEmpty || animatedBounds.isEmpty) return animatedBounds
            val fraction = CompanionMotion.exchangeMix(progress)
            // A larger old label may fit only on the opposite edge. Don't
            // interpolate ACROSS the camera/main island in that case.
            val sameSide = pill == null || (origin.centerX() - pill.centerX()) *
                (animatedBounds.centerX() - pill.centerX()) >= 0f
            if (sameSide) {
                animatedBounds.set(
                    origin.left + (animatedBounds.left - origin.left) * fraction,
                    origin.top + (animatedBounds.top - origin.top) * fraction,
                    origin.right + (animatedBounds.right - origin.right) * fraction,
                    origin.bottom + (animatedBounds.bottom - origin.bottom) * fraction,
                )
            }
        }
        return animatedBounds
    }

    private fun attachmentOffset(
        canvas: Canvas,
        pill: RectF?,
        bounds: RectF,
        style: IslandRenderStyle,
        frame: CompanionMotionFrame,
        attached: Boolean,
        exchanging: Boolean,
        progress: Float,
        alpha: Int,
        density: Float,
        separation: CompanionSeparation,
    ): Float {
        if (!attached || pill == null) return 0f
        val side = if (bounds.centerX() < pill.centerX()) -1f else 1f
        val edge = if (side > 0f) pill.right else pill.left
        // POP/SLIDE keep their own external start; DROP begins inside the parent.
        val movingCenter = when (separation) {
            CompanionSeparation.DROP -> liquidCenter(pill, bounds, frame)
            CompanionSeparation.POP -> bounds.centerX()
            CompanionSeparation.SLIDE -> {
                val start = edge - side * bounds.width() * SLIDE_START_SHARE
                start + (bounds.centerX() - start) * frame.travel
            }
        }
        val pull =
            if (exchanging) {
                val pulse = CompanionMotion.exchangePulse(progress)
                val gap = ((if (side > 0f) bounds.left else bounds.right) - edge) * side
                drawExchangeBridge(canvas, pill, bounds, style, progress, side, alpha, density)
                gap.coerceAtLeast(0f) * pulse * EXCHANGE_PULL_SHARE
            } else {
                0f
            }
        return movingCenter - bounds.centerX() - side * pull
    }

    private fun drawCompanionShell(
        canvas: Canvas,
        config: CompanionConfig,
        content: IslandContent,
        bounds: RectF,
        density: Float,
        style: IslandRenderStyle,
        alpha: Int,
        systemBlur: Boolean,
    ) {
        val radius = cornerRadius(bounds.height(), config.shape)
        fillPaint.color = style.surfaceColor
        fillPaint.alpha = scaledAlpha(alpha, style.surfaceColor)
        if (systemBlur) fillPaint.alpha = minOf(fillPaint.alpha, alpha * BLUR_ALPHA_PERCENT / PERCENT_MAX)
        if (!style.isThemed) {
            canvas.drawRoundRect(bounds, radius, radius, fillPaint)
        }
        if (style.isThemed) {
            val painter = themePainters.painter(style)
            val tone = if (style.isCoral) NeonTone.VIOLET else NeonPalette.tone(content)
            val tint = if (style.isNeon) 0xFF151B3A.toInt() else style.surfaceColor or 0xFF000000.toInt()
            painter.drawSurface(
                canvas,
                bounds,
                radius,
                density,
                style.toneColors(tone),
                alpha,
                opacity = style.themeOpacity, frost = style.frost, glow = style.glow,
                material = style.material, tint = tint,
                minimumOpacity = if (style.material.enabled) 0.72f else 0f,
            )
        } else {
            strokePaint.color = style.outlineColor
            strokePaint.strokeWidth = style.outlineWidthDp * density
            strokePaint.alpha = scaledAlpha(alpha, style.outlineColor)
            if (strokePaint.strokeWidth > 0f) canvas.drawRoundRect(bounds, radius, radius, strokePaint)
        }
    }

    private fun drawCompanionPayload(
        canvas: Canvas,
        config: CompanionConfig,
        bounds: RectF,
        content: IslandContent,
        style: IslandRenderStyle,
        density: Float,
        alpha: Int,
        from: IslandContent?,
        exchangeProgress: Float,
    ) {
        if (from == null) {
            drawProgress(canvas, density, bounds, config, content, style, alpha)
            drawGlyphAndValue(canvas, density, bounds, config, content, style, alpha)
            return
        }
        val mix = CompanionMotion.exchangeMix(exchangeProgress)
        val shift = IslandTokens.VALUE_SWAP_SHIFT_DP * density
        val previous = canvas.save()
        canvas.translate(0f, shift * mix)
        val oldAlpha = (alpha * (1f - mix)).toInt()
        drawProgress(canvas, density, bounds, config, from, style, oldAlpha)
        drawGlyphAndValue(canvas, density, bounds, config, from, style, oldAlpha)
        canvas.restoreToCount(previous)

        val next = canvas.save()
        canvas.translate(0f, -shift * (1f - mix))
        val newAlpha = (alpha * mix).toInt()
        drawProgress(canvas, density, bounds, config, content, style, newAlpha)
        drawGlyphAndValue(canvas, density, bounds, config, content, style, newAlpha)
        canvas.restoreToCount(next)
    }

    /** Brief light filament links the two shells while their events trade places. */
    private fun drawExchangeBridge(
        canvas: Canvas,
        pill: RectF,
        bounds: RectF,
        style: IslandRenderStyle,
        progress: Float,
        side: Float,
        alpha: Int,
        density: Float,
    ) {
        val pulse = CompanionMotion.exchangePulse(progress)
        if (pulse <= 0f) return
        val from = if (side > 0f) pill.right else pill.left
        val to = if (side > 0f) bounds.left else bounds.right
        if ((to - from) * side <= 0f) return
        val middle = (from + to) / 2f
        neckRims.rewind()
        neckRims.moveTo(from, pill.centerY())
        neckRims.cubicTo(
            middle, pill.centerY(), middle, bounds.centerY(), to, bounds.centerY(),
        )
        strokePaint.style = Paint.Style.STROKE
        strokePaint.color = if (style.isThemed) style.accentColor else style.outlineColor
        strokePaint.strokeWidth = EXCHANGE_BRIDGE_WIDTH_DP * density
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.alpha = scaledAlpha(
            (alpha * pulse * EXCHANGE_BRIDGE_MAX_ALPHA).toInt(), strokePaint.color,
        )
        canvas.drawPath(neckRims, strokePaint)
        val saved = canvas.save()
        val dot = from + (to - from) * CompanionMotion.exchangeMix(progress)
        fillPaint.color = strokePaint.color
        fillPaint.alpha = (alpha * pulse).toInt().coerceIn(0, MAX_ALPHA)
        canvas.drawCircle(
            dot,
            (pill.centerY() + bounds.centerY()) / HALF,
            EXCHANGE_DOT_RADIUS_DP * density,
            fillPaint,
        )
        canvas.restoreToCount(saved)
    }

    /** Значок события слева, короткое значение — справа внутри той же доли. */
    private fun drawGlyphAndValue(
        canvas: Canvas,
        density: Float,
        bounds: RectF,
        config: CompanionConfig,
        content: IslandContent,
        style: IslandRenderStyle,
        alpha: Int,
    ) {
        val label = companionValue(content, density, textPaint)
        val glyphSize = bounds.height() * COMPANION_GLYPH_SHARE
        // Доля читается как часть острова: монохромный значок, без чужого цветного пятна.
        val color = if (style.isThemed) style.toneColors(NeonPalette.tone(content)).light else style.textPrimaryColor
        val glyph = if (style.isThemed) NeonPalette.glyph(content) else content.glyph
        // Когда снизу идёт дорожка прогресса, значок и текст поднимаются: иначе строка
        // ложится прямо на линию и читается как подчёркивание.
        val lift =
            if (content.progress != null && !config.progressRing) {
                (IslandTokens.COMPANION_LINE_INSET_DP + IslandTokens.COMPANION_LINE_DP) * density / HALF
            } else {
                0f
            }
        val centerY = bounds.centerY() - lift
        if (label.isEmpty()) {
            glyphPainter.draw(canvas, glyph, bounds.centerX(), centerY, glyphSize, color, alpha)
            return
        }
        textPaint.textSize = IslandTokens.COMPANION_TEXT_SP * density
        textPaint.color = style.textPrimaryColor
        textPaint.typeface = typefaces.get(style.typefaceFamily, bold = true)
        textPaint.alpha = alpha
        val textWidth = textPaint.measureText(label)
        // Anchor the glyph and label to opposite edges to preserve the measured gap.
        val inset = IslandTokens.COMPANION_PADDING_DP * density
        val glyphX = bounds.left + inset + glyphSize / HALF
        glyphPainter.draw(canvas, glyph, glyphX, centerY, glyphSize, color, alpha)
        textPaint.getFontMetrics(textMetrics)
        val baseline = centerY - (textMetrics.ascent + textMetrics.descent) / HALF
        canvas.drawText(label, bounds.right - inset - textWidth, baseline, textPaint)
    }

    /**
     * Прогресс: дуга по контуру доли или тонкая линия по нижнему краю.
     * Дуга читается как таймер, линия — как воспроизведение.
     */
    private fun drawProgress(
        canvas: Canvas,
        density: Float,
        bounds: RectF,
        config: CompanionConfig,
        content: IslandContent,
        style: IslandRenderStyle,
        alpha: Int,
    ) {
        val progress = content.progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: return
        // Круглая доля без значения: короткая линия под значком читается как смазанная
        // чёрточка, поэтому прогресс идёт кольцом по контуру (Apple HIG, «minimal»).
        val circle = bounds.width() <= bounds.height() + CIRCLE_EPSILON
        if (!config.progressRing && !circle) {
            val lineHeight = IslandTokens.COMPANION_LINE_DP * density
            val inset = IslandTokens.COMPANION_LINE_INSET_DP * density
            val track = ringRect
            track.set(
                bounds.left + inset,
                bounds.bottom - inset - lineHeight,
                bounds.right - inset,
                bounds.bottom - inset,
            )
            strokePaint.color = style.textSecondaryColor
            strokePaint.alpha = alpha / LINE_TRACK_DIVISOR
            strokePaint.strokeWidth = lineHeight
            canvas.drawRoundRect(track, lineHeight / HALF, lineHeight / HALF, strokePaint)
            if (progress > 0f) {
                track.right = track.left + track.width() * progress
                strokePaint.color = style.textPrimaryColor
                strokePaint.alpha = alpha
                canvas.drawRoundRect(track, lineHeight / HALF, lineHeight / HALF, strokePaint)
            }
            return
        }
        drawContourProgress(canvas, density, bounds, config.shape, style, progress, alpha)
    }

    private fun drawContourProgress(
        canvas: Canvas,
        density: Float,
        bounds: RectF,
        shape: CompanionShape,
        style: IslandRenderStyle,
        progress: Float,
        alpha: Int,
    ) {
        val optical = style.isLiquidGlass && style.material.enabled
        val stroke = (if (optical) OPTICAL_RING_WIDTH_DP else IslandTokens.COMPANION_RING_WIDTH_DP) * density
        val inset = stroke / HALF + if (optical) OPTICAL_INSET_DP * density else 0f
        ringRect.set(bounds)
        ringRect.inset(inset, inset)
        if (ringRect.isEmpty) return
        val corner = (cornerRadius(bounds.height(), shape) - inset).coerceIn(0f, ringRect.height() / HALF)
        contour.rewind()
        contour.addRoundRect(ringRect, corner, corner, Path.Direction.CW)
        strokePaint.color = style.textSecondaryColor
        strokePaint.alpha = alpha / LINE_TRACK_DIVISOR
        strokePaint.strokeWidth = stroke
        strokePaint.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(contour, strokePaint)
        strokePaint.color = style.accentColor
        strokePaint.alpha = if (optical) (alpha * OPTICAL_RING_ALPHA).toInt() else alpha
        if (progress >= 1f) {
            canvas.drawPath(contour, strokePaint)
        } else if (progress > 0f) {
            contourMeasure.setPath(contour, false)
            contourSegment.rewind()
            if (contourMeasure.getSegment(0f, contourMeasure.length * progress, contourSegment, true)) {
                canvas.drawPath(contourSegment, strokePaint)
            }
        }
    }
}

private fun cornerRadius(
    height: Float,
    shape: CompanionShape,
): Float = when (shape) {
    CompanionShape.PILL -> height / HALF
    CompanionShape.ROUNDED_SQUARE -> height * ROUNDED_SHARE
    CompanionShape.SHARP -> height * SHARP_SHARE
    CompanionShape.SHARP_BEARD -> height * SHARP_SHARE
}

/** При SLIDE невидимая часть доли отсекается по основной капсуле, пока идёт появление. */
private fun shouldClipToPill(
    attached: Boolean,
    separation: CompanionSeparation,
    reveal: Float,
): Boolean = attached && separation == CompanionSeparation.SLIDE && reveal < 1f

/**
 * Стационарный круглый остров может отдать заливку системному блюру; анимированная
 * капля и «борода» сохраняют собственный Canvas-контур.
 */
private fun isSystemBlur(
    reveal: Float,
    exchangeFrom: IslandContent?,
    offset: Float,
    frame: CompanionMotionFrame,
    bounds: RectF,
    corner: Float,
    backgroundBlur: ((RectF, Float) -> Boolean)?,
): Boolean = reveal >= 1f && exchangeFrom == null &&
    kotlin.math.abs(offset) < STATIONARY_OFFSET_PX &&
    kotlin.math.abs(frame.scaleX - 1f) < STATIONARY_SCALE &&
    kotlin.math.abs(frame.scaleY - 1f) < STATIONARY_SCALE &&
    backgroundBlur?.invoke(bounds, corner) == true

private const val HALF = 2f
private const val COMPANION_SCALE = 0.82f
private const val EXCHANGE_SWELL = 0.06f
private const val EXCHANGE_SQUASH = 0.14f

/** Доля «притяжения» центра при обмене содержимым. */
private const val EXCHANGE_PULL_SHARE = 0.75f
private const val EXCHANGE_DOT_RADIUS_DP = 2.5f
private const val EXCHANGE_BRIDGE_WIDTH_DP = 1.3f
private const val EXCHANGE_BRIDGE_MAX_ALPHA = 0.6f
private const val COMPANION_GLYPH_SHARE = 0.52f
private const val ROUNDED_SHARE = 0.3f
private const val SHARP_SHARE = 0.12f
private const val LINE_TRACK_DIVISOR = 3

/** Допуск «доля круглая»: ширина равна высоте. */
private const val CIRCLE_EPSILON = 1f

/**
 * Итоговая альфа кисти: общая альфа появления, умноженная на собственную прозрачность
 * цвета. `Paint.alpha` затирает альфу из цвета, поэтому её нужно пересчитать вручную.
 */
private fun scaledAlpha(
    globalAlpha: Int,
    color: Int,
): Int = (globalAlpha * Color.alpha(color) / MAX_ALPHA).coerceIn(0, MAX_ALPHA)

private const val MAX_ALPHA = 255

/** Snapshot shared by the overlay and settings preview on a liquid-split frame. */
data class CompanionTransition(
    val config: CompanionConfig,
    val content: IslandContent,
    val reveal: Float,
    val exchangeFrom: IslandContent? = null,
    val exchangeProgress: Float = 1f,
)

/** Внутрь доли попадает только короткое значение: «62 %», «HR», «3». */
private fun companionValue(
    content: IslandContent?,
    density: Float,
    paint: Paint,
): String {
    val value = content?.value.orEmpty().trim()
    if (value.isEmpty()) return ""
    paint.textSize = IslandTokens.COMPANION_TEXT_SP * density
    val longest = IslandTokens.COMPANION_MAX_TEXT_DP * density
    return if (paint.measureText(value) <= longest) value else ""
}

/** Кадр считается неподвижным, пока смещение и масштаб не вышли из этих границ. */
private const val STATIONARY_OFFSET_PX = 0.5f
private const val STATIONARY_SCALE = 0.01f

/** Системный блюр делает корпус светлее: сверху ограничиваем непрозрачность. */
private const val BLUR_ALPHA_PERCENT = 68
private const val PERCENT_MAX = 100

/** Оптическое кольцо тоньше обычного и чуть отступает внутрь. */
private const val OPTICAL_RING_WIDTH_DP = 0.95f
private const val OPTICAL_INSET_DP = 1.2f
private const val OPTICAL_RING_ALPHA = 0.82f

/** Геометрия перемычки: где она крепится, где сужается и насколько гнётся. */
private const val NECK_ROOT_SHARE = 0.30f
private const val NECK_WAIST_SHARE = 0.60f
private const val NECK_ROOT_HALF_SHARE = 0.32f
private const val NECK_TIP_HALF_SHARE = 0.78f
private const val NECK_TIP_MIN_SHARE = 0.45f
private const val NECK_TIP_SPAN_SHARE = 0.55f
private const val NECK_TAPER = 0.84f
private const val NECK_TANGENT_SHARE = 0.18f

/** Форма обмена содержимым: стягивание центра, включение шеи и слияние в одну капсулу. */
private const val EXCHANGE_CENTER_PULL_SHARE = 0.12f
private const val EXCHANGE_NECK_CONTACT_SHARE = 0.55f
private const val EXCHANGE_BLEND_START = 0.80f
private const val EXCHANGE_BLEND_SPAN = 0.20f
private const val EXCHANGE_SMOOTH_PEAK = 3f
private const val EXCHANGE_CORE_INSET_SHARE = 0.30f
private const val EXCHANGE_CORE_RADIUS_SHARE = 0.35f
private const val EXCHANGE_BLEND_SINGLE = 0.999f

/** Стартовое смещение выезжающей доли для SLIDE — доля её ширины. */
private const val SLIDE_START_SHARE = 0.35f
