package dev.kapsula.island.core.render

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Regression: transfer percentages must never share the label/animated-icon area. */
class CardHeaderColumnsTest {
    @Test
    fun `regular expanded card keeps a real title column beside percentage`() {
        val available = 320f
        val density = 2f
        val room = CardHeaderColumns.valueRoom(available, density)
        val font = CardHeaderColumns.valueFontSize(
            desiredPx = 60f,
            measuredAtDesiredPx = 160f,
            allowedPx = room,
            density = density,
        )
        val fitted = requireNotNull(font)
        val measured = 160f * fitted / 60f
        val titleRoom = CardHeaderColumns.labelRoom(available, measured, density)
        assertTrue(titleRoom > 54f * density)
        assertTrue(titleRoom + measured < available)
        assertTrue(measured <= room + 0.001f)
    }

    @Test
    fun `narrow card hides oversized percentage instead of overlapping labels`() {
        val room = CardHeaderColumns.valueRoom(100f, density = 2f)
        assertEquals(0f, room)
        assertNull(CardHeaderColumns.valueFontSize(60f, 90f, room, density = 2f))
        assertEquals(100f, CardHeaderColumns.labelRoom(100f, 0f, density = 2f))
    }

    @Test
    fun `value font can shrink but never becomes unreadably small`() {
        assertEquals(30f, CardHeaderColumns.valueFontSize(60f, 120f, 60f, 2f))
        assertNull(CardHeaderColumns.valueFontSize(60f, 120f, 40f, 2f))
        assertNull(CardHeaderColumns.valueFontSize(60f, 0f, 80f, 2f))
    }

    @Test
    fun `all columns remain nonnegative with zero or tiny viewports`() {
        for (available in listOf(0f, 1f, 20f, 100f, 350f)) {
            val valueRoom = CardHeaderColumns.valueRoom(available, density = 3f)
            assertTrue(valueRoom >= 0f)
            assertTrue(valueRoom <= available)
            assertTrue(CardHeaderColumns.labelRoom(available, valueRoom, density = 3f) >= 0f)
        }
    }

    @Test
    fun `expand chevron without sliders always gets its own control row`() {
        assertEquals(1, CardHeaderColumns.standaloneChevronRows(expandable = true, sliderCount = 0))
        assertEquals(0, CardHeaderColumns.standaloneChevronRows(expandable = true, sliderCount = 1))
        assertEquals(0, CardHeaderColumns.standaloneChevronRows(expandable = false, sliderCount = 0))
    }
}
