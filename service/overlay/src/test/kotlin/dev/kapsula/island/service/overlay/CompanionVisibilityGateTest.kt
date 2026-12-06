package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.IslandState
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompanionVisibilityGateTest {
    @Test
    fun `queued event survives zero reveal until parent settles`() {
        assertFalse(CompanionVisibilityGate.shouldRetire(true, false, false))
        assertFalse(CompanionVisibilityGate.shouldRetire(false, true, false))
        assertFalse(CompanionVisibilityGate.shouldRetire(false, false, true))
        assertTrue(CompanionVisibilityGate.shouldRetire(false, false, false))
    }

    @Test
    fun `only settled compact island starts a visible companion animation`() {
        assertTrue(CompanionVisibilityGate.isReady(IslandState.COLLAPSED, 0f, false, false))
        assertFalse(CompanionVisibilityGate.isReady(IslandState.HIDDEN, 0f, false, false))
        assertFalse(CompanionVisibilityGate.isReady(IslandState.EXPANDED, 1f, false, false))
        assertFalse(CompanionVisibilityGate.isReady(IslandState.COLLAPSED, 0.01f, false, false))
        assertFalse(CompanionVisibilityGate.isReady(IslandState.COLLAPSED, 0f, true, false))
        assertFalse(CompanionVisibilityGate.isReady(IslandState.COLLAPSED, 0f, false, true))
        assertFalse(CompanionVisibilityGate.isReady(IslandState.COLLAPSED, Float.NaN, false, false))
    }
}
