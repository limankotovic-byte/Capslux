package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import dev.kapsula.island.core.model.HaloCoordinatedTransition
import dev.kapsula.island.core.model.HaloTransitionMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Small, bounded visual handoff drawn behind the real capsule. No timer, bitmap or layer. */
@Suppress("MagicNumber")
class HaloTransitionPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(canvas: Canvas, v: HaloVisual, mode: HaloCoordinatedTransition,
             coverage: Float, targetX: Float, targetY: Float) {
        val alpha = HaloTransitionMath.envelope(coverage) * v.arcAlpha
        if (alpha <= 0.001f || v.radiusPx <= 0f) return
        val t = HaloTransitionMath.fraction(coverage)
        when (mode) {
            HaloCoordinatedTransition.RIPPLE -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = (v.thicknessPx * (1f - t * 0.65f)).coerceAtLeast(0.5f)
                for (i in 0..1) {
                    val spread = t * v.radiusPx * (0.35f + i * 0.3f)
                    paint.color = if (i == 0) v.primaryColor else v.secondaryColor
                    paint.alpha = (alpha * (if (i == 0) 130f else 65f)).toInt().coerceIn(0, 255)
                    canvas.drawCircle(v.centerX, v.centerY, v.radiusPx + spread, paint)
                }
            }
            HaloCoordinatedTransition.PARTICLES -> {
                paint.style = Paint.Style.FILL
                val count = 12
                for (i in 0 until count) {
                    val angle = -PI / 2 + (2 * PI * i / count) * if (v.clockwise) 1 else -1
                    val fromX = v.centerX + cos(angle).toFloat() * v.radiusPx
                    val fromY = v.centerY + sin(angle).toFloat() * v.radiusPx
                    val travel = HaloTransitionMath.particleTravel(coverage, i, count)
                    val x = fromX + (targetX - fromX) * travel
                    val y = fromY + (targetY - fromY) * travel
                    paint.color = blend(v.primaryColor, v.secondaryColor, i.toFloat() / (count - 1))
                    paint.alpha = (alpha * 210f).toInt().coerceIn(0, 255)
                    canvas.drawCircle(x, y, (v.thicknessPx * (0.65f - 0.3f * travel)).coerceAtLeast(0.7f), paint)
                }
            }
            else -> Unit
        }
    }
}
