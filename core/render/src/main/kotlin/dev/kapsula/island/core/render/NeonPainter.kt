package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.SakuraPetals
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.model.StudioMotifFrame
import dev.kapsula.island.core.model.StudioMotifLayout
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.model.GlassMaterialConfig

/**
 * Отрисовка оформленных тем без промежуточных слоёв: градиенты масштабируются под форму
 * на текущем кадре.
 *
 * [Skin.NEON] — сине-фиолетовый градиент по кольцу: слева бирюза, к середине синий,
 * к правому краю фиолетовый; карточка уходит в фиолет.
 *
 * [Skin.GLASS] — прежний идентификатор Titanium Mist: матовый графит и мятный контур.
 */
@Suppress("MagicNumber", "TooManyFunctions") // Пропорции света и стопы — оформление темы.
internal class NeonPainter(
    private val skin: Skin = Skin.NEON,
    private val dual: ThemeColors? = null,
) {
    enum class Skin {
        NEON,
        GLASS,
        CORAL,
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val matrix = Matrix()
    private val badge = RectF()
    private val studio = dual?.studio
    private val studioPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val studioClip = Path()
    private val studioInner = RectF()
    private val studioPatch = Path()
    private val studioOval = RectF()
    private var motifWidth = Float.NaN
    private var motifHeight = Float.NaN
    private var motifDensity = Float.NaN
    private var motifFrame: StudioMotifFrame? = null
    private val petals = SakuraPetalPainter()
    private val sakuraArt = SakuraGlassPainter()
    private val winterArt = WinterPainter()
    private val rainArt by lazy { RainPainter() }
    private val moltenArt by lazy { MoltenPainter() }
    private val abyssArt by lazy { AbyssPainter() }
    private val fractalArt by lazy { FractalPainter() }
    private val gemstoneArt by lazy { GemstonePainter() }
    private val aquarelleArt by lazy { AquarellePainter() }
    private val printArt by lazy { ArtPrintPainter() }
    private val purrArt by lazy { PurrPainter() }
    var sceneMotion: SceneMotion = SceneMotion.STATIC
    private val isGlass = skin == Skin.GLASS
    private val isCoral = skin == Skin.CORAL
    private fun colors(tone: NeonTone) = dual?.let { DualToneRenderPalette.colors(it, tone) }
        ?: if (isCoral) CoralTidePalette.colors(tone) else NeonPalette.colors(tone)
    private var activeContour: Path? = null
    private val body = dual?.let { diagonal(it.warmSurface.toInt(), it.background.toInt(), it.coolSurface.toInt()) } ?:
        if (isCoral) {
            vertical(0xFF173C39.toInt(), 0xFF09171A.toInt(), 0xFF40272B.toInt())
        } else if (isGlass) {
            vertical(GLASS_TOP, GLASS_MIDDLE, GLASS_BOTTOM)
        } else {
            vertical(NEON_TOP, NEON_MIDDLE, NEON_BOTTOM)
        }
    private val button = dual?.let { diagonal(it.warmSurface.toInt(), it.surface.toInt(), it.coolSurface.toInt()) } ?:
        if (isCoral) {
            vertical(0xFF22534D.toInt(), 0xFF14292C.toInt(), 0xFF512E30.toInt())
        } else if (isGlass) {
            vertical(GLASS_BUTTON_TOP, GLASS_BUTTON_MIDDLE, GLASS_BUTTON_BOTTOM)
        } else {
            vertical(NEON_BUTTON_TOP, NEON_BUTTON_MIDDLE, NEON_BUTTON_BOTTOM)
        }
    /** Тема выбирает цвет по одному правилу: своя палитра, коралл или неон. */
    private fun toneColors(tone: NeonTone): ToneColors =
        if (isCoral || dual != null) colors(tone) else when (tone) {
            NeonTone.MINT -> MintColors
            NeonTone.VIOLET -> VioletColors
            NeonTone.RED -> RedColors
            else -> colors(tone)
        }

    private val activeButton = dual?.let {
        diagonal(it.warmSurface.toInt(), it.surface.toInt(), it.coolSurface.toInt())
    } ?:
        if (isCoral) {
            vertical(0xFF386D60.toInt(), 0xFF284641.toInt(), 0xFF98534D.toInt())
        } else if (isGlass) {
            vertical(GLASS_ACTIVE_TOP, GLASS_ACTIVE_MIDDLE, GLASS_ACTIVE_BOTTOM)
        } else {
            vertical(NEON_ACTIVE_TOP, NEON_ACTIVE_MIDDLE, NEON_ACTIVE_BOTTOM)
        }
    private val meter = dual?.let { spectrum(it.progressColors) } ?:
        if (isCoral) {
            horizontal(0xFFD2F9EE.toInt(), 0xFF65DCC7.toInt(), 0xFFFF857D.toInt())
        } else if (isGlass) {
            vertical(GLASS_METER_TOP, GLASS_METER_MIDDLE, GLASS_METER_BOTTOM)
        } else {
            vertical(NEON_METER_TOP, NEON_METER_MIDDLE, NEON_METER_BOTTOM)
        }

    /** Неон: горизонтальный градиент кольца и заливки — бирюза → синий → фиолет. */
    private val neonRim = dual?.let { spectrum(it.rimColors) } ?: if (isCoral) {
        horizontal(0xFFFF857D.toInt(), 0xFF558B80.toInt(), 0xFF65DCC7.toInt())
    } else {
        horizontal(NEON_RIM_START, NEON_RIM_MIDDLE, NEON_RIM_END)
    }
    private val neonLeftLight = Light(colors(NeonTone.BLUE))
    private val neonRightLight = Light(toneColors(NeonTone.VIOLET))
    private val mintGlow = spot(toneColors(NeonTone.MINT).light, toneColors(NeonTone.MINT).bright)
    private val violetGlow = toneColors(NeonTone.VIOLET).let {
        spot(it.light.withAlpha(125), it.core.withAlpha(65))
    }
    private val redGlow = toneColors(NeonTone.RED).let {
        spot(it.light.withAlpha(125), it.core.withAlpha(60))
    }
    private val neonGloss = dual?.let {
        diagonal(it.primary.toInt().withAlpha(45), it.secondary.toInt().withAlpha(18), Color.TRANSPARENT)
    } ?: if (isCoral) {
        diagonal(0x49FFF0DA, 0x1365DCC7, Color.TRANSPARENT)
    } else {
        diagonal(0x49C7F7FF, 0x0D6BB8FF, Color.TRANSPARENT)
    }
    private val neonBodyLeft =
        spot(
            colors(NeonTone.BLUE).core.withAlpha(84),
            colors(NeonTone.BLUE).core.withAlpha(22),
        )

    /** Стекло: нейтральные белые блики, без цветного свечения. */
    private val glassRim = diagonal(GLASS_RIM_LIGHT, GLASS_RIM_MIDDLE, GLASS_RIM_DEEP)

    @Suppress("UNUSED_PARAMETER")
    fun drawSurface(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        density: Float,
        tone: ToneColors,
        alpha: Int = 255,
        drawFill: Boolean = true,
        opacity: Float = 1f,
        frost: Float = 0f,
        glow: Float = 1f,
        drawRim: Boolean = true,
        contour: Path? = null,
        material: GlassMaterialConfig = GlassMaterialConfig(),
        tint: Int = if (isGlass) 0xFF172129.toInt() else 0xFF151B3A.toInt(),
        minimumOpacity: Float = 0f,
        studioPhase: Float = 1f,
    ) {
        if (bounds.isEmpty || alpha <= 0) return
        activeContour = contour
        try {
            if (studio != null) {
                drawStudioSurface(canvas, bounds, radius, density, alpha, opacity, glow, drawFill, drawRim,
                    studioPhase, shell = true)
                return
            }
            val fillAlpha = (alpha * opacity.coerceIn(MIN_OPACITY, 1f)).toInt()
            val rimAlpha = (alpha * glow.coerceIn(0f, 1f)).toInt()
            if (drawFill) {
                if (dual != null) drawDiagonal(canvas, fill, body, bounds, radius, fillAlpha)
                else drawVertical(canvas, fill, body, bounds, radius, fillAlpha)
                if (!isGlass) {
                    drawNeonFill(canvas, bounds, radius, fillAlpha, tone)
                }
            }
            if (drawRim) {
                if (isGlass) {
                    stroke.strokeWidth = density
                    drawDiagonal(canvas, stroke, glassRim, bounds, radius, rimAlpha)
                } else {
                    drawNeonRim(canvas, bounds, radius, density, rimAlpha)
                }
            }
        } finally {
            activeContour = null
        }
    }

    /** Cache the last artboard; translation is handled by the current surface bounds. */
    private fun motifLayout(material: StudioMaterial, width: Float, height: Float, density: Float): StudioMotifFrame {
        val cached = motifFrame
        val dimensionsUnchanged = motifWidth == width && motifHeight == height && motifDensity == density
        if (cached != null && dimensionsUnchanged) return cached
        motifWidth = width
        motifHeight = height
        motifDensity = density
        return StudioMotifLayout.resolve(material, width, height, density).also { motifFrame = it }
    }

    /** Bounded decoration pass replaces the original neon glow stack for Studio themes. */
    // Один проход мотива: буферы, клип и порядок слоёв связаны — дробление разошлось бы с эталоном.
    @Suppress("CyclomaticComplexMethod", "LongMethod", "NestedBlockDepth")
    private fun drawStudioSurface(
        canvas: Canvas, bounds: RectF, radius: Float, density: Float, alpha: Int,
        opacity: Float, glow: Float, drawFill: Boolean, drawRim: Boolean, phase: Float = 1f,
        shell: Boolean = false,
        control: Boolean = false,
    ) {
        val theme = dual ?: return
        val material = studio ?: return
        val fillAlpha = (alpha * opacity.coerceIn(if (material.light) .88f else MIN_OPACITY, 1f)).toInt()
        val rimAlpha = (alpha * (.55f + .45f * glow.coerceIn(0f,1f))).toInt()
        if (drawFill) {
            if (material.flat) {
                fill.color = theme.surface.toInt()
                fill.alpha = fillAlpha
                fill.shader = null
                val contour = activeContour
                if (contour == null) canvas.drawRoundRect(bounds, radius, radius, fill)
                else canvas.drawPath(contour, fill)
            } else {
                drawDiagonal(canvas, fill, button, bounds, radius, fillAlpha)
            }
            studioClip.rewind()
            val contour = activeContour
            if (contour == null) studioClip.addRoundRect(bounds, radius, radius, Path.Direction.CW)
            else studioClip.set(contour)
            val saved = canvas.save()
            canvas.clipPath(studioClip)
            val w = bounds.width()
            val h = bounds.height()
            val motif = motifLayout(material, w, h, density)
            val detail = motif.fullDetail
            val reveal = .65f + .35f * phase.coerceIn(0f,1f)
            val strength = (if (material == StudioMaterial.KINTSUGI) .32f else .13f) * reveal
            studioPaint.style = Paint.Style.FILL
            if (motif.visible && detail && !material.livingScene) {
                for (patch in material.patches) {
                    studioPatch.rewind()
                    patch.points.forEachIndexed { i, pt ->
                        val x = bounds.left + motif.x(pt.x)
                        val y = bounds.top + motif.y(pt.y)
                        if (i == 0) studioPatch.moveTo(x,y) else studioPatch.lineTo(x,y)
                    }
                    studioPatch.close()
                    studioPaint.color = material.swatches[patch.colorIndex].toInt()
                    studioPaint.alpha = (fillAlpha * .25f * reveal).toInt()
                    canvas.drawPath(studioPatch,studioPaint)
                }
                for (oval in material.ovals) {
                    val cx = bounds.left + motif.x(oval.x)
                    val cy = bounds.top + motif.y(oval.y)
                    val rx = motif.width * oval.rx
                    val ry = motif.height * oval.ry
                    studioOval.set(cx-rx,cy-ry,cx+rx,cy+ry)
                    val rotate = canvas.save()
                    canvas.rotate(oval.rotation,cx,cy)
                    studioPaint.color = material.swatches[oval.colorIndex].toInt()
                    studioPaint.alpha = (fillAlpha*.23f*reveal).toInt()
                    canvas.drawOval(studioOval,studioPaint)
                    canvas.restoreToCount(rotate)
                }
            }
            studioPaint.strokeWidth = (if (material.flat) .75f else 1f) * density
            studioPaint.style = Paint.Style.STROKE
            for ((index,line) in material.lines.withIndex()) {
                val skipLine = material.livingScene || !motif.visible || (!detail && index % 4 != 0)
                if (skipLine) continue
                studioPaint.color = material.swatches[line.colorIndex % material.swatches.size].toInt()
                studioPaint.alpha = (fillAlpha * strength).toInt()
                canvas.drawLine(bounds.left + motif.x(line.x1), bounds.top + motif.y(line.y1),
                    bounds.left + motif.x(line.x2), bounds.top + motif.y(line.y2), studioPaint)
            }
            studioPaint.style = Paint.Style.FILL
            for ((index,dot) in material.dots.withIndex()) {
                val skipDot = material.livingScene || !motif.visible || (!detail && index % 3 != 0)
                if (skipDot) continue
                studioPaint.color = material.swatches[dot.colorIndex % material.swatches.size].toInt()
                studioPaint.alpha = (fillAlpha * if (material.flat) .12f else .17f).toInt()
                canvas.drawCircle(bounds.left + motif.x(dot.x), bounds.top + motif.y(dot.y),
                    motif.radius(dot.radius), studioPaint)
            }
            if (!material.flat) {
                val sheen = if (material == StudioMaterial.RAIN) material.sheen * .48f else material.sheen
                drawDiagonal(canvas, fill, neonGloss, bounds, radius, (fillAlpha * sheen).toInt())
            }
            if (material == StudioMaterial.PURR) {
                val tick = SakuraPetals.interval(sceneMotion)
                val time = if (tick == 0L) 0L else SystemClock.uptimeMillis()/tick*tick
                purrArt.drawGlass(canvas,bounds,fillAlpha,active=!control || glow>.5f)
                if(control) {
                    purrArt.drawButtonTrail(canvas,bounds,density,time,sceneMotion,fillAlpha,glow>.5f)
                } else {
                    purrArt.drawPrints(canvas,bounds,density,time,if(shell) sceneMotion else SceneMotion.STATIC,
                        (fillAlpha*.98f).toInt(),seed=31,dense=true)
                    // All expanded event types share this shell, not just music/charging.
                    if(shell && phase>.02f) {
                        val artOpacity = if(h<60f*density) .68f else .91f
                        purrArt.drawVignette(canvas,bounds,density,time,sceneMotion,
                            (fillAlpha*artOpacity*phase.coerceIn(0f,1f)).toInt())
                    } else if(shell) purrArt.drawEars(canvas,bounds,density,fillAlpha)
                }
            }
            if (material.artPrint) {
                val kind = if (shell && bounds.height() < 46f * density) ArtPrintPainter.Kind.CAPSULE
                    else ArtPrintPainter.Kind.CARD
                printArt.draw(canvas, bounds, material, kind, fillAlpha)
            }
            if (material == StudioMaterial.AQUARELLE) {
                aquarelleArt.draw(canvas, bounds, AquarellePainter.Kind.CAPSULE, fillAlpha)
            }
            if (material.gemstone) {
                gemstoneArt.drawSurface(canvas, bounds, material, density, fillAlpha,
                    accent = glow > .7f, phase = phase, cornerRadius = radius)
            }
            if (material == StudioMaterial.FRACTAL) {
                fractalArt.draw(canvas, bounds, density, fillAlpha / 255f * .52f * reveal)
            }
            if (material == StudioMaterial.SAKURA) {
                sakuraArt.draw(canvas,bounds,density,fillAlpha)
                val lightAlpha = (fillAlpha * (.45f + .35f*phase.coerceIn(0f,1f)) * glow.coerceIn(0f,1f)).toInt()
                // Edge light uses the existing glass gradient, with no separate overlay frame clock.
                drawDiagonal(canvas, fill, neonGloss, bounds, radius, lightAlpha)
                if (shell && w >= 40f*density && h >= 16f*density) {
                    val tick = SakuraPetals.interval(sceneMotion)
                    val time = if (tick == 0L) 0L else SystemClock.uptimeMillis()/tick*tick
                    petals.draw(canvas,bounds,density,time,fillAlpha,phase,sceneMotion)
                }
            }
            if (material == StudioMaterial.RAIN) {
                rainArt.drawSurfaceArt(canvas,bounds,density,fillAlpha,glow>.7f)
                val tick=SakuraPetals.interval(sceneMotion)
                val time=if(tick==0L) 0L else SystemClock.uptimeMillis()/tick*tick
                if(shell) rainArt.drawMoving(canvas,bounds,density,time,sceneMotion,fillAlpha)
            }
            if (material == StudioMaterial.MOLTEN) {
                moltenArt.drawStill(canvas, bounds, density, fillAlpha, MoltenPainter.Surface.CAPSULE)
                val tick = SakuraPetals.interval(sceneMotion)
                val time = if (tick == 0L) 0L else SystemClock.uptimeMillis() / tick * tick
                if (shell) {
                    moltenArt.drawMoving(
                        canvas,
                        bounds,
                        density,
                        time,
                        sceneMotion,
                        (fillAlpha * .52f).toInt(),
                        MoltenPainter.Surface.CAPSULE,
                    )
                }
            }
            if (material == StudioMaterial.ABYSS) {
                val tick = SakuraPetals.interval(sceneMotion)
                val time = if (tick == 0L) 0L else SystemClock.uptimeMillis() / tick * tick
                abyssArt.drawSurfacePlankton(canvas, bounds, density, time, sceneMotion, (fillAlpha * .75f).toInt())
                if (shell) abyssArt.drawCard(canvas, bounds, density, time, sceneMotion, (fillAlpha * .65f).toInt())
            }
            if (material == StudioMaterial.WINTER) {
                winterArt.drawSurfaceArt(canvas,bounds,density,fillAlpha,glow > .7f)
                val tick=SakuraPetals.interval(sceneMotion)
                val time=if(tick==0L) 0L else SystemClock.uptimeMillis()/tick*tick
                winterArt.drawSurfaceMotion(canvas,bounds,density,time,sceneMotion,fillAlpha,
                    animateFlakes=shell, lastTouch=-1L)
            }
            canvas.restoreToCount(saved)
        }
        if (drawRim) {
            stroke.strokeWidth = material.strokeDp * density
            if (material.flat) {
                stroke.shader = null
                stroke.color = theme.primary.toInt()
                stroke.alpha = rimAlpha
                val contour = activeContour
                if (contour == null) canvas.drawRoundRect(bounds, radius, radius, stroke)
                else canvas.drawPath(contour, stroke)
            } else {
                if (material == StudioMaterial.AQUARELLE || material == StudioMaterial.PURR || material.artPrint) {
                    stroke.strokeWidth = 2.4f * density
                    drawHorizontal(canvas, stroke, neonRim, bounds, radius, rimAlpha / 3)
                    stroke.strokeWidth = 1.05f * density
                }
                drawHorizontal(canvas, stroke, neonRim, bounds, radius, rimAlpha)
                if (activeContour == null && bounds.height() > 8f*density && bounds.width() > 8f*density) {
                    studioInner.set(bounds)
                    studioInner.inset(1.8f*density,1.8f*density)
                    stroke.strokeWidth = .65f*density
                    stroke.color = theme.ink.toInt()
                    stroke.alpha = (rimAlpha * material.sheen * .30f).toInt()
                    stroke.shader = null
                    canvas.drawRoundRect(studioInner,(radius-1.8f*density).coerceAtLeast(0f),
                        (radius-1.8f*density).coerceAtLeast(0f),stroke)
                }
            }
        }
    }

    private fun drawNeonFill(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        alpha: Int,
        tone: ToneColors,
    ) {
        // Слева бирюзовое свечение, справа фиолетовое: пилюля читается как градиент.
        drawSpot(canvas, fill, neonBodyLeft, bounds, radius, 0.08f, 0.24f, 0.82f, 1.02f, alpha)
        drawSpot(canvas, fill, neonLeftLight.glass, bounds, radius, 0.1f, 0.1f, 0.62f, 0.95f, alpha / 3)
        drawSpot(canvas, fill, neonRightLight.glass, bounds, radius, 0.92f, 0.82f, 0.95f, 1.05f, alpha * 2 / 3)
        when (tone.kind) {
            NeonTone.MINT ->
                drawSpot(canvas, fill, mintGlow, bounds, radius, 0.5f, 0.2f, 0.9f, 1.1f, alpha / 2)
            NeonTone.VIOLET ->
                drawSpot(canvas, fill, violetGlow, bounds, radius, 0.8f, 0.32f, 0.8f, 0.95f, alpha / 2)
            NeonTone.RED ->
                drawSpot(canvas, fill, redGlow, bounds, radius, 0.85f, 0.28f, 0.9f, 0.95f, alpha / 2)
            NeonTone.BLUE -> Unit
        }
        // A thin spectral sheen gives the black glass depth without bitmap blur.
        drawDiagonal(canvas, fill, neonGloss, bounds, radius, alpha / 4)
    }

    /** Неоновая кромка: цвет идёт слева направо, снизу — яркие ядра. */
    private fun drawNeonRim(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        density: Float,
        alpha: Int,
    ) {
        stroke.strokeWidth = 7f * density
        drawSpot(canvas, stroke, neonRightLight.edge, bounds, radius, 0.96f, 1f, 0.6f, 0.8f, alpha / 8)
        stroke.strokeWidth = 3f * density
        drawSpot(canvas, stroke, neonRightLight.edge, bounds, radius, 0.96f, 1f, 0.6f, 0.8f, alpha / 3)
        stroke.strokeWidth = density
        drawHorizontal(canvas, stroke, neonRim, bounds, radius, alpha)
        drawSpot(canvas, stroke, neonLeftLight.edge, bounds, radius, 0.04f, 1f, 0.6f, 0.8f, alpha / 2)
        drawSpot(canvas, stroke, neonRightLight.edge, bounds, radius, 0.97f, 1f, 0.55f, 0.75f, alpha / 2)
    }

    /** Стеклянная кромка: белое свечение снаружи, тонкая линия и внутренний блик. */

    @Suppress("UNUSED_PARAMETER")
    fun drawBadge(
        canvas: Canvas,
        x: Float,
        y: Float,
        size: Float,
        density: Float,
        tone: ToneColors,
        alpha: Int,
        compact: Boolean,
        material: GlassMaterialConfig = GlassMaterialConfig(),
    ) {
        val half = size / 2f
        val radius = if (compact) half else size * 0.31f
        badge.set(x - half, y - half, x + half, y + half)
        if (studio != null) {
            drawStudioSurface(canvas, badge, radius * studio.pillRoundness, density, alpha, 1f, 1f, true, true)
            return
        }
        if (dual != null) drawDiagonal(canvas, fill, if (compact) body else button, badge, radius, alpha)
        else drawVertical(canvas, fill, if (compact) body else button, badge, radius, alpha)
        if (!isGlass) {
            val light = lightFor(tone.kind)
            drawSpot(canvas, fill, light.glass, badge, radius, 0.39f, 0.31f, 0.83f, 0.85f, alpha)
            drawSpot(canvas, fill, neonRightLight.glass, badge, radius, 0.86f, 0.9f, 0.7f, 0.7f, alpha / 2)
        }
        stroke.strokeWidth = if (compact) 0.65f * density else density
        if (dual != null) {
            drawDiagonal(canvas, stroke, neonRim, badge, radius, alpha)
        } else if (isGlass) {
            drawDiagonal(canvas, stroke, glassRim, badge, radius, alpha)
        } else {
            val rim = lightFor(tone.kind).rim
            drawVertical(canvas, stroke, rim, badge, radius, alpha)
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun drawControl(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        density: Float,
        alpha: Int,
        selected: Boolean,
        material: GlassMaterialConfig = GlassMaterialConfig(),
    ) {
        if (studio != null) {
            drawStudioSurface(canvas, bounds, radius, density, alpha, 1f, if (selected) 1f else .35f, true, true,
                control = true)
            return
        }
        if (dual != null) drawDiagonal(canvas, fill, if (selected) activeButton else button, bounds, radius, alpha)
        else drawVertical(canvas, fill, if (selected) activeButton else button, bounds, radius, alpha)
        stroke.strokeWidth = 0.8f * density
        if (dual != null) {
            drawDiagonal(canvas, stroke, neonRim, bounds, radius, alpha)
        } else if (isGlass) {
            drawDiagonal(canvas, stroke, glassRim, bounds, radius, alpha)
        } else {
            drawVertical(canvas, stroke, blueLight().rim, bounds, radius, alpha)
            if (selected) {
                drawSpot(canvas, stroke, neonRightLight.edge, bounds, radius, 0.9f, 1f, 0.82f, 0.9f, alpha)
            }
        }
    }

    fun drawMeter(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        alpha: Int,
    ) {
        if (!bounds.isEmpty) {
            if (isCoral || dual != null) drawHorizontal(canvas, fill, meter, bounds, radius, alpha)
            else drawVertical(canvas, fill, meter, bounds, radius, alpha)
        }
    }

    private fun drawVertical(
        canvas: Canvas,
        paint: Paint,
        shader: Shader,
        rect: RectF,
        radius: Float,
        alpha: Int,
    ) {
        matrix.setScale(1f, rect.height())
        matrix.postTranslate(0f, rect.top)
        drawGradient(canvas, paint, shader, rect, radius, alpha)
    }

    private fun drawHorizontal(
        canvas: Canvas,
        paint: Paint,
        shader: Shader,
        rect: RectF,
        radius: Float,
        alpha: Int,
    ) {
        matrix.setScale(rect.width(), 1f)
        matrix.postTranslate(rect.left, 0f)
        drawGradient(canvas, paint, shader, rect, radius, alpha)
    }

    private fun drawDiagonal(
        canvas: Canvas,
        paint: Paint,
        shader: Shader,
        rect: RectF,
        radius: Float,
        alpha: Int,
    ) {
        matrix.setScale(rect.width(), rect.height())
        matrix.postTranslate(rect.left, rect.top)
        drawGradient(canvas, paint, shader, rect, radius, alpha)
    }

    private fun drawSpot(
        canvas: Canvas,
        paint: Paint,
        shader: Shader,
        rect: RectF,
        radius: Float,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        alpha: Int,
    ) {
        matrix.setScale(rect.width() * width, rect.height() * height)
        matrix.postTranslate(rect.left + rect.width() * x, rect.top + rect.height() * y)
        drawGradient(canvas, paint, shader, rect, radius, alpha)
    }

    private fun drawGradient(
        canvas: Canvas,
        paint: Paint,
        shader: Shader,
        rect: RectF,
        radius: Float,
        alpha: Int,
    ) {
        if (alpha <= 0) return
        shader.setLocalMatrix(matrix)
        paint.alpha = alpha.coerceAtMost(MAX_ALPHA)
        paint.shader = shader
        val contour = activeContour
        if (contour == null) canvas.drawRoundRect(rect, radius, radius, paint)
        else canvas.drawPath(contour, paint)
        paint.shader = null
    }

    private fun blueLight(): Light = blue

    private fun lightFor(tone: NeonTone): Light = when (tone) {
        NeonTone.BLUE -> blue
        NeonTone.MINT -> mint
        NeonTone.VIOLET -> violet
        NeonTone.RED -> red
    }

    private val blue = Light(colors(NeonTone.BLUE))
    private val mint = Light(colors(NeonTone.MINT))
    private val violet = Light(colors(NeonTone.VIOLET))
    private val red = Light(colors(NeonTone.RED))

    private class Light(colors: ToneColors) {
        val rim: Shader = vertical(colors.bright.withAlpha(150), colors.core.withAlpha(46), colors.core.withAlpha(219))
        val glass: Shader = spot(colors.core.withAlpha(142), colors.core.withAlpha(58))
        val edge: Shader = spot(colors.light, colors.bright.withAlpha(157))
    }

    private companion object {
        val VioletColors = ToneColors(NeonTone.BLUE, 0xFFEDE0FF.toInt(), 0xFF9B6BFF.toInt(), 0xFF5A2BFF.toInt())
        val MintColors = ToneColors(NeonTone.MINT, 0xFFC9FFEF.toInt(), 0xFF55EFCF.toInt(), 0xFF00ADA9.toInt())
        val RedColors = ToneColors(NeonTone.RED, 0xFFFFE0E9.toInt(), 0xFFFF7097.toInt(), 0xFFCE2358.toInt())
        const val MIN_OPACITY = 0.2f
        const val MAX_ALPHA = 255

        const val NEON_TOP = 0xFF06101F.toInt()
        const val NEON_MIDDLE = 0xFF04060E.toInt()
        const val NEON_BOTTOM = 0xFF120A2B.toInt()
        const val NEON_BUTTON_TOP = 0xFF103A61.toInt()
        const val NEON_BUTTON_MIDDLE = 0xFF07172D.toInt()
        const val NEON_BUTTON_BOTTOM = 0xFF1B0F3E.toInt()
        const val NEON_ACTIVE_TOP = 0xFF1969BF.toInt()
        const val NEON_ACTIVE_MIDDLE = 0xFF08447C.toInt()
        const val NEON_ACTIVE_BOTTOM = 0xFF5B2FB0.toInt()
        const val NEON_METER_TOP = 0xFFB6EDFF.toInt()
        const val NEON_METER_MIDDLE = 0xFF49BCFF.toInt()
        const val NEON_METER_BOTTOM = 0xFF1778FF.toInt()
        const val NEON_RIM_START = 0xFF32E4FF.toInt()
        const val NEON_RIM_MIDDLE = 0xFF5A6BFF.toInt()
        const val NEON_RIM_END = 0xFFA85CFF.toInt()

        const val GLASS_TOP = 0xFF414B50.toInt()
        const val GLASS_MIDDLE = 0xFF252C32.toInt()
        const val GLASS_BOTTOM = 0xFF303F40.toInt()
        const val GLASS_BUTTON_TOP = 0xFF445157.toInt()
        const val GLASS_BUTTON_MIDDLE = 0xFF2B3238.toInt()
        const val GLASS_BUTTON_BOTTOM = 0xFF333F42.toInt()
        const val GLASS_ACTIVE_TOP = 0xFF769B97.toInt()
        const val GLASS_ACTIVE_MIDDLE = 0xFF4F6E6B.toInt()
        const val GLASS_ACTIVE_BOTTOM = 0xFF3D5555.toInt()
        const val GLASS_METER_TOP = 0xFFE8F3F0.toInt()
        const val GLASS_METER_MIDDLE = 0xFFB7D9D4.toInt()
        const val GLASS_METER_BOTTOM = 0xFF769B97.toInt()
        const val GLASS_RIM_LIGHT = 0xFFB7D9D4.toInt()
        const val GLASS_RIM_MIDDLE = 0xFF63747B.toInt()
        const val GLASS_RIM_DEEP = 0xFF9AA7AD.toInt()
    }
}

@Suppress("MagicNumber") // Стопы вертикальной заливки и радиального градиента.
private fun vertical(top: Int, middle: Int, bottom: Int): LinearGradient =
    LinearGradient(
        0f, 0f, 0f, 1f, intArrayOf(top, middle, bottom), floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP,
    )

@Suppress("MagicNumber") // Горизонтальный градиент кольца: слева бирюза, справа фиолет.
private fun spectrum(colors: List<Long>): LinearGradient =
    LinearGradient(0f, 0f, 1f, 0f, colors.map { it.toInt() }.toIntArray(), null, Shader.TileMode.CLAMP)

private fun horizontal(start: Int, middle: Int, end: Int): LinearGradient =
    LinearGradient(
        0f, 0f, 1f, 0f, intArrayOf(start, middle, end), floatArrayOf(0f, MIDDLE_STOP, 1f),
        Shader.TileMode.CLAMP,
    )

@Suppress("MagicNumber") // Диагональный блик стеклянной кромки.
private fun diagonal(start: Int, middle: Int, end: Int): LinearGradient =
    LinearGradient(
        0f, 0f, 1f, 1f, intArrayOf(start, middle, end), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
    )

@Suppress("MagicNumber")
private fun spot(center: Int, middle: Int): RadialGradient =
    RadialGradient(
        0f, 0f, 1f, intArrayOf(center, middle, Color.TRANSPARENT), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
    )

private const val RGB_MASK = 0x00FFFFFF
private const val ALPHA_SHIFT = 24

private fun Int.withAlpha(alpha: Int): Int = (this and RGB_MASK) or (alpha shl ALPHA_SHIFT)

/** Средняя точка градиента — ровно половина дуги. */
private const val MIDDLE_STOP = 0.5f
