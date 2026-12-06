package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.kapsula.island.core.model.CinematicMotion
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.MotionStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Camera-origin masks and short-lived decoration. No bitmap snapshots, fullscreen shaders,
 * random particles, or independent animation clocks. The same progress runs in reverse.
 */
@Suppress("MagicNumber", "TooManyFunctions", "LargeClass")
internal class CinematicCardPainter {
    val mask = Path()
    private val accents = Path()
    private val lensRing = Path()
    private val phoenixAsh = PhoenixAshPainter()
    private val bounds = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val left = FloatArray(25)
    private val right = FloatArray(25)
    private val ys = FloatArray(25)
    private var x = 0f
    private var y = 0f
    private var far = 1f
    private var density = 1f
    private var lens = 1f
    private var reveal = 0f
    private var below = false

    fun prepare(
        style: MotionStyle,
        card: RectF,
        pill: RectF,
        radius: Float,
        geometry: IslandGeometry,
        phase: Float,
    ) {
        bounds.set(card)
        density = geometry.densityPxPerDp.coerceAtLeast(0.1f)
        x = (if (geometry.hasCameraAnchor) geometry.cameraCenterX.toFloat() else pill.centerX())
            .coerceIn(card.left, card.right)
        y = (if (geometry.hasCameraAnchor) geometry.cameraCenterY.toFloat() else pill.centerY())
            .coerceIn(card.top, card.bottom)
        below = y > card.centerY()
        lens = maxOf(geometry.cameraDiameterPx / 2f, minOf(pill.width(), pill.height()) * 0.36f, density)
        far = hypot(maxOf(x - card.left, card.right - x), maxOf(y - card.top, card.bottom - y)).coerceAtLeast(lens)
        reveal = CinematicMotion.reveal(style, phase)
        if (style == MotionStyle.PHOENIX) {
            phoenixAsh.prepare(card, radius, x, y, lens, far, density, phase)
        } else {
            phoenixAsh.resetDirection()
        }
        mask.rewind()
        accents.rewind()
        lensRing.rewind()
        if (phase >= CinematicMotion.SETTLED) {
            mask.addRoundRect(bounds, radius, radius, Path.Direction.CW)
            return
        }
        when (style) {
            MotionStyle.APERTURE -> aperture()
            MotionStyle.EVENT_HORIZON -> horizon()
            MotionStyle.MAGIC_LAMP -> lamp(pill, radius)
            MotionStyle.HEXAGON -> hexagon(phase)
            MotionStyle.PHOENIX -> phoenix()
            else -> mask.addRoundRect(bounds, radius, radius, Path.Direction.CW)
        }
    }

    /** Six-sided iris opening rotates while its inscribed circle grows to the far corner. */
    private fun aperture() {
        val radius = mix(lens * 0.94f, far * 1.22f, reveal)
        val turn = -PI / 2 + (1f - reveal) * PI / 3
        polygon(mask, x, y, radius, 6, turn)
        // Six narrow, swept blades follow the iris edge, rather than covering the camera.
        val bladeWidth = mix(lens * 0.58f, 5f * density, reveal)
        for (i in 0 until 6) {
            val a = turn + i * PI / 3
            val b = a + PI / 3
            val trailing = a + PI / 9
            accents.moveTo(px(radius, a), py(radius, a))
            accents.lineTo(px(radius, b), py(radius, b))
            accents.quadTo(
                px(radius + bladeWidth, b - PI / 12), py(radius + bladeWidth, b - PI / 12),
                px(radius + bladeWidth, trailing), py(radius + bladeWidth, trailing),
            )
            accents.close()
        }
        // The first turn remains visible before the shell begins opening.
        val ring = lens + 2f * density
        lensRing.addCircle(x, y, ring, Path.Direction.CW)
    }

    /** Smooth spiral field with a turning, non-circular leading edge and three luminous arms. */
    private fun horizon() {
        val base = mix(lens, far * 1.25f, reveal)
        val twist = (1f - reveal) * PI * 1.8
        for (i in 0..72) {
            val a = i * 2.0 * PI / 72
            val radius = base * (1f + 0.14f * (1f - reveal) * sin(3 * a + twist).toFloat())
            val vx = px(radius, a)
            val vy = py(radius, a)
            if (i == 0) mask.moveTo(vx, vy) else mask.lineTo(vx, vy)
        }
        mask.close()
        for (arm in 0 until 3) {
            for (i in 0..32) {
                val t = i / 32f
                val a = arm * 2.0 * PI / 3 + twist + t * PI * 1.35
                val radius = mix(lens * 1.12f, base * 1.06f, t)
                if (i == 0) accents.moveTo(px(radius, a), py(radius, a))
                else accents.lineTo(px(radius, a), py(radius, a))
            }
        }
        lensRing.addCircle(x, y, lens * 1.12f, Path.Direction.CW)
    }

