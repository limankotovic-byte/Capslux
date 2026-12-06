package dev.kapsula.island.service.overlay

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Inward rounding avoids a blurred halo outside the actual painted silhouette. */
internal data class SystemBlurRegion(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val cornerPx: Int,
    val blurPx: Int,
) {
    companion object {
        fun from(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            corner: Float,
            blurPx: Int,
            viewportWidth: Int,
            viewportHeight: Int,
        ): SystemBlurRegion? {
            val usable = isUsable(left, top, right, bottom, corner, blurPx, viewportWidth, viewportHeight) &&
                fitsViewport(left, top, right, bottom, viewportWidth, viewportHeight)
            if (!usable) return null
            val x = ceil(left).toInt()
            val y = ceil(top).toInt()
            val width = floor(right).toInt() - x
            val height = floor(bottom).toInt() - y
            val bigEnough = width >= MIN_SIDE_PX && height >= MIN_SIDE_PX
            return if (bigEnough) {
                val radius = corner.roundToInt().coerceIn(0, minOf(width, height) / 2)
                SystemBlurRegion(x, y, width, height, radius, blurPx.coerceAtMost(MAX_BLUR_PX))
            } else {
                null
            }
        }

        /** Все входные значения конечны и осмысленны: иначе окно blur не имеет смысла. */
        private fun isUsable(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            corner: Float,
            blurPx: Int,
            viewportWidth: Int,
            viewportHeight: Int,
        ): Boolean =
            left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
                corner.isFinite() && blurPx > 0 && viewportWidth > 0 && viewportHeight > 0

        /** Частично заэкранную фигуру не обрезаем: скругление получилось бы другим. */
        private fun fitsViewport(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            viewportWidth: Int,
            viewportHeight: Int,
        ): Boolean = left >= 0f && top >= 0f && right <= viewportWidth && bottom <= viewportHeight
    }
}

/** Композитор не принимает радиус больше 120 px: дальше blur неотличим, а стоит дорого. */
private const val MAX_BLUR_PX = 120

/** Окно меньше двух пикселей не рисует скругление. */
private const val MIN_SIDE_PX = 2
