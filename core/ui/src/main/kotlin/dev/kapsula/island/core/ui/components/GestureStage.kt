// Сцена превью: hex-цвета и доли — токены дизайна.
@file:Suppress("MagicNumber")

package dev.kapsula.island.core.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.GestureType

/** Пульс сцены: у двойного касания два толчка, у долгого — плато. */
internal fun gesturePulse(gesture: GestureType, t: Float): Float = when (gesture) {
    GestureType.DOUBLE_TAP -> maxOf(
        0f,
        1f - kotlin.math.abs(t - 0.32f) * 10f,
        1f - kotlin.math.abs(t - 0.58f) * 10f,
    )
    GestureType.TRIPLE_TAP -> maxOf(
        0f,
        1f - kotlin.math.abs(t - 0.22f) * 12f,
        1f - kotlin.math.abs(t - 0.45f) * 12f,
        1f - kotlin.math.abs(t - 0.68f) * 12f,
    )
    GestureType.LONG_PRESS -> if (t in 0.25f..0.75f) 1f else 0f
    else -> (1f - kotlin.math.abs(t - 0.48f) * 3f).coerceAtLeast(0f)
}

/** Resolve once in composition; every painted element follows the active palette. */
internal data class GestureStageColors(
    val body: List<Color>,
    val rim: List<Color>,
    val ink: Color,
    val accent: Color,
    val muted: Color,
)

internal fun DrawScope.drawStagePill(origin: Offset, w: Float, h: Float, colors: GestureStageColors) {
    val end = origin + Offset(w, h)
    drawRoundRect(Brush.linearGradient(colors.body, origin, end), origin, Size(w, h), CornerRadius(h / 2f))
    drawRoundRect(
        Brush.linearGradient(colors.rim, origin, end), origin, Size(w, h), CornerRadius(h / 2f),
        style = Stroke(1.dp.toPx()),
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
            startY = origin.y, endY = origin.y + h * 0.65f),
        origin, Size(w, h), CornerRadius(h / 2f),
    )
}

/** Значок внутри капсулы: объектив камеры и дышащий эквалайзер. */
internal fun DrawScope.drawStageGlyph(center: Offset, w: Float, h: Float, t: Float, colors: GestureStageColors) {
    drawCircle(Color(0xFF080A0D), h * 0.31f, center)
    val note = Offset(center.x - w * 0.34f, center.y)
    drawCircle(colors.ink, 3.dp.toPx(), note + Offset(0f, 4.dp.toPx()))
    drawLine(
        colors.ink, note + Offset(2.dp.toPx(), 4.dp.toPx()),
        note + Offset(2.dp.toPx(), -6.dp.toPx()), 2.dp.toPx(),
    )
    drawLine(
        colors.ink, note + Offset(2.dp.toPx(), -6.dp.toPx()),
        note + Offset(7.dp.toPx(), -3.dp.toPx()), 2.dp.toPx(),
    )
    for (i in 0..3) {
        val x = center.x + w * 0.23f + i * 4.dp.toPx()
        val bar = (4f + 5f * kotlin.math.abs(kotlin.math.sin(t * 7f + i))).dp.toPx()
        drawLine(
            colors.ink, Offset(x, center.y - bar / 2), Offset(x, center.y + bar / 2), 2.dp.toPx(),
        )
    }
}

/** Палец: сдвиг по жесту, ореол и точка касания. */
internal fun DrawScope.drawStageTouch(
    center: Offset,
    w: Float,
    t: Float,
    touch: Float,
    pulse: Float,
    gesture: GestureType,
    colors: GestureStageColors,
) {
    val delta = when (gesture) {
        GestureType.SWIPE_LEFT -> Offset((0.5f - touch) * w * 0.76f, 0f)
        GestureType.SWIPE_RIGHT -> Offset((touch - 0.5f) * w * 0.76f, 0f)
        GestureType.SWIPE_DOWN -> Offset(0f, touch * 30.dp.toPx())
        else -> Offset(0f, 0f)
    }
    val marker = center + delta
    val alpha = (1f - kotlin.math.abs(t - 0.48f) * 1.65f).coerceIn(0f, 1f)
    drawCircle(colors.accent.copy(alpha = alpha * 0.25f), (9f + pulse * 7f).dp.toPx(), marker)
    drawCircle(
        colors.accent.copy(alpha = alpha), 5.dp.toPx(), marker, style = Stroke(2.dp.toPx()),
    )
    drawLine(
        colors.accent.copy(alpha = alpha), marker + Offset(0f, 5.dp.toPx()),
        marker + Offset(0f, 15.dp.toPx()), 2.dp.toPx(),
    )
}

