package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.sin

enum class IslandGlyph {
    DOT, BELL, VOLUME, WIFI, MUSIC, EQUALIZER, PLAY, PAUSE, PREVIOUS, NEXT, MESSAGE,
    BOLT, BLUETOOTH, PLANE, MOON, ALARM, CAMERA, HEADPHONES,
    CHECK, HOTSPOT, SHIELD, USB, TORCH, SUN, LOCATION, TRASH,
    UPLOAD, DOWNLOAD,
    NFC, NFC_OFF, LOCATION_OFF, MOBILE_DATA, MOBILE_DATA_OFF, RESET, LAP, STOP, CANCEL,
    NOISE_OFF, NOISE_LOW, NOISE_MEDIUM, NOISE_HIGH, NOISE_SMART, TRANSPARENCY,
}

/** Силуэты нарисованы здесь: никаких внешних иконок или битмапов в кадровом цикле. */
internal class IslandGlyphPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val speaker = Path().apply {
        moveTo(3f, 10f)
        lineTo(7f, 10f)
        lineTo(12f, 5.5f)
        lineTo(12f, 18.5f)
        lineTo(7f, 14f)
        lineTo(3f, 14f)
        close()
    }
    private val wifi = Path().apply {
        moveTo(3f, 8f)
        quadTo(12f, 0f, 21f, 8f)
        moveTo(6f, 12f)
        quadTo(12f, 6.5f, 18f, 12f)
        moveTo(9f, 16f)
        quadTo(12f, 13f, 15f, 16f)
    }
    private val music = Path().apply {
        moveTo(10f, 17f)
        lineTo(10f, 6f)
        lineTo(19f, 4f)
        lineTo(19f, 15f)
        moveTo(10f, 10f)
        lineTo(19f, 8f)
    }
    private val play = Path().apply {
        moveTo(8f, 4.8f)
        lineTo(19.5f, 12f)
        lineTo(8f, 19.2f)
        close()
    }
    private val previous = Path().apply {
        moveTo(18f, 5f)
        lineTo(8.5f, 12f)
        lineTo(18f, 19f)
        close()
    }
    private val next = Path().apply {
        moveTo(6f, 5f)
        lineTo(15.5f, 12f)
        lineTo(6f, 19f)
        close()
    }
    private val bolt = Path().apply {
        moveTo(13.4f, 2.6f)
        lineTo(5.4f, 13.4f)
        lineTo(10.8f, 13.4f)
        lineTo(9.6f, 21.4f)
        lineTo(18.6f, 9.8f)
        lineTo(12.6f, 9.8f)
        close()
    }
    private val bluetooth = Path().apply {
        moveTo(12f, 3f)
        lineTo(12f, 21f)
        moveTo(12f, 3f)
        lineTo(18f, 7.5f)
        lineTo(6f, 16.5f)
        moveTo(12f, 21f)
        lineTo(18f, 16.5f)
        lineTo(6f, 7.5f)
    }
    private val headphones = Path().apply {
        moveTo(4f, 14f)
        lineTo(4f, 11f)
        cubicTo(4f, 0.5f, 20f, 0.5f, 20f, 11f)
        lineTo(20f, 14f)
        addRoundRect(3f, 12f, 8f, 20f, 2f, 2f, Path.Direction.CW)
        addRoundRect(16f, 12f, 21f, 20f, 2f, 2f, Path.Direction.CW)
    }
    private val plane = Path().apply {
        moveTo(3f, 11f)
        lineTo(21f, 4f)
        lineTo(14f, 21f)
        lineTo(11.2f, 13.2f)
        close()
    }
    @Suppress("MagicNumber") // Геометрия полумесяца в том же поле 24×24.
    private val moon = Path().apply {
        val disc = Path().apply { addCircle(11f, 12f, 7.4f, Path.Direction.CW) }
        val bite = Path().apply { addCircle(15.6f, 9.2f, 6.6f, Path.Direction.CW) }
        op(disc, bite, Path.Op.DIFFERENCE)
    }
    private val alarm = Path().apply {
        addCircle(12f, 13f, 7f, Path.Direction.CW)
        moveTo(12f, 13f)
        lineTo(12f, 9f)
        moveTo(12f, 13f)
        lineTo(15.2f, 14.6f)
    }
    private val camera = Path().apply {
        moveTo(3.2f, 8.4f)
        lineTo(7.6f, 8.4f)
        lineTo(9.4f, 5.6f)
        lineTo(14.6f, 5.6f)
        lineTo(16.4f, 8.4f)
        lineTo(20.8f, 8.4f)
        lineTo(20.8f, 19.2f)
        lineTo(3.2f, 19.2f)
        close()
    }
    private val message = Path().apply {
        moveTo(4f, 5f)
        lineTo(20f, 5f)
        quadTo(22f, 5f, 22f, 7f)
        lineTo(22f, 16f)
        quadTo(22f, 18f, 20f, 18f)
        lineTo(10f, 18f)
        lineTo(5f, 22f)
        lineTo(5f, 18f)
        quadTo(2f, 18f, 2f, 16f)
        lineTo(2f, 7f)
        quadTo(2f, 5f, 4f, 5f)
        close()
        moveTo(6f, 10f)
        lineTo(18f, 10f)
        moveTo(6f, 13.5f)
        lineTo(15f, 13.5f)
    }
    private val bell = Path().apply {
        moveTo(5.4f, 16.6f)
        lineTo(6.8f, 14.2f)
        lineTo(6.8f, 10.2f)
        quadTo(6.8f, 5.4f, 12f, 5.4f)
        quadTo(17.2f, 5.4f, 17.2f, 10.2f)
        lineTo(17.2f, 14.2f)
        lineTo(18.6f, 16.6f)
        close()
        moveTo(10.2f, 18.6f)
        quadTo(12f, 20.8f, 13.8f, 18.6f)
    }
    private val neonPaths by lazy(LazyThreadSafetyMode.NONE) { NeonGlyphPaths() }

    // Один независимый вариант на каждый векторный значок: длинный список фигур, а не ветвление логики.
    @Suppress("LongMethod", "MagicNumber", "CyclomaticComplexMethod")
    fun draw(
        canvas: Canvas,
        glyph: IslandGlyph,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        alpha: Int,
        phase: Float = 0f,
    ) {
        val saved = canvas.save()
        canvas.translate(x - size / 2f, y - size / 2f)
        canvas.scale(size / VIEWBOX, size / VIEWBOX)
        paint.color = color
        paint.alpha = alpha
        paint.style = Paint.Style.STROKE
        when (glyph) {
            IslandGlyph.VOLUME -> {
                canvas.drawPath(speaker, paint)
                canvas.drawArc(8f, 7f, 17f, 17f, -62f, 124f, false, paint)
                canvas.drawArc(6f, 3f, 22f, 21f, -58f, 116f, false, paint)
            }
            IslandGlyph.WIFI -> {
                canvas.drawPath(wifi, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(12f, 19.5f, 1.25f, paint)
            }
            IslandGlyph.MUSIC -> {
                canvas.drawPath(music, paint)
                paint.style = Paint.Style.FILL
                canvas.drawOval(4f, 15f, 11f, 20f, paint)
                canvas.drawOval(13f, 13f, 20f, 18f, paint)
            }
            IslandGlyph.EQUALIZER -> drawEqualizer(canvas, phase)
            IslandGlyph.PLAY, IslandGlyph.PAUSE, IslandGlyph.PREVIOUS, IslandGlyph.NEXT -> drawTransport(canvas, glyph)
            IslandGlyph.BOLT -> {
                paint.style = Paint.Style.FILL
                canvas.drawPath(bolt, paint)
            }
            IslandGlyph.BLUETOOTH -> canvas.drawPath(bluetooth, paint)
            IslandGlyph.HEADPHONES -> canvas.drawPath(headphones, paint)
            IslandGlyph.PLANE -> canvas.drawPath(plane, paint)
            IslandGlyph.MOON -> {
                paint.style = Paint.Style.FILL
                canvas.drawPath(moon, paint)
            }
            IslandGlyph.ALARM -> canvas.drawPath(alarm, paint)
            IslandGlyph.CAMERA -> {
                canvas.drawPath(camera, paint)
                canvas.drawCircle(12f, 13.4f, 3.1f, paint)
            }
            IslandGlyph.NFC, IslandGlyph.NFC_OFF, IslandGlyph.LOCATION_OFF,
            IslandGlyph.MOBILE_DATA, IslandGlyph.MOBILE_DATA_OFF,
            IslandGlyph.RESET, IslandGlyph.LAP, IslandGlyph.STOP, IslandGlyph.CANCEL,
            -> drawSystemGlyph(canvas, glyph)
            IslandGlyph.BELL -> canvas.drawPath(bell, paint)
            IslandGlyph.MESSAGE -> canvas.drawPath(message, paint)
            IslandGlyph.UPLOAD, IslandGlyph.DOWNLOAD -> drawTransfer(canvas, phase, alpha, glyph == IslandGlyph.UPLOAD)
            IslandGlyph.NOISE_OFF, IslandGlyph.NOISE_LOW, IslandGlyph.NOISE_MEDIUM, IslandGlyph.NOISE_HIGH,
            IslandGlyph.NOISE_SMART, IslandGlyph.TRANSPARENCY,
            -> drawNoise(canvas, glyph)
            IslandGlyph.DOT -> {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(12f, 12f, 5.5f, paint)
            }
            IslandGlyph.CHECK, IslandGlyph.HOTSPOT, IslandGlyph.SHIELD, IslandGlyph.USB,
            IslandGlyph.TORCH, IslandGlyph.SUN, IslandGlyph.LOCATION, IslandGlyph.TRASH,
            -> neonPaths.draw(canvas, glyph, paint)
        }
        canvas.restoreToCount(saved)
    }

    @Suppress("MagicNumber", "CyclomaticComplexMethod")
    private fun drawSystemGlyph(canvas: Canvas, glyph: IslandGlyph) {
        when (glyph) {
            IslandGlyph.NFC, IslandGlyph.NFC_OFF -> {
                canvas.drawRoundRect(3f, 3f, 21f, 21f, 4f, 4f, paint)
                canvas.drawLine(8f, 17f, 8f, 7f, paint)
                canvas.drawLine(8f, 7f, 16f, 17f, paint)
                canvas.drawLine(16f, 17f, 16f, 7f, paint)
            }
            IslandGlyph.LOCATION_OFF -> neonPaths.draw(canvas, IslandGlyph.LOCATION, paint)
            IslandGlyph.MOBILE_DATA, IslandGlyph.MOBILE_DATA_OFF -> {
                canvas.drawLine(8f, 19f, 8f, 5f, paint)
                canvas.drawLine(4f, 9f, 8f, 5f, paint)
                canvas.drawLine(8f, 5f, 12f, 9f, paint)
                canvas.drawLine(16f, 5f, 16f, 19f, paint)
                canvas.drawLine(12f, 15f, 16f, 19f, paint)
                canvas.drawLine(16f, 19f, 20f, 15f, paint)
            }
            IslandGlyph.RESET -> {
                canvas.drawArc(5f, 5f, 19f, 19f, -115f, 305f, false, paint)
                canvas.drawLine(5f, 4f, 5f, 10f, paint)
                canvas.drawLine(5f, 10f, 11f, 10f, paint)
            }
            IslandGlyph.LAP -> {
                canvas.drawLine(5f, 3f, 5f, 21f, paint)
                canvas.drawLine(5f, 4f, 19f, 4f, paint)
                canvas.drawLine(19f, 4f, 15f, 9f, paint)
                canvas.drawLine(15f, 9f, 19f, 14f, paint)
                canvas.drawLine(19f, 14f, 5f, 14f, paint)
            }
            IslandGlyph.STOP -> canvas.drawRoundRect(6f, 6f, 18f, 18f, 2f, 2f, paint)
            IslandGlyph.CANCEL -> {
                canvas.drawLine(6f, 6f, 18f, 18f, paint)
                canvas.drawLine(18f, 6f, 6f, 18f, paint)
            }
            else -> Unit
        }
        if (glyph == IslandGlyph.NFC_OFF || glyph == IslandGlyph.LOCATION_OFF || glyph == IslandGlyph.MOBILE_DATA_OFF) {
            paint.style = Paint.Style.STROKE
            canvas.drawLine(3f, 3f, 21f, 21f, paint)
        }
    }

    @Suppress("MagicNumber") // Векторные значки режимов наушников (24×24).
    private fun drawNoise(canvas: Canvas, glyph: IslandGlyph) {
        if (glyph == IslandGlyph.TRANSPARENCY) {
            for (index in 0..4) {
                val half = 8f - kotlin.math.abs(2 - index) * 2.5f
                val x = 4f + index * 4f
                canvas.drawLine(x, 12f - half, x, 12f + half, paint)
            }
            return
        }
        if (glyph == IslandGlyph.NOISE_OFF) {
            canvas.drawCircle(12f, 12f, 8f, paint)
            canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, paint)
            return
        }
        val count = when (glyph) {
            IslandGlyph.NOISE_LOW -> 1
            IslandGlyph.NOISE_MEDIUM -> 2
            else -> 3
        }
        repeat(count) { index -> canvas.drawCircle(12f, 12f, 2.6f + index * 2.6f, paint) }
        if (glyph == IslandGlyph.NOISE_SMART) {
            canvas.drawLine(18.5f, 2f, 18.5f, 7f, paint)
            canvas.drawLine(16f, 4.5f, 21f, 4.5f, paint)
        }
    }

    /** Стрелка мягко перемещается к лотку при приёме и от него при отправке. */
    @Suppress("MagicNumber") // Геометрия стрелки и лотка в поле 24×24.
    private fun drawTransfer(canvas: Canvas, phase: Float, alpha: Int, upload: Boolean) {
        canvas.drawLine(5f, 20f, 19f, 20f, paint)
        val offset = (phase * 3f) * if (upload) -1f else 1f
        val head = (if (upload) 6f else 14f) + offset
        val tail = (if (upload) 15f else 5f) + offset
        val wing = head + if (upload) 3.5f else -3.5f
        paint.alpha = (alpha * (0.65f + 0.35f * sin(phase * PI).toFloat())).toInt()
        canvas.drawLine(12f, tail, 12f, head, paint)
        canvas.drawLine(8.5f, wing, 12f, head, paint)
        canvas.drawLine(12f, head, 15.5f, wing, paint)
    }

    /** Кнопки управления музыкой: треугольники и пауза в том же поле 24×24. */
    @Suppress("MagicNumber")
    private fun drawTransport(
        canvas: Canvas,
        glyph: IslandGlyph,
    ) {
        paint.style = Paint.Style.FILL
        when (glyph) {
            IslandGlyph.PLAY -> canvas.drawPath(play, paint)
            IslandGlyph.PAUSE -> {
                canvas.drawRoundRect(8f, 5f, 10.8f, 19f, 1.2f, 1.2f, paint)
                canvas.drawRoundRect(13.2f, 5f, 16f, 19f, 1.2f, 1.2f, paint)
            }
            IslandGlyph.PREVIOUS -> {
                canvas.drawPath(previous, paint)
                canvas.drawRoundRect(5.6f, 5f, 7.8f, 19f, 1.1f, 1.1f, paint)
            }
            IslandGlyph.NEXT -> {
                canvas.drawPath(next, paint)
                canvas.drawRoundRect(16.2f, 5f, 18.4f, 19f, 1.1f, 1.1f, paint)
            }
            else -> Unit
        }
    }

    /** Эквалайзер играющей музыки: три полосы дышат вразнобой, но без скачков. */
    @Suppress("MagicNumber")
    private fun drawEqualizer(
        canvas: Canvas,
        phase: Float,
    ) {
        paint.style = Paint.Style.FILL
        val barWidth = 4.2f
        val gap = 3.2f
        val total = BARS * barWidth + (BARS - 1) * gap
        var left = 12f - total / 2f
        val cycle = phase.toDouble() * 2.0 * PI
        repeat(BARS) { index ->
            val wave = (sin(cycle + index * BAR_OFFSET) + 1.0) / 2.0
            val height = (MIN_BAR + (1.0 - MIN_BAR) * wave).toFloat() * FULL_BAR
            canvas.drawRoundRect(left, 12f - height / 2f, left + barWidth, 12f + height / 2f, 1.6f, 1.6f, paint)
            left += barWidth + gap
        }
    }

    private companion object {
        const val VIEWBOX = 24f
        const val BARS = 3
        const val BAR_OFFSET = 2.1
        const val MIN_BAR = 0.42
        const val FULL_BAR = 19f
    }
}
