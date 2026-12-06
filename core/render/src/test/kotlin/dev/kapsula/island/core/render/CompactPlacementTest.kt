package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.IslandSide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompactPlacementTest {
    @Test
    fun `правая грань выезжает из левой камеры а значок не попадает в объектив`() {
        val geometry = camera(60, ExpandDirection.RIGHT)

        assertEquals(142f, compactPlacement(geometry, 180f, 0f).right)
        val half = compactPlacement(geometry, 180f, 0.5f)
        assertEquals(60f, half.left)
        assertEquals(232f, half.right)
        assertEquals(142f, half.contentLeft)
    }

    @Test
    fun `правая камера разворачивается влево не накрывая её подписью`() {
        val geometry = camera(938, ExpandDirection.LEFT)
        val placement = compactPlacement(geometry, 180f, 1f)

        assertEquals(758f, placement.left)
        assertEquals(1020f, placement.right)
        assertEquals(938f, placement.contentRight)
    }

    @Test
    fun `centered camera splits glyph and value with both edges animated`() {
        val geometry = camera(499, ExpandDirection.AUTO)
        val initial = compactPlacement(geometry, 100f, 0f, 40f)
        val half = compactPlacement(geometry, 100f, 0.5f, 40f)
        val end = compactPlacement(geometry, 100f, 1f, 40f)
        assertEquals(499f, initial.left)
        assertEquals(581f, initial.right)
        assertEquals(469f, half.left)
        assertEquals(611f, half.right)
        assertEquals(439f, end.left)
        assertEquals(641f, end.right)
        assertEquals(499f, end.glyphRight)
        assertEquals(581f, end.labelLeft)
    }

    @Test
    fun `both centered wings remain equal for every reveal and uneven text width`() {
        val geometry = camera(499, ExpandDirection.AUTO)
        for (width in listOf(40f, 100f, 400f, 900f)) {
            for (step in 0..100) {
                val placement = compactPlacement(geometry, width, step / 100f, 40f)
                assertEquals(geometry.capsuleLeft - placement.left, placement.right - geometry.capsuleRight, 0.001f)
            }
        }
    }

    @Test
    fun `long centered labels share a compact width budget and leave room for a companion`() {
        val geometry = camera(499, ExpandDirection.AUTO)
        val placement = compactPlacement(geometry, 900f, 1f, 96f)
        assertEquals(538f, placement.width)
        assertEquals(271f, placement.left)
        assertEquals(809f, placement.right)
        val companionLeft = CompanionPlacement.leftForWidth(
            IslandSide.RIGHT,
            placement.left, placement.right, 18f, 100f, geometry.screenWidthPx,
        )
        assertEquals(827f, companionLeft)
    }

    @Test
    fun `centered width also respects a narrow display at every animation step`() {
        val geometry = camera(109, ExpandDirection.AUTO).copy(screenWidthPx = 300)
        for (reveal in listOf(-0.2f, 0f, 0.5f, 1f, 1.2f)) {
            val placement = compactPlacement(geometry, 900f, reveal, 96f)
            assertTrue(placement.width <= 165.001f)
            assertEquals(150f, (placement.left + placement.right) / 2f, 0.001f)
        }
    }

    @Test
    fun `side capsules respect their budget even with overshooting animation`() {
        for ((left, direction) in listOf(60 to ExpandDirection.RIGHT, 938 to ExpandDirection.LEFT)) {
            val geometry = camera(left, direction)
            for (reveal in listOf(0f, 0.5f, 1f, 1.2f)) {
                val placement = compactPlacement(geometry, 2000f, reveal)
                assertTrue(placement.width <= 702.001f)
                assertTrue(placement.left >= 0f && placement.right <= geometry.screenWidthPx)
                assertTrue(placement.left <= geometry.capsuleLeft && placement.right >= geometry.capsuleRight)
            }
        }
    }

    @Test
    fun `wide configured camera shell is preserved rather than shrunk`() {
        val geometry = camera(100, ExpandDirection.AUTO).copy(capsuleWidth = 880)
        val placement = compactPlacement(geometry, 900f, 1f, 96f)
        assertEquals(100f, placement.left)
        assertEquals(980f, placement.right)
    }

    private fun camera(left: Int, direction: ExpandDirection) =
        IslandGeometry(left, 27, 82, 82, direction, 24, 1080, 2412, 3f, hasCameraAnchor = true)
}
