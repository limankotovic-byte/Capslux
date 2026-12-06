package dev.kapsula.island.service.overlay

import android.view.Surface
import kotlin.math.abs

/**
 * Refines a central punch-hole only when an edge-attached rectangle looks like
 * a camera plus its top safe margin. All coordinates use logical display pixels.
 * The geometric fallback is an estimate, not a measurement of the physical lens.
 */
object CenteredCutoutRefiner {
    fun refine(
        reported: CutoutBounds,
        width: Int,
        height: Int,
        rotation: Int,
        candidates: List<CutoutBounds> = emptyList(),
        contours: List<CutoutBounds> = emptyList(),
    ): CutoutBounds {
        val sideways = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
        val portraitWidth = if (sideways) height else width
        val portraitHeight = if (sideways) width else height
        val inverseRotation = (ROTATIONS_PER_TURN - rotation) % ROTATIONS_PER_TURN
        fun portrait(rect: CutoutBounds): CutoutBounds =
            GeometryCalibrator.rotatePortraitCutout(rect, width, height, inverseRotation)

        val raw = portrait(reported)
        if (!isPaddedCenter(raw, portraitWidth)) return reported

        // Prefer a plausible localized contour, then a tighter matching system rectangle.
        // Never substitute a side camera or another edge's cutout.
        val exact = (contours.asSequence() + candidates.asSequence())
            .map(::portrait)
            .firstOrNull { isLocalLens(it, raw) }
        val lens = exact ?: CutoutBounds(raw.left, raw.bottom - raw.width, raw.right, raw.bottom)
        return GeometryCalibrator.rotatePortraitCutout(lens, portraitWidth, portraitHeight, rotation)
    }

    private fun isPaddedCenter(rect: CutoutBounds, screenWidth: Int): Boolean =
        !rect.isEmpty && rect.top == 0 && rect.left > 0 && rect.right < screenWidth &&
            abs(rect.centerX - screenWidth / 2) <= screenWidth / CENTER_TOLERANCE_DIVISOR &&
            rect.width <= screenWidth / MAX_DIAMETER_DIVISOR &&
            rect.height.toFloat() / rect.width in MIN_PADDING_RATIO..MAX_PADDING_RATIO

    private fun isLocalLens(lens: CutoutBounds, raw: CutoutBounds): Boolean =
        !lens.isEmpty && lens.left >= raw.left && lens.right <= raw.right &&
            lens.top > raw.top && lens.bottom <= raw.bottom &&
            lens.width >= raw.width * MIN_LENS_WIDTH &&
            abs(lens.centerX - raw.centerX) <= raw.width / CENTER_ALIGNMENT_DIVISOR &&
            lens.height.toFloat() / lens.width in MIN_LENS_RATIO..MAX_LENS_RATIO

    private const val ROTATIONS_PER_TURN = 4
    private const val CENTER_TOLERANCE_DIVISOR = 10
    private const val MAX_DIAMETER_DIVISOR = 6
    private const val CENTER_ALIGNMENT_DIVISOR = 4
    private const val MIN_PADDING_RATIO = 1.25f
    private const val MAX_PADDING_RATIO = 2.5f
    private const val MIN_LENS_WIDTH = 0.65f
    private const val MIN_LENS_RATIO = 0.8f
    private const val MAX_LENS_RATIO = 1.2f
}
