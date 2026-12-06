package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IslandGeometryAnchorTest {
    private fun geometry(cameraY: Int): IslandGeometry =
        IslandGeometry(
            capsuleLeft = 30,
            capsuleTop = cameraY - 25,
            capsuleWidth = 50,
            capsuleHeight = 50,
            expandDirection = ExpandDirection.RIGHT,
            iconInsetPx = 0,
            screenWidthPx = 2_400,
            screenHeightPx = 1_080,
            densityPxPerDp = 3f,
            hasCameraAnchor = true,
            cameraCenterX = 55,
            cameraCenterY = cameraY,
            cameraDiameterPx = 48,
        )

    @Test
    fun `a camera near the bottom opens its card upward`() {
        assertTrue(geometry(975).isCameraBelowMiddle)
        assertFalse(geometry(105).isCameraBelowMiddle)
        assertFalse(geometry(540).isCameraBelowMiddle)
    }

    @Test
    fun `manual or missing camera anchor does not force bottom expansion`() {
        assertFalse(geometry(975).copy(hasCameraAnchor = false).isCameraBelowMiddle)
    }
}
