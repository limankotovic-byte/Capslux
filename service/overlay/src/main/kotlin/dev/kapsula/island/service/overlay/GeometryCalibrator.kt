package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.CameraPlacement
import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.IslandSettings
import dev.kapsula.island.core.model.IslandSide
import dev.kapsula.island.core.model.WaterdropGeometry
import kotlin.math.roundToInt

/** Границы выреза камеры в пикселях экрана. */
data class CutoutBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val isEmpty: Boolean get() = width <= 0 || height <= 0
}

/**
 * Калибратор геометрии (04 §4.5): чистая функция «экран + вырез + настройки → [IslandGeometry]».
 * Капсула центрируется на вырезе, затем применяются пользовательские сдвиги
 * («положение и размер»: −439/+28 px в оригинале), результат зажимается в экран.
 * Оверлей работает в пикселях, чтобы точно прижаться к вырезу.
 */
@Suppress("MagicNumber", "TooManyFunctions") // Геометрия капсулы, выреза камеры и его поворотов.
object GeometryCalibrator {

    fun calibrate(
        screenWidthPx: Int,
        screenHeightPx: Int,
        densityPxPerDp: Float,
        cutout: CutoutBounds?,
        settings: IslandSettings,
        rotation: Int = 0,
    ): IslandGeometry {
        if (settings.waterdrop) {
            return calibrateWaterdrop(screenWidthPx, screenHeightPx, densityPxPerDp, cutout, settings, rotation)
        }
        // Ориентация экрана не отменяет физическую камеру: вырез бывает с любой стороны.
        val actualCutout = cameraCutout(cutout, screenWidthPx, screenHeightPx, rotation)
        // Размер: явное значение из настроек, иначе автоматически по вырезу
        // (в оригинале капсула по умолчанию совпадает с границами камеры, 04 §4.5).
        val capsuleWidth = explicitPx(settings.widthDp, densityPxPerDp)
            ?: actualCutout?.width?.takeIf { it > 0 }
            ?: (DEFAULT_SIZE_DP * densityPxPerDp).toInt()
        val capsuleHeight = explicitPx(settings.heightDp, densityPxPerDp)
            ?: actualCutout?.height?.takeIf { it > 0 }
            ?: (DEFAULT_SIZE_DP * densityPxPerDp).toInt()
        val width = capsuleWidth.coerceIn(1, screenWidthPx)
        val height = capsuleHeight.coerceIn(1, screenHeightPx)

        val anchor = anchor(
            actualCutout, settings, screenWidthPx, screenHeightPx, width, height, densityPxPerDp, rotation,
        )

        // Пользовательские сдвиги заданы относительно портретного объектива.
        val offset = rotateOffset(settings.horizontalOffsetPx, settings.verticalOffsetPx, rotation)
        val left = (anchor.x + offset.first - width / 2).coerceIn(0, screenWidthPx - width)
        val top = (anchor.y + offset.second - height / 2).coerceIn(0, screenHeightPx - height)

        // Якорь объектива для кольца Halo. Если вырез неизвестен (альбом или ручная
        // калибровка), берём центр капсулы: кольцо не должно улететь от камеры.
        val matchingCutout = actualCutout?.takeIf {
            placementMatchesCutout(settings.cameraPlacement, it, screenWidthPx, screenHeightPx, rotation)
        }
        val cameraCenter = matchingCutout?.let { it.centerX to it.centerY }
            ?: if (anchor.camera) anchor.x to anchor.y else null
        val cameraDiameter = matchingCutout?.let { maxOf(it.width, it.height) } ?: 0

        return IslandGeometry(
            capsuleLeft = left,
            capsuleTop = top,
            capsuleWidth = width,
            capsuleHeight = height,
            expandDirection = resolveDirection(screenWidthPx, anchor.x, settings, rotation),
            iconInsetPx = (settings.iconInsetDp * densityPxPerDp).toInt(),
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            densityPxPerDp = densityPxPerDp,
            hasCameraAnchor = anchor.camera,
            expandedAsCard = settings.expandedAsCard,
            cameraCenterX = cameraCenter?.first ?: (left + width / 2),
            cameraCenterY = cameraCenter?.second ?: (top + height / 2),
            cameraDiameterPx = cameraDiameter,
        )
    }