    /**
     * A camera-anchored funnel. Twenty-five cross sections interpolate from the actual compact
     * pill to the rounded card, with a depth-dependent width delay, then settle to the exact rim.
     * Orientation follows the camera-facing edge (also when the card opens upward).
     */
    private fun lamp(pill: RectF, radius: Float) {
        val p = reveal
        val extension = CinematicMotion.range(p, 0f, 0.82f)
        val neckBlend = CinematicMotion.range(p, 0f, 0.22f) *
            (1f - CinematicMotion.range(p, 0.64f, 1f))
        val throat = maxOf(lens + 3f * density, pill.height() * 0.43f)
        for (i in left.indices) {
            val depth = i / left.lastIndex.toFloat()
            val finalY = if (below) mix(bounds.bottom, bounds.top, depth) else mix(bounds.top, bounds.bottom, depth)
            val pillY = if (below) mix(pill.bottom, pill.top, depth) else mix(pill.top, pill.bottom, depth)
            val inset = roundedInset(finalY, bounds, radius)
            val pillInset = roundedInset(pillY, pill, minOf(pill.height(), pill.width()) / 2f)
            val wing = CinematicMotion.lampWing(p, depth)
            val neckLeft = (x - throat).coerceIn(bounds.left, bounds.right)
            val neckRight = (x + throat).coerceIn(bounds.left, bounds.right)
            val nearLeft = mix(pill.left + pillInset, neckLeft, neckBlend)
            val nearRight = mix(pill.right - pillInset, neckRight, neckBlend)
            left[i] = mix(nearLeft, bounds.left + inset, wing)
            right[i] = mix(nearRight, bounds.right - inset, wing)
            ys[i] = mix(pillY, finalY, extension)
        }
        mask.moveTo(left[0], ys[0])
        for (i in 1..left.lastIndex) mask.lineTo(left[i], ys[i])
        for (i in right.lastIndex downTo 0) mask.lineTo(right[i], ys[i])
        mask.close()
        accents.set(mask)
    }

    /** A deterministic, bounded honeycomb, with arrival time based on distance from the lens. */
    private fun hexagon(phase: Float) {
        val area = bounds.width() * bounds.height()
        // Bound both area and long-axis counts; no per-cell bitmap allocations.
        val cell = maxOf(13f * density, sqrt(area.coerceAtLeast(1f) / 280f),
            bounds.width() / 34f, bounds.height() / 30f)
        val dx = sqrt(3f) * cell
        val dy = 1.5f * cell
        val rows = ceil(bounds.height() / dy).toInt() + 2
        val cols = ceil(bounds.width() / dx).toInt() + 2
        for (row in 0..rows) {
            val cy = bounds.top - cell + row * dy
            for (col in 0..cols) {
                val cx = bounds.left - dx + col * dx + if (row % 2 == 0) 0f else dx / 2f
                val distance = (hypot(cx - x, cy - y) / far).coerceIn(0f, 1f)
                val local = CinematicMotion.hexCell(phase, distance)
                if (local <= 0f) continue
                // Oversize fully formed cells slightly to seal the grid before the glass handoff.
                val size = cell * (0.12f + 0.94f * local)
                polygon(mask, cx, cy, size, 6, -PI / 2)
                if (local < 0.98f) polygon(accents, cx, cy, size, 6, -PI / 2)
            }
        }
    }

    /** The fixed-size card is eaten by a rough camera-origin edge. */
    private fun phoenix() {
        for (i in 0..216) {
            val angle = i * 2.0 * PI / 216
            val r = PhoenixAshPainter.frontRadius(angle, reveal, lens, far, density)
            val vx = px(r, angle)
            val vy = py(r, angle)
            if (i == 0) mask.moveTo(vx, vy) else mask.lineTo(vx, vy)
        }
        mask.close()
        accents.set(mask)
    }

