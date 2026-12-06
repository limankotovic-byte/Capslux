package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.CameraPlacement
import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.IslandSettings
import dev.kapsula.island.core.model.IslandSide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeometryCalibratorTest {

    private val screen = Pair(1080, 2400)
    private val density = 3f

    private fun calibrate(
        cutout: CutoutBounds?,
        settings: IslandSettings = IslandSettings(),
    ) = GeometryCalibrator.calibrate(
        screenWidthPx = screen.first,
        screenHeightPx = screen.second,
        densityPxPerDp = density,
        cutout = cutout,
        settings = settings,
    )

    private fun cutoutAt(centerX: Int) = CutoutBounds(
        left = centerX - CUTOUT_HALF,
        top = 20,
        right = centerX + CUTOUT_HALF,
        bottom = 20 + CUTOUT_SIZE,
    )

    @Test
    fun `капсула центрируется на вырезе`() {
        val geometry = calibrate(cutout = cutoutAt(centerX = 800))

        assertEquals(800, geometry.capsuleCenterX)
        assertEquals(20 + CUTOUT_HALF, geometry.capsuleCenterY)
    }

    @Test
    fun `пользовательские сдвиги применяются к вырезу`() {
        val settings = IslandSettings(horizontalOffsetPx = -60, verticalOffsetPx = 15)

        val geometry = calibrate(cutout = cutoutAt(centerX = 800), settings = settings)

        assertEquals(800 - 60, geometry.capsuleCenterX)
        assertEquals(20 + CUTOUT_HALF + 15, geometry.capsuleCenterY)
    }

    @Test
    fun `капсула не выходит за края экрана`() {
        val settings = IslandSettings(horizontalOffsetPx = -5000)

        val geometry = calibrate(cutout = cutoutAt(centerX = 800), settings = settings)

        assertEquals(0, geometry.capsuleLeft)
        assertTrue(geometry.capsuleRight <= screen.first)
    }

    @Test
    fun `без выреза капсула прижимается к выбранной стороне`() {
        val left = calibrate(cutout = null, settings = IslandSettings(side = IslandSide.LEFT))
        val right = calibrate(cutout = null, settings = IslandSettings(side = IslandSide.RIGHT))

        assertEquals(0, left.capsuleLeft)
        assertEquals(screen.first, right.capsuleRight)
        assertEquals(0, left.capsuleTop)
    }

    @Test
    fun `AUTO раскрывает в сторону свободного места`() {
        // Камера слева → карточка вправо.
        assertEquals(
            ExpandDirection.RIGHT,
            calibrate(cutout = cutoutAt(300)).expandDirection,
        )
        // Камера справа → карточка влево.
        assertEquals(
            ExpandDirection.LEFT,
            calibrate(cutout = cutoutAt(900)).expandDirection,
        )
    }

    @Test
    fun `AUTO preserves two sided expansion for a centered camera`() {
        val geometry = calibrate(cutout = cutoutAt(540))
        assertEquals(ExpandDirection.AUTO, geometry.expandDirection)
        assertTrue(geometry.splitsCompactContent)
    }

    @Test
    fun `явное направление перекрывает AUTO`() {
        val settings = IslandSettings(side = IslandSide.RIGHT, expandDirection = ExpandDirection.RIGHT)

        val geometry = calibrate(cutout = cutoutAt(900), settings = settings)

        assertEquals(ExpandDirection.RIGHT, geometry.expandDirection)
    }

    @Test
    fun `пустой вырез трактуется как отсутствие`() {
        val empty = CutoutBounds(left = 10, top = 10, right = 10, bottom = 10)

        val geometry = calibrate(cutout = empty, settings = IslandSettings(side = IslandSide.RIGHT))

        assertEquals(screen.first, geometry.capsuleRight)
    }

    @Test
    fun `отступ значков переводится из dp`() {
        val geometry = calibrate(cutout = null, settings = IslandSettings(iconInsetDp = 6))

        assertEquals(18, geometry.iconInsetPx)
    }

    @Test
    fun `RMX3491 резервирует весь угол но якорь обнимает объектив`() {
        val geometry = calibrate(cutout = CutoutBounds(left = 0, top = 0, right = 156, bottom = 110))

        assertTrue(geometry.hasCameraAnchor)
        assertEquals(60, geometry.capsuleLeft)
        assertEquals(27, geometry.capsuleTop)
        assertEquals(82, geometry.capsuleWidth)
        assertEquals(82, geometry.capsuleHeight)
        assertEquals(ExpandDirection.RIGHT, geometry.expandDirection)
    }

    @Test
    fun `зарезервированный правый угол зеркален левому`() {
        val geometry = calibrate(cutout = CutoutBounds(left = 924, top = 0, right = 1080, bottom = 110))

        assertEquals(979, geometry.capsuleCenterX)
        assertEquals(ExpandDirection.LEFT, geometry.expandDirection)
    }

    @Test
    fun `явный размер из настроек перекрывает авто-размер`() {
        val settings = IslandSettings(widthDp = 100, heightDp = 20)

        val geometry = calibrate(cutout = cutoutAt(centerX = 540), settings = settings)

        assertEquals(300, geometry.capsuleWidth)
        assertEquals(60, geometry.capsuleHeight)
        assertEquals(390, geometry.capsuleLeft)
        assertEquals(540, geometry.capsuleCenterX)
    }

    @Test
    fun `ручной центральный ориентир исправляет неверный вырез`() {
        val geometry = calibrate(
            cutout = cutoutAt(105),
            settings = IslandSettings(cameraPlacement = CameraPlacement.CENTER, horizontalOffsetPx = 10),
        )

        assertEquals(550, geometry.capsuleCenterX)
        assertEquals(540, geometry.cameraCenterX)
        assertTrue(geometry.hasCameraAnchor)
        assertTrue(geometry.splitsCompactContent)
    }

    @Test
    fun `поворот на 90 сохраняет физическую камеру слева внизу`() {
        val cutout = GeometryCalibrator.rotatePortraitCutout(cutoutAt(105), 1_080, 2_400, 1)
        val geometry = GeometryCalibrator.calibrate(
            screenWidthPx = 2_400,
            screenHeightPx = 1_080,
            densityPxPerDp = density,
            cutout = cutout,
            settings = IslandSettings(cameraPlacement = CameraPlacement.LEFT),
            rotation = 1,
        )
        assertTrue(geometry.hasCameraAnchor)
        assertEquals(44, geometry.capsuleCenterX)
        assertEquals(975, geometry.capsuleCenterY)
        assertEquals(ExpandDirection.RIGHT, geometry.expandDirection)
    }

    @Test
    fun `поворот на 270 сохраняет физическую камеру справа вверху`() {
        val cutout = GeometryCalibrator.rotatePortraitCutout(cutoutAt(105), 1_080, 2_400, 3)
        val geometry = GeometryCalibrator.calibrate(
            screenWidthPx = 2_400,
            screenHeightPx = 1_080,
            densityPxPerDp = density,
            cutout = cutout,
            settings = IslandSettings(cameraPlacement = CameraPlacement.LEFT),
            rotation = 3,
        )
        assertTrue(geometry.hasCameraAnchor)
        assertEquals(2_356, geometry.capsuleCenterX)
        assertEquals(105, geometry.capsuleCenterY)
        assertEquals(ExpandDirection.LEFT, geometry.expandDirection)
    }

    @Test
    fun `поворот на 180 использует нижнюю камеру`() {
        val cutout = GeometryCalibrator.rotatePortraitCutout(cutoutAt(105), 1_080, 2_400, 2)
        val geometry = GeometryCalibrator.calibrate(
            screenWidthPx = 1_080,
            screenHeightPx = 2_400,
            densityPxPerDp = density,
            cutout = cutout,
            settings = IslandSettings(cameraPlacement = CameraPlacement.LEFT),
            rotation = 2,
        )
        assertTrue(geometry.hasCameraAnchor)
        assertEquals(975, geometry.capsuleCenterX)
        assertEquals(2_356, geometry.capsuleCenterY)
        assertEquals(ExpandDirection.LEFT, geometry.expandDirection)
    }

    @Test
    fun `угловая зона реального девайса поворачивается вместе с камерой`() {
        val corner = CutoutBounds(left = 0, top = 0, right = 156, bottom = 110)
        val cutout = GeometryCalibrator.rotatePortraitCutout(corner, 1_080, 2_400, 1)
        val geometry = GeometryCalibrator.calibrate(
            screenWidthPx = 2_400,
            screenHeightPx = 1_080,
            densityPxPerDp = density,
            cutout = cutout,
            settings = IslandSettings(),
            rotation = 1,
        )
        assertEquals(68, geometry.cameraCenterX)
        assertEquals(979, geometry.cameraCenterY)
    }

    @Test
    fun `если прошивка потеряла вырез в альбоме камера не телепортируется в центр`() {
        val geometry = GeometryCalibrator.calibrate(
            screenWidthPx = 2_400,
            screenHeightPx = 1_080,
            densityPxPerDp = density,
            cutout = null,
            settings = IslandSettings(cameraPlacement = CameraPlacement.LEFT),
            rotation = 1,
        )
        assertTrue(geometry.hasCameraAnchor)
        assertTrue(geometry.capsuleCenterX < 100)
        assertTrue(geometry.capsuleCenterY > 900)
        assertEquals(ExpandDirection.RIGHT, geometry.expandDirection)
    }

    @Test
    fun `android rotation uses independent expected bounds for all orientations`() {
        val portrait = CutoutBounds(81, 20, 129, 68)
        assertEquals(CutoutBounds(20, 951, 68, 999),
            GeometryCalibrator.rotatePortraitCutout(portrait, 1080, 2400, 1))
        assertEquals(CutoutBounds(951, 2332, 999, 2380),
            GeometryCalibrator.rotatePortraitCutout(portrait, 1080, 2400, 2))
        assertEquals(CutoutBounds(2332, 81, 2380, 129),
            GeometryCalibrator.rotatePortraitCutout(portrait, 1080, 2400, 3))
    }

    @Test
    fun `central padded area estimates a lens below its safe margin`() {
        val raw = CutoutBounds(510, 0, 570, 90)
        val geometry = calibrate(raw)
        assertEquals(540, geometry.cameraCenterX)
        assertEquals(60, geometry.cameraCenterY)
        assertEquals(60, geometry.cameraDiameterPx)
        assertEquals(60, geometry.capsuleHeight)
        assertEquals(67, calibrate(raw, IslandSettings(verticalOffsetPx = 7)).capsuleCenterY)
    }

    @Test
    fun `central refinement prefers a localized contour to a rectangle estimate`() {
        val raw = CutoutBounds(510, 0, 570, 90)
        val contour = CutoutBounds(515, 29, 565, 79)
        val candidate = CutoutBounds(510, 30, 570, 90)
        assertEquals(contour, CenteredCutoutRefiner.refine(
            raw, 1080, 2400, 0, listOf(candidate), listOf(contour),
        ))
        assertEquals(candidate, CenteredCutoutRefiner.refine(raw, 1080, 2400, 0, listOf(candidate)))
        assertEquals(candidate, CenteredCutoutRefiner.refine(
            raw, 1080, 2400, 0, listOf(candidate), listOf(CutoutBounds(50, 20, 100, 70)),
        ))
    }

    @Test
    fun `center correction leaves normal circles and side cutouts intact`() {
        val rectangles = listOf(
            CutoutBounds(510, 20, 570, 80),
            CutoutBounds(510, 0, 570, 60),
            CutoutBounds(0, 0, 156, 110),
            CutoutBounds(80, 0, 140, 90),
            CutoutBounds(440, 0, 640, 60),
        )
        rectangles.forEach { assertEquals(it, CenteredCutoutRefiner.refine(it, 1080, 2400, 0)) }
    }

    @Test
    fun `central refinement follows all rotations and leaves waterdrop alone`() {
        val raw = CutoutBounds(510, 0, 570, 90)
        val lens = CutoutBounds(510, 30, 570, 90)
        for (rotation in 0..3) {
            val sideways = rotation == 1 || rotation == 3
            val width = if (sideways) 2400 else 1080
            val height = if (sideways) 1080 else 2400
            val rotatedRaw = GeometryCalibrator.rotatePortraitCutout(raw, 1080, 2400, rotation)
            val rotatedLens = GeometryCalibrator.rotatePortraitCutout(lens, 1080, 2400, rotation)
            assertEquals(rotatedLens, CenteredCutoutRefiner.refine(rotatedRaw, width, height, rotation))
            val geometry = GeometryCalibrator.calibrate(width, height, density, rotatedRaw, IslandSettings(), rotation)
            assertEquals(rotatedLens.centerX, geometry.cameraCenterX)
            assertEquals(rotatedLens.centerY, geometry.cameraCenterY)
        }
        val notch = calibrate(raw, IslandSettings(waterdrop = true))
        assertEquals(90, notch.notch?.depth?.toInt())
    }

    private companion object {
        const val CUTOUT_HALF = 24
        const val CUTOUT_SIZE = 48
    }
}