    private fun cameraCutout(
        cutout: CutoutBounds?,
        screenWidth: Int,
        screenHeight: Int,
        rotation: Int,
    ): CutoutBounds? = cutout?.takeUnless { it.isEmpty }
        ?.takeIf { it.width <= screenWidth / 2 && it.height <= screenHeight / 2 }
        ?.let { CenteredCutoutRefiner.refine(it, screenWidth, screenHeight, rotation) }
        ?.cameraAnchor(screenWidth, screenHeight)

    private fun calibrateWaterdrop(
        screenWidth: Int,
        screenHeight: Int,
        density: Float,
        cutout: CutoutBounds?,
        settings: IslandSettings,
        rotation: Int,
    ): IslandGeometry {
        val side = rotation == 1 || rotation == 3
        val reported = reportedWaterdropCutout(cutout, screenWidth, screenHeight, rotation)
        val notch = WaterdropGeometry.centered(
            screenWidth, screenHeight,
            notchWidth(reported, side) ?: WaterdropGeometry.DEFAULT_WIDTH_DP * density,
            notchDepth(reported, side) ?: WaterdropGeometry.DEFAULT_DEPTH_DP * density,
            rotation,
        )
        val minWidth = (notch.width + 2f * WaterdropGeometry.SHELL_SIDE_DP * density).roundToInt()
        val minHeight = (notch.depth + WaterdropGeometry.SHELL_DEPTH_DP * density).roundToInt()
        val width = waterdropWidth(side, settings.widthDp, density, minWidth, minHeight, screenWidth)
        val height = waterdropHeight(
            side, settings.heightDp, density, minHeight, notch.width.roundToInt(), screenHeight,
        )
        val left = when (rotation) { 1 -> 0; 3 -> screenWidth - width; else -> (screenWidth - width) / 2 }
        val top = when (rotation) { 0 -> 0; 2 -> screenHeight - height; else -> (screenHeight - height) / 2 }
        return IslandGeometry(
            capsuleLeft = left, capsuleTop = top, capsuleWidth = width, capsuleHeight = height,
            expandDirection = waterdropDirection(rotation),
            iconInsetPx = (settings.iconInsetDp * density).toInt(),
            screenWidthPx = screenWidth, screenHeightPx = screenHeight, densityPxPerDp = density,
            hasCameraAnchor = true, expandedAsCard = settings.expandedAsCard,
            cameraCenterX = notch.tipX.roundToInt(), cameraCenterY = notch.tipY.roundToInt(),
            cameraDiameterPx = minOf(notch.width, notch.depth).roundToInt(), notch = notch,
        )
    }

    private fun reportedWaterdropCutout(
        cutout: CutoutBounds?,
        screenWidth: Int,
        screenHeight: Int,
        rotation: Int,
    ): CutoutBounds? = cutout?.takeUnless { it.isEmpty }?.takeIf {
        placementMatchesCutout(CameraPlacement.CENTER, it, screenWidth, screenHeight, rotation) &&
            it.width <= screenWidth / 2 && it.height <= screenHeight / 2 &&
            when (rotation) {
                1 -> it.left == 0
                2 -> it.bottom == screenHeight
                3 -> it.right == screenWidth
                else -> it.top == 0
            }
    }

    private fun notchWidth(cutout: CutoutBounds?, side: Boolean): Float? =
        cutout?.let { if (side) it.height.toFloat() else it.width.toFloat() }

    private fun notchDepth(cutout: CutoutBounds?, side: Boolean): Float? =
        cutout?.let { if (side) it.width.toFloat() else it.height.toFloat() }

    private fun waterdropDirection(rotation: Int): ExpandDirection = when (rotation) {
        1 -> ExpandDirection.RIGHT
        3 -> ExpandDirection.LEFT
        else -> ExpandDirection.AUTO
    }

    private fun waterdropWidth(
        side: Boolean,
        widthDp: Int,
        density: Float,
        minWidth: Int,
        minHeight: Int,
        screenWidth: Int,
    ): Int = if (side) {
        maxOf(explicitPx(widthDp, density) ?: minWidth, minHeight).coerceIn(1, screenWidth)
    } else {
        maxOf(explicitPx(widthDp, density) ?: minWidth, minWidth).coerceIn(1, screenWidth)
    }