    private fun phoenixDecoration(canvas: Canvas, style: IslandRenderStyle, phase: Float) {
        val bright = style.dualTone?.primary?.toInt() ?: style.accentColor
        val light = Color.rgb(
            (Color.red(bright) + 255) / 2,
            (Color.green(bright) + 255) / 2,
            (Color.blue(bright) + 255) / 2,
        )
        val burnStrength = CinematicMotion.range(reveal, 0f, 0.10f) *
            (1f - CinematicMotion.range(reveal, 0.88f, 1f))
        if (burnStrength > 0f && phase < CinematicMotion.SETTLED) {
            // Charring is inside the surviving paper; the hot edge has a thin luminous core.
            val saved = canvas.save()
            canvas.clipPath(mask)
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = Color.rgb(10, 12, 14)
            paint.strokeWidth = 16f * density
            paint.alpha = (205f * burnStrength).toInt()
            canvas.drawPath(accents, paint)
            paint.color = bright
            for (i in 3 downTo 1) {
                paint.strokeWidth = (i * 3f + 1f) * density
                paint.alpha = ((4 - i) * 32f * burnStrength).toInt()
                canvas.drawPath(accents, paint)
            }
            paint.color = light
            paint.strokeWidth = 1.5f * density
            paint.alpha = (250f * burnStrength).toInt()
            canvas.drawPath(accents, paint)
            canvas.restoreToCount(saved)
        }
        // No clipping to the surviving mask: ash remains in the erased area.
        phoenixAsh.draw(canvas, bright, light, phase)
    }

    /** Content follows the real card; magic lamp additionally compresses it toward the lens. */
    fun transformContent(canvas: Canvas, style: MotionStyle, phase: Float) {
        when (style) {
            MotionStyle.MAGIC_LAMP -> canvas.scale(mix(0.22f, 1f, CinematicMotion.range(reveal, 0.24f, 1f)),
                mix(0.16f, 1f, CinematicMotion.range(reveal, 0f, 0.82f)), x, y)
            MotionStyle.EVENT_HORIZON -> {
                val amount = 1f - CinematicMotion.range(phase, 0.24f, CinematicMotion.SETTLED)
                canvas.rotate(8f * amount, x, y)
                canvas.scale(1f - 0.23f * amount, 1f - 0.23f * amount, x, y)
            }
            MotionStyle.APERTURE -> canvas.scale(mix(0.88f, 1f, reveal), mix(0.88f, 1f, reveal), x, y)
            else -> Unit
        }
    }

    fun drawDecoration(
        canvas: Canvas,
        style: MotionStyle,
        renderStyle: IslandRenderStyle,
        content: IslandContent,
        phase: Float,
    ) {
        if (style == MotionStyle.PHOENIX) {
            phoenixDecoration(canvas, renderStyle, phase)
            return
        }
        val strength = CinematicMotion.accent(phase)
        if (strength <= 0f || phase >= CinematicMotion.SETTLED) return
        val tone = renderStyle.toneColors(NeonPalette.tone(content))
        if (style == MotionStyle.APERTURE) {
            paint.style = Paint.Style.FILL
            paint.color = tone.bright
            paint.alpha = (48 * strength).toInt()
            canvas.drawPath(accents, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = tone.bright
        paint.alpha = (38 * strength).toInt()
        paint.strokeWidth = 5f * density
        canvas.drawPath(accents, paint)
        paint.color = tone.light
        paint.alpha = (190 * strength).toInt()
        paint.strokeWidth = 1.35f * density
        canvas.drawPath(accents, paint)
        val ringAlpha = strength * (1f - CinematicMotion.range(phase, 0.20f, 0.55f))
        if (ringAlpha > 0f && !lensRing.isEmpty) {
            paint.alpha = (160 * ringAlpha).toInt()
            canvas.drawPath(lensRing, paint)
        }
    }

    private fun polygon(path: Path, cx: Float, cy: Float, radius: Float, sides: Int, rotation: Double) {
        for (i in 0 until sides) {
            val a = rotation + i * 2.0 * PI / sides
            val vx = cx + radius * cos(a).toFloat()
            val vy = cy + radius * sin(a).toFloat()
            if (i == 0) path.moveTo(vx, vy) else path.lineTo(vx, vy)
        }
        path.close()
    }

    private fun roundedInset(y: Float, rect: RectF, radius: Float): Float {
        if (radius <= 0f) return 0f
        val dy = (radius - minOf(abs(y - rect.top), abs(rect.bottom - y))).coerceIn(0f, radius)
        return radius - sqrt((radius * radius - dy * dy).coerceAtLeast(0f))
    }

    private fun px(radius: Float, angle: Double): Float = x + radius * cos(angle).toFloat()
    private fun py(radius: Float, angle: Double): Float = y + radius * sin(angle).toFloat()
    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
