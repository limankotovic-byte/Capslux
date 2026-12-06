package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.IslandGeometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.hypot

class CameraCardContourTest {
    @Test
    fun `corner arc wraps the lens instead of crossing it`() {
        val radius = CameraCardContour.safeRadius(90f, 47f, 42f, 40f)
        assertTrue(radius in 40f..90f)
        assertTrue(hypot(radius - 47f, radius - 42f) + 40f <= radius + 0.01f)
    }

    @Test
    fun `centered lens keeps the original card corner radius`() {
        assertEquals(90f, CameraCardContour.safeRadius(90f, 500f, 42f, 40f))
    }

    @Test
    fun `tight corner reduces smoothly to the protected circle radius`() {
        assertEquals(40f, CameraCardContour.safeRadius(90f, 40f, 40f, 40f), 0.01f)
    }

    @Test
    fun `small custom radius is retained`() {
        assertEquals(12f, CameraCardContour.safeRadius(12f, 40f, 40f, 40f))
    }

    @Test
    fun `clearance follows actual lens and is bounded by the viewport`() {
        val geometry = IslandGeometry(
            capsuleLeft = 18, capsuleTop = 10, capsuleWidth = 82, capsuleHeight = 82,
            expandDirection = ExpandDirection.RIGHT, iconInsetPx = 0,
            screenWidthPx = 1080, screenHeightPx = 2400, densityPxPerDp = 3f,
            hasCameraAnchor = true, cameraCenterX = 59, cameraCenterY = 51, cameraDiameterPx = 82,
        )
        assertEquals(41f, CameraCardContour.clearance(geometry, 0f))
        assertEquals(51f, CameraCardContour.clearance(geometry))
        assertEquals(51f, CameraCardContour.clearance(geometry.copy(cameraCenterX = 1021)))
        assertEquals(51f, CameraCardContour.clearance(geometry.copy(cameraCenterY = 2349)))
        assertFalse(CameraCardContour.applies(geometry.copy(expandedAsCard = true)))
        assertFalse(CameraCardContour.applies(geometry.copy(hasCameraAnchor = false)))
    }
}
