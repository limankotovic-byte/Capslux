package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.IslandSide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompanionPlacementTest {
    @Test
    fun `preferred side wins when both sides fit`() {
        assertEquals(160f, CompanionPlacement.leftForWidth(IslandSide.LEFT, 200f, 240f, 10f, 30f, 400))
        assertEquals(250f, CompanionPlacement.leftForWidth(IslandSide.RIGHT, 200f, 240f, 10f, 30f, 400))
    }

    @Test
    fun `edge anchor falls back to opposite side`() {
        assertEquals(60f, CompanionPlacement.leftForWidth(IslandSide.LEFT, 10f, 50f, 10f, 30f, 400))
        assertEquals(320f, CompanionPlacement.leftForWidth(IslandSide.RIGHT, 360f, 390f, 10f, 30f, 400))
    }

    @Test
    fun `oversized companion must retry with smaller width`() {
        assertTrue(CompanionPlacement.leftForWidth(IslandSide.RIGHT, 30f, 70f, 10f, 40f, 100).isNaN())
        assertEquals(80f, CompanionPlacement.leftForWidth(IslandSide.RIGHT, 30f, 70f, 10f, 20f, 100))
    }

    @Test
    fun `primitive search matches previous collection search`() {
        for (screen in listOf(100, 360, 1080, 2400)) {
            for (anchor in listOf(0f, 0.5f, screen / 2f, screen - 40f)) {
                checkWidthsAndGaps(screen, anchor)
            }
        }
    }

    private fun checkWidthsAndGaps(screen: Int, anchor: Float) {
        for (gap in listOf(-1f, 0f, 0.5f, 12f)) {
            for (width in listOf(10f, 40f, 120f, screen.toFloat())) {
                assertPlacementMatches(screen, anchor, gap, width)
            }
        }
    }

    private fun assertPlacementMatches(screen: Int, anchor: Float, gap: Float, width: Float) {
        val right = anchor + 40f
        for (side in IslandSide.entries) {
            val opposite = if (side == IslandSide.LEFT) IslandSide.RIGHT else IslandSide.LEFT
            val expected = listOf(side, opposite).map {
                if (it == IslandSide.LEFT) anchor - gap - width else right + gap
            }.firstOrNull {
                it >= 0f && it + width <= screen &&
                    (it + width <= anchor + 0.5f || it >= right - 0.5f)
            } ?: Float.NaN
            assertEquals(expected, CompanionPlacement.leftForWidth(side, anchor, right, gap, width, screen))
        }
    }
}
