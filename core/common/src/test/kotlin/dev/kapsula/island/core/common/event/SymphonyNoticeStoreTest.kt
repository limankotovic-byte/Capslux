package dev.kapsula.island.core.common.event

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SymphonyNoticeStoreTest {
    @BeforeEach
    fun reset() = SymphonyNoticeStore.clear()

    @Test
    fun `burst groups by app and duplicate key does not inflate count`() {
        assertFalse(SymphonyNoticeStore.record("tg1", "telegram", 1000L).burst)
        assertTrue(SymphonyNoticeStore.record("ig1", "instagram", 1500L).burst)
        assertTrue(SymphonyNoticeStore.record("tg2", "telegram", 1800L).burst)
        assertFalse(SymphonyNoticeStore.record("tg2", "telegram", 1900L).isNew)
        val groups = SymphonyNoticeStore.groups(SymphonyNoticeStore.state.value, 2000L)
        assertEquals(2, groups.size)
        assertEquals(2, groups.first().count)
        assertEquals(3, groups.sumOf { it.count })
    }

    @Test
    fun `removed active item remains in bounded local history`() {
        SymphonyNoticeStore.record("tg1", "telegram", 1000L)
        SymphonyNoticeStore.remove("tg1")
        val state = SymphonyNoticeStore.state.value
        assertTrue(SymphonyNoticeStore.groups(state, 2000L).isEmpty())
        assertEquals(1, SymphonyNoticeStore.groups(state, 2000L, history = true).single().count)
        assertTrue(SymphonyNoticeStore.groups(state, 1000L + SymphonyNoticeStore.HISTORY_MS, history = true).isEmpty())
    }
}
