package dev.kapsula.island.core.render

import android.graphics.Path
import android.graphics.RectF
import dev.kapsula.island.core.model.IslandGeometry
import kotlin.math.PI
import kotlin.math.sin

/**
 * Single continuous silhouette: the compact cap stays attached to the camera,
 * a narrow shoulder feeds a wider body, then both sides become the final card.
 * The same path is used for fill, rim and content clipping. No layers or path unions.
 */
@Suppress("MagicNumber")
internal class LiquidFlowContour {
    val path = Path()

    // Ранние выходы — защита от вырожденных кадров (нулевой прогресс, пустой прямоугольник).
    @Suppress("ReturnCount")
    fun build(
        bounds: RectF,
        pill: RectF,
        geometry: IslandGeometry,
        radius: Float,
        progress: Float,
    ): Boolean {
        path.rewind()
        if (progress <= 0f || progress >= 1f || bounds.isEmpty) return false
        val upsideDown = geometry.isCameraBelowMiddle
        val originY = if (upsideDown) bounds.bottom else bounds.top
        val direction = if (upsideDown) -1f else 1f
        val height = bounds.height()
        val anchored = CameraCardContour.applies(geometry)
        val cameraX = geometry.cameraCenterX.toFloat()
        val cameraY = (geometry.cameraCenterY - originY) * direction
        val clearance = if (anchored) minOf(
            CameraCardContour.clearance(geometry, progress),
            cameraX - bounds.left, bounds.right - cameraX, cameraY, height - cameraY,
        ).coerceAtLeast(0f) else 0f
        val bodyRadius = minOf(radius, height / 2f, bounds.width() / 2f)
        // Ramp in the shoulder only when there is enough room below the lens.
        // This avoids a contour jump on the first frame that can fit a neck.
        val room = (height - bodyRadius - maxOf(radius, cameraY + clearance))
            .coerceAtLeast(0f)
        val roomFactor = (room / (pill.height().coerceAtLeast(1f) * 0.7f)).coerceIn(0f, 1f)
        val envelope = sin(PI * progress).toFloat().coerceIn(0f, 1f) * 0.92f *
            roomFactor * roomFactor * (3f - 2f * roomFactor)
        if (envelope <= 0.001f) return false
        val topLeft = maxOf(bounds.left, mix(bounds.left, pill.left, envelope))
        val topRight = minOf(bounds.right, mix(bounds.right, pill.right, envelope))
        val left = if (anchored) minOf(topLeft, cameraX - clearance).coerceAtLeast(bounds.left) else topLeft
        val right = if (anchored) maxOf(topRight, cameraX + clearance).coerceAtMost(bounds.right) else topRight
        if (right <= left) return false
        val capRadius = minOf(radius, (right - left) / 2f)
        val safeRadius = if (anchored) {
            CameraCardContour.safeRadius(capRadius, minOf(cameraX - left, right - cameraX), cameraY, clearance)
        } else {
            capRadius
        }
        val lowerTangent = height - bodyRadius
        val protectedY = if (anchored) cameraY + clearance else safeRadius
        val start = maxOf(safeRadius, protectedY)
        val available = lowerTangent - start
        if (available <= 1f) return false
        // Early frames spread more slowly; a clear, rounded neck flows into the lobe.
        val end = start + available * mix(0.54f, 0.82f, envelope)
        val shoulder = Shoulder(left, right, start, end, safeRadius, bodyRadius)
        trace(bounds, shoulder, originY, direction)
        return true
    }

    private fun trace(bounds: RectF, shoulder: Shoulder, origin: Float, direction: Float) {
        val left = shoulder.left
        val right = shoulder.right
        val start = shoulder.start
        val end = shoulder.end
        val cap = shoulder.capRadius
        val body = shoulder.bodyRadius
        val height = bounds.height()
        fun y(v: Float) = origin + direction * v
        val bend = (end - start) * 0.55f
        val k = 0.55228475f
        path.moveTo(left + cap, y(0f))
        path.lineTo(right - cap, y(0f))
        path.cubicTo(right - cap + cap * k, y(0f), right, y(cap - cap * k), right, y(cap))
        path.lineTo(right, y(start))
        path.cubicTo(right, y(start + bend), bounds.right, y(end - bend), bounds.right, y(end))
        path.lineTo(bounds.right, y(height - body))
        path.cubicTo(bounds.right, y(height - body + body * k), bounds.right - body + body * k,
            y(height), bounds.right - body, y(height))
        path.lineTo(bounds.left + body, y(height))
        path.cubicTo(bounds.left + body - body * k, y(height), bounds.left,
            y(height - body + body * k), bounds.left, y(height - body))
        path.lineTo(bounds.left, y(end))
        path.cubicTo(bounds.left, y(end - bend), left, y(start + bend), left, y(start))
        path.lineTo(left, y(cap))
        path.cubicTo(left, y(cap - cap * k), left + cap - cap * k, y(0f), left + cap, y(0f))
        path.close()
    }

    private data class Shoulder(
        val left: Float,
        val right: Float,
        val start: Float,
        val end: Float,
        val capRadius: Float,
        val bodyRadius: Float,
    )

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
