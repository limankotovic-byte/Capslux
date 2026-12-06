@file:Suppress("MagicNumber") // Контур водопада: коэффициенты кривых и индексы углов RectF — это форма.

package dev.kapsula.island.core.render

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF
import dev.kapsula.island.core.model.WaterdropGeometry

/** The same open, softly rounded V is used by the actual shell, physical-cutout preview and Halo. */
class WaterdropContour {
    private val transform = Matrix()
    private val cutout = Path()
    private val radii = FloatArray(8)

    fun trace(path: Path, notch: WaterdropGeometry, inset: Float = 0f, closed: Boolean = false) {
        val half = notch.width / 2f + inset
        val depth = notch.depth + inset
        path.rewind()
        path.moveTo(-half, 0f)
        path.cubicTo(-half * 0.43f, 0f, -half * 0.52f, depth, 0f, depth)
        path.cubicTo(half * 0.52f, depth, half * 0.43f, 0f, half, 0f)
        if (closed) path.close()
        transform.setRotate(notch.angle)
        transform.postTranslate(notch.edgeX, notch.edgeY)
        path.transform(transform)
    }

    /** Flat display-edge side; rounded exposed shoulders. Cut the blind region out of the body. */
    fun shell(path: Path, bounds: RectF, radius: Float, notch: WaterdropGeometry) {
        val safe = radius.coerceIn(0f, minOf(bounds.width(), bounds.height()).coerceAtLeast(0f) / 2f)
        radii.fill(safe)
        when (notch.rotation) {
            0 -> { radii[0] = 0f; radii[1] = 0f; radii[2] = 0f; radii[3] = 0f }
            1 -> { radii[0] = 0f; radii[1] = 0f; radii[6] = 0f; radii[7] = 0f }
            2 -> { radii[4] = 0f; radii[5] = 0f; radii[6] = 0f; radii[7] = 0f }
            3 -> { radii[2] = 0f; radii[3] = 0f; radii[4] = 0f; radii[5] = 0f }
        }
        path.rewind()
        path.addRoundRect(bounds, radii, Path.Direction.CW)
        trace(cutout, notch, closed = true)
        path.op(cutout, Path.Op.DIFFERENCE)
    }
}
