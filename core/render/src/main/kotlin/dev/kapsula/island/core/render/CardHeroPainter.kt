package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.sin

/** Expanded-only artwork, in normalized coordinates. Real values, never fabricated device state. */
@Suppress("MagicNumber", "TooManyFunctions", "LongMethod")
internal class CardHeroPainter {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()
    private val path = Path()
    private val toggleGlyph = IslandGlyphPainter()
    private val green = LinearGradient(0f, 20f, 0f, 84f,
        intArrayOf(0xFF8AFFC2.toInt(), 0xFF16D982.toInt(), 0xFF086B45.toInt()), null, Shader.TileMode.CLAMP)
    private val shell = LinearGradient(0f, 12f, 0f, 92f,
        intArrayOf(0xFFA7E3EA.toInt(), 0xFF354B60.toInt(), 0xFF0A171D.toInt(), 0xFF668D9C.toInt()),
        null, Shader.TileMode.CLAMP)

    private val chargeSweep = LinearGradient(-36f, 0f, 36f, 0f,
        intArrayOf(Color.TRANSPARENT, 0xB5D5FFEA.toInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)

    fun drawBatteryFrame(
        canvas: Canvas, bounds: RectF, radius: Float, density: Float, reveal: Float, contour: Path? = null,
    ) {
        val alpha = (reveal.coerceIn(0f, 1f) * 255f).toInt()
        color(0xFF073B29.toInt(), alpha / 3)
        if (contour != null) canvas.drawPath(contour, p) else canvas.drawRoundRect(bounds, radius, radius, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.4f * density
        color(0xFF20E79C.toInt(), alpha / 5)
        if (contour != null) canvas.drawPath(contour, p) else canvas.drawRoundRect(bounds, radius, radius, p)
        p.strokeWidth = 0.9f * density
        color(0xFF74F9C7.toInt(), alpha * 3 / 4)
        if (contour != null) canvas.drawPath(contour, p) else canvas.drawRoundRect(bounds, radius, radius, p)
        p.style = Paint.Style.FILL
    }

    fun draw(
        canvas: Canvas,
        bounds: RectF?,
        content: IslandContent,
        style: IslandRenderStyle,
        alpha: Int,
        phase: Float,
    ) {
        if (bounds == null || bounds.isEmpty || alpha <= 0) return
        val height = 112f
        val scale = minOf(bounds.width() / 300f, bounds.height() / height)
        if (scale <= 0f) return
        val saved = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.centerX() - 150f * scale, bounds.centerY() - height * scale / 2f)
        canvas.scale(scale, scale)
        if (isSystemToggle(content)) {
            drawToggle(canvas, content, style, alpha)
        } else {
            val level = (content.chargeLevel ?: content.progress)?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
                ?: content.value.trim().removeSuffix("%").trim().toFloatOrNull()?.div(100f)?.coerceIn(0f, 1f)
            val charging = content.chargingVisual ?: (content.kind?.id == "charging_started")
            drawCharge(canvas, level, charging, style, alpha, phase)
        }
        canvas.restoreToCount(saved)
    }

    /** Layered contactless waves, GPS target or data arrows inside a themed status medallion. */
    private fun drawToggle(canvas: Canvas, content: IslandContent, style: IslandRenderStyle, alpha: Int) {
        val on = content.active == true
        val tone = style.toneColors(NeonTone.VIOLET)
        val accent = tone.bright
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(150f, 55f, 100f,
            intArrayOf(accent, style.surfaceColor or 0xFF000000.toInt(), Color.TRANSPARENT),
            floatArrayOf(0f, 0.46f, 1f), Shader.TileMode.CLAMP)
        p.alpha = alpha / if (on) 2 else 5
        canvas.drawOval(36f, 0f, 264f, 110f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f
        repeat(3) { i ->
            val radius = 36f + i * 12f
            color(accent, alpha / (3 + i * 2))
            canvas.drawArc(150f-radius, 56f-radius, 150f+radius, 56f+radius, 195f, 150f, false, p)
            canvas.drawArc(150f-radius, 56f-radius, 150f+radius, 56f+radius, 15f, 150f, false, p)
        }
        p.style = Paint.Style.FILL
        color(style.surfaceColor or 0xFF000000.toInt(), alpha)
        canvas.drawCircle(150f, 56f, 35f, p)
        p.style = Paint.Style.STROKE
        color(accent, alpha)
        p.strokeWidth = 2f
        canvas.drawCircle(150f, 56f, 35f, p)
        p.style = Paint.Style.FILL
        toggleGlyph.draw(canvas, content.glyph, 150f, 56f, 46f, tone.light, alpha)
        color(accent, alpha)
        canvas.drawCircle(224f, 56f, 5f, p)
    }

    private fun drawCharge(
        canvas: Canvas,
        level: Float?,
        charging: Boolean,
        style: IslandRenderStyle,
        alpha: Int,
        phase: Float,
    ) {
        val accent = style.toneColors(NeonTone.MINT).bright
        val wave = if (charging) (sin(phase * 6.283185f) + 1f) * 0.5f else 0f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 7f
        color(accent, if (charging) (alpha * (0.08f + 0.13f * wave)).toInt() else alpha / 12)
        canvas.drawRoundRect(32f, 12f, 256f, 94f, 23f, 23f, p)
        p.style = Paint.Style.FILL
        p.shader = shell
        p.alpha = alpha
        canvas.drawRoundRect(34f, 14f, 254f, 92f, 22f, 22f, p)
        canvas.drawRoundRect(254f, 35f, 266f, 71f, 5f, 5f, p)
        p.shader = null
        color(0xFF071B1C.toInt(), alpha)
        canvas.drawRoundRect(40f, 20f, 248f, 86f, 16f, 16f, p)
        // The moving light is clipped to the real charge level; never simulate extra percent.
        if (level != null && level > 0f) {
            val end = 40f + 208f * level
            val saved = canvas.save()
            path.reset()
            rect.set(40f, 20f, 248f, 86f)
            path.addRoundRect(rect, 16f, 16f, Path.Direction.CW)
            canvas.clipPath(path)
            canvas.clipRect(40f, 20f, end, 86f)
            p.shader = green
            p.alpha = alpha
            canvas.drawRect(40f, 20f, end, 86f, p)
            p.shader = null
            color(0xFFE1FFF0.toInt(), alpha / 5)
            canvas.drawRoundRect(43f, 22f, end.coerceAtLeast(43f), 31f, 5f, 5f, p)
            if (charging) {
                val sweep = canvas.save()
                canvas.translate(40f + (end - 40f + 72f) * phase - 36f, 0f)
                p.shader = chargeSweep
                p.alpha = alpha
                canvas.drawRect(-36f, 20f, 36f, 86f, p)
                p.shader = null
                canvas.restoreToCount(sweep)
                color(0xFFE1FFF0.toInt(), (alpha * (0.4f + 0.35f * wave)).toInt())
                canvas.drawRect(end - 1.6f, 23f, end, 83f, p)
            }
            canvas.restoreToCount(saved)
        }
        if (charging) {
            color(0xFFE5FFF2.toInt(), alpha)
            path.reset()
            path.moveTo(152f, 27f)
            path.lineTo(133f, 54f)
            path.lineTo(146f, 54f)
            path.lineTo(139f, 77f)
            path.lineTo(168f, 45f)
            path.lineTo(153f, 45f)
            path.close()
            canvas.drawPath(path, p)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.3f
        color(accent, alpha * 3 / 4)
        canvas.drawRoundRect(34f, 14f, 254f, 92f, 22f, 22f, p)
        p.style = Paint.Style.FILL
        color(0xFFE5FFF2.toInt(), alpha / 3)
        canvas.drawRoundRect(48f, 15f, 241f, 17f, 1f, 1f, p)
    }

    private fun color(value: Int, alpha: Int) {
        p.shader = null
        p.color = value
        p.alpha = alpha.coerceIn(0, 255)
    }

    companion object {
        fun supports(content: IslandContent): Boolean =
            isBattery(content) || isSystemToggle(content)

        fun isSystemToggle(content: IslandContent): Boolean = when (content.kind?.id) {
            "nfc_enabled", "nfc_disabled", "location_enabled", "location_disabled",
            "mobile_data_enabled", "mobile_data_disabled", "camera_active", "camera_inactive" -> true
            else -> false
        }

        fun isBattery(content: IslandContent): Boolean = when (content.kind?.id) {
            "charging_started", "charging_stopped", "battery_full", "battery_low" -> true
            else -> false
        }
    }
}