    private fun waterdropHeight(
        side: Boolean,
        heightDp: Int,
        density: Float,
        minHeight: Int,
        notchWidthPx: Int,
        screenHeight: Int,
    ): Int = if (side) {
        maxOf(explicitPx(heightDp, density) ?: minHeight, notchWidthPx).coerceIn(1, screenHeight)
    } else {
        maxOf(explicitPx(heightDp, density) ?: minHeight, minHeight).coerceIn(1, screenHeight)
    }

    private data class Anchor(val x: Int, val y: Int, val camera: Boolean)

    private fun anchor(
        cutout: CutoutBounds?,
        settings: IslandSettings,
        screenWidth: Int,
        screenHeight: Int,
        width: Int,
        height: Int,
        density: Float,
        rotation: Int,
    ): Anchor {
        val placement = settings.cameraPlacement
        // На повёрнутом экране LEFT/RIGHT означает сторону камеры в портрете.
        // Автоматически обнаруженный вырез имеет приоритет; при ручной калибровке
        // системный прямоугольник с другой стороны не подменяет выбранную камеру.
        val reported = cutout?.takeIf {
            placementMatchesCutout(placement, it, screenWidth, screenHeight, rotation)
        }
        val manual = manualCutout(placement, screenWidth, screenHeight, density, rotation)
        return when {
            reported != null -> Anchor(reported.centerX, reported.centerY, camera = true)
            manual != null -> Anchor(manual.left, manual.top, camera = true)
            screenWidth > screenHeight -> {
                // Если вырез не сообщён, не выдумываем его точные координаты.
                // Но и не телепортируем остров наверх в центр дисплея.
                val edge = (MANUAL_CAMERA_EDGE_DP * density).toInt().coerceAtMost(screenWidth / 2)
                val x = if (rotation == 3) screenWidth - edge else edge
                Anchor(x, screenHeight / 2, camera = false)
            }
            else -> {
                val x = if (settings.side == IslandSide.LEFT) width / 2 else screenWidth - width / 2
                Anchor(x, height / 2, camera = false)
            }
        }
    }

    private fun placementMatchesCutout(
        placement: CameraPlacement,
        cutout: CutoutBounds,
        screenWidth: Int,
        screenHeight: Int,
        rotation: Int,
    ): Boolean {
        val landscape = screenWidth > screenHeight
        val x = when {
            landscape && rotation == 1 -> screenHeight - cutout.centerY
            landscape && rotation == 3 -> cutout.centerY
            rotation == 2 -> screenWidth - cutout.centerX
            else -> cutout.centerX
        }
        return placement == CameraPlacement.AUTO ||
            placement.matches(x, if (landscape) screenHeight else screenWidth)
    }

    private fun manualCutout(
        placement: CameraPlacement,
        screenWidth: Int,
        screenHeight: Int,
        density: Float,
        rotation: Int,
    ): CutoutBounds? {
        val portraitWidth = minOf(screenWidth, screenHeight)
        val portraitHeight = maxOf(screenWidth, screenHeight)
        val x = placement.anchorX(portraitWidth, (MANUAL_CAMERA_EDGE_DP * density).toInt()) ?: return null
        val y = (MANUAL_CAMERA_Y_DP * density).toInt()
        return rotatePortraitCutout(
            CutoutBounds(x, y, x + 1, y + 1),
            portraitWidth,
            portraitHeight,
            rotation,
        )
    }

    private fun CameraPlacement.matches(x: Int, width: Int): Boolean =
        when (this) {
            CameraPlacement.AUTO -> true
            CameraPlacement.LEFT -> x < width / CAMERA_REGION_COUNT
            CameraPlacement.CENTER -> x in (width / CAMERA_REGION_COUNT)..(width * 2 / CAMERA_REGION_COUNT)
            CameraPlacement.RIGHT -> x > width * 2 / CAMERA_REGION_COUNT
        }

