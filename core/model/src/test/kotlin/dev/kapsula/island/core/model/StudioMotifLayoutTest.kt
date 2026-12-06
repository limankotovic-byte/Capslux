package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StudioMotifLayoutTest {
    private val sizes =
        listOf(
            150f to 24f,
            74f to 28f,
            280f to 105f,
            320f to 270f,
            220f to 420f,
            40f to 40f,
            55f to 22f,
        )

    @Test
    fun `flower preserves its artboard on flashlight volume and tall cards`() {
        for ((width, height) in sizes) {
            val frame = StudioMotifLayout.resolve(StudioMaterial.BLOOM, width, height, 1f)
            assertTrue(frame.visible && frame.fullDetail)
            assertEquals(StudioMotifLayout.REFERENCE_ASPECT, frame.width / frame.height, .0001f)
            assertTrue(frame.x(.60f) >= 0f)
            assertTrue(frame.x(1.10f) <= width)
            assertTrue(frame.y(0f) >= 0f)
            assertTrue(frame.y(1f) <= height)
        }
    }

    @Test
    fun `decorative art is not distorted even during shell morphs`() {
        val responsiveEdges =
            setOf(
                StudioMaterial.CERAMIC,
                StudioMaterial.PAPER,
                StudioMaterial.ALLOY,
                StudioMaterial.PATINA,
            )
        for (material in StudioMaterial.entries - responsiveEdges) {
            for ((width, height) in sizes) {
                val frame = StudioMotifLayout.resolve(material, width, height, 1f)
                assertTrue(frame.visible)
                assertEquals(
                    StudioMotifLayout.REFERENCE_ASPECT,
                    frame.width / frame.height,
                    .0001f,
                    "${material.name}: ${width}x$height",
                )
                assertTrue(frame.width <= width * 2.001f || material == StudioMaterial.BLOOM)
                assertTrue(frame.height <= height * 2.001f)
            }
        }
    }

    @Test
    fun `small badges omit the whole flower instead of a clipped stem`() {
        assertFalse(StudioMotifLayout.resolve(StudioMaterial.BLOOM, 20f, 20f, 1f).visible)
        assertFalse(StudioMotifLayout.resolve(StudioMaterial.BLOOM, 60f, 14f, 1f).visible)
        assertFalse(StudioMotifLayout.resolve(StudioMaterial.BLOOM, 0f, 50f, 1f).visible)
    }

    @Test
    fun `density does not alter flower composition in dp`() {
        val a = StudioMotifLayout.resolve(StudioMaterial.BLOOM, 280f, 190f, 1f)
        val b = StudioMotifLayout.resolve(StudioMaterial.BLOOM, 560f, 380f, 2f)
        assertEquals(a.left * 2f, b.left, .0001f)
        assertEquals(a.top * 2f, b.top, .0001f)
        assertEquals(a.width * 2f, b.width, .0001f)
        assertEquals(a.height * 2f, b.height, .0001f)
    }
}
