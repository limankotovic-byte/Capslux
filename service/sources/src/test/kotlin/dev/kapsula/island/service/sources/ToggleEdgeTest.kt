package dev.kapsula.island.service.sources

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ToggleEdgeTest {
    @Test
    fun `first snapshot and duplicates are silent`() {
        val edge = ToggleEdge()
        assertFalse(edge.changed(false))
        assertFalse(edge.changed(false))
        assertTrue(edge.changed(true))
        assertFalse(edge.changed(true))
        assertTrue(edge.changed(false))
        edge.seed(null)
        assertFalse(edge.changed(true))
    }
}