    /**
     * AUTO: карточка раскрывается в сторону свободного места — камера у правого края → влево.
     * Явно заданное направление (влево/вправо) respected как есть.
     */
    private fun resolveDirection(
        screenWidthPx: Int,
        centerX: Int,
        settings: IslandSettings,
        rotation: Int,
    ): ExpandDirection {
        // A portrait-side preference must not force the pill outside the display after rotation.
        if (rotation == 0 && settings.expandDirection != ExpandDirection.AUTO) return settings.expandDirection
        return when {
            centerX < screenWidthPx / 3 -> ExpandDirection.RIGHT
            centerX > screenWidthPx * 2 / 3 -> ExpandDirection.LEFT
            else -> ExpandDirection.AUTO
        }
    }

    /** Rotate a portrait cutout into Surface.ROTATION_0/90/180/270 screen coordinates. */
    fun rotatePortraitCutout(
        cutout: CutoutBounds,
        portraitWidth: Int,
        portraitHeight: Int,
        rotation: Int,
    ): CutoutBounds = when (rotation) {
        1 -> CutoutBounds(
            cutout.top, portraitWidth - cutout.right,
            cutout.bottom, portraitWidth - cutout.left,
        )
        2 -> CutoutBounds(
            portraitWidth - cutout.right, portraitHeight - cutout.bottom,
            portraitWidth - cutout.left, portraitHeight - cutout.top,
        )
        3 -> CutoutBounds(
            portraitHeight - cutout.bottom, cutout.left,
            portraitHeight - cutout.top, cutout.right,
        )
        else -> cutout
    }

    private fun rotateOffset(x: Int, y: Int, rotation: Int): Pair<Int, Int> = when (rotation) {
        1 -> y to -x
        2 -> -x to -y
        3 -> -y to x
        else -> x to y
    }

    /**
     * Некоторые прошивки сообщают прямоугольник всей безопасной зоны угла, а не
     * объектива (на RMX3491 — 156×110 px от угла). Оцениваем круг внутри такой
     * зоны; обычный локальный вырез не меняем. Точную поправку задаёт владелец.
     */
    private fun CutoutBounds.cameraAnchor(screenWidthPx: Int, screenHeightPx: Int): CutoutBounds {
        val atLeft = left == 0
        val atRight = right == screenWidthPx
        val atTop = top == 0
        val atBottom = bottom == screenHeightPx
        val horizontalCorner = width > height && (atTop || atBottom) && (atLeft || atRight)
        val verticalCorner = height > width && (atLeft || atRight) && (atTop || atBottom)
        if (!horizontalCorner && !verticalCorner) return this

        val shortSide = minOf(width, height)
        val diameter = (shortSide * CAMERA_DIAMETER_FRACTION).toInt().coerceAtLeast(1)
        val (x, y) = cornerCenter(
            screenWidthPx, screenHeightPx, shortSide, horizontalCorner, atLeft, atTop,
        )
        return CutoutBounds(
            x - diameter / 2, y - diameter / 2,
            x - diameter / 2 + diameter, y - diameter / 2 + diameter,
        )
    }

    private fun CutoutBounds.cornerCenter(
        screenWidthPx: Int,
        screenHeightPx: Int,
        shortSide: Int,
        horizontalCorner: Boolean,
        atLeft: Boolean,
        atTop: Boolean,
    ): Pair<Int, Int> {
        val offset = (shortSide * CAMERA_Y_FRACTION).toInt()
        return if (horizontalCorner) {
            val x = if (atLeft) right - shortSide / 2 else left + shortSide / 2
            val y = if (atTop) offset else screenHeightPx - offset
            x to y
        } else {
            val x = if (atLeft) offset else screenWidthPx - offset
            val y = if (atTop) bottom - shortSide / 2 else top + shortSide / 2
            x to y
        }
    }

    private fun explicitPx(
        dp: Int,
        densityPxPerDp: Float,
    ): Int? = if (dp > 0) (dp * densityPxPerDp).toInt() else null

    private const val CAMERA_DIAMETER_FRACTION = 0.75f
    private const val CAMERA_Y_FRACTION = 0.625f
    private const val DEFAULT_SIZE_DP = 28f
    private const val MANUAL_CAMERA_EDGE_DP = 24f
    private const val MANUAL_CAMERA_Y_DP = 18f
    private const val CAMERA_REGION_COUNT = 3
}
