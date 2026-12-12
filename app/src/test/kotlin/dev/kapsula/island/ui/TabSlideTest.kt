package dev.kapsula.island.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TabSlideTest {
    @Test
    fun `settled tabs start a full slide in either layout direction`() {
        for (from in 0..3) {
            for (to in 0..3) {
                if (from == to) continue
                assertFreshSlide(from, to, 1)
                assertFreshSlide(from, to, -1)
            }
        }
    }

    private fun assertFreshSlide(from: Int, to: Int, sign: Int) {
        val slide = TabSlide(from, from, sign).retarget(to, sign, 0f, false)
        assertEquals(0f, slide.fraction())
        assertEquals(if (to > from) sign else -sign, slide.direction)
    }

    @Test
    fun `reversing a live slide preserves the shared edge`() {
        val slide = TabSlide(0, 1, 1, start = .25f)
        val reverse = slide.retarget(0, 1, 0f, false)
        assertEquals(1, reverse.from)
        assertEquals(-1, reverse.direction)
        assertEquals(1f - slide.fraction(), reverse.fraction())
    }
}
