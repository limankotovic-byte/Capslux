package dev.kapsula.island.service.accessibility

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Время жизни события: обычное — своё, долгое (музыка) — не дольше четырёх секунд. */
class DisplayDurationTest {

    @Test
    fun `своя длительность важнее значения по умолчанию`() {
        assertEquals(7_000L, displayDurationMs(sticky = false, requestedMs = 7_000L))
    }

    @Test
    fun `без длительности событие держится три секунды`() {
        assertEquals(3_000L, displayDurationMs(sticky = false, requestedMs = null))
    }

    @Test
    fun `музыка и таймер уходят через четыре секунды даже со своей длительностью`() {
        assertEquals(4_000L, displayDurationMs(sticky = true, requestedMs = 60_000L))
        assertEquals(4_000L, displayDurationMs(sticky = true, requestedMs = null))
    }
}
