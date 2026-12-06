package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WaterdropGeometryTest {
    @Test
    fun `notch remains at center of physical edge after rotation`() {
        val top = WaterdropGeometry.centered(1080, 2400, 90f, 54f, 0)
        assertEquals(540f, top.tipX)
        assertEquals(54f, top.tipY)
        val left = WaterdropGeometry.centered(2400, 1080, 90f, 54f, 1)
        assertEquals(54f, left.tipX)
        assertEquals(540f, left.tipY)
        val bottom = WaterdropGeometry.centered(1080, 2400, 90f, 54f, 2)
        assertEquals(540f, bottom.tipX)
        assertEquals(2346f, bottom.tipY)
        val right = WaterdropGeometry.centered(2400, 1080, 90f, 54f, 3)
        assertEquals(2346f, right.tipX)
        assertEquals(540f, right.tipY)
    }
}
