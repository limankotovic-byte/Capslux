package dev.kapsula.island.service.overlay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CardTouchBoundsTest {
    @Test
    fun `portrait card captures only card-sized area and not underlying menu`() {
        val region = CardTouchBoundsCalculator.calculate(
            left = 60f, top = 190f, right = 1015f, bottom = 810f,
            paddingPx = 3f, viewportWidth = 1080, viewportHeight = 2400,
        )
        assertEquals(CardTouchBounds(57, 187, 961, 626), region)
        // A swipe starting at (500, 1200) is outside the input window.
        assertTrue(region!!.y + region.height < 1200)
        assertTrue(region.height < 2400)
    }

    @Test
    fun `landscape card cannot swallow half screen outside its rectangle`() {
        val region = CardTouchBoundsCalculator.calculate(
            left = 820f, top = 35f, right = 1540f, bottom = 455f,
            paddingPx = 2f, viewportWidth = 2400, viewportHeight = 1080,
        )
        assertEquals(CardTouchBounds(818, 33, 724, 424), region)
        assertTrue(region!!.x > 0)
    }

    @Test
    fun `card partly outside screen is clipped to visible viewport`() {
        assertEquals(
            CardTouchBounds(0, 0, 256, 125),
            CardTouchBoundsCalculator.calculate(
                left = -50f, top = -25f, right = 252f, bottom = 121f,
                paddingPx = 4f, viewportWidth = 800, viewportHeight = 1400,
            ),
        )
        assertEquals(
            CardTouchBounds(750, 1330, 50, 70),
            CardTouchBoundsCalculator.calculate(
                left = 750f, top = 1330f, right = 900f, bottom = 1500f,
                paddingPx = 0f, viewportWidth = 800, viewportHeight = 1400,
            ),
        )
    }

    @Test
    fun `invalid or empty card can never become a fullscreen blocker`() {
        assertNull(CardTouchBoundsCalculator.calculate(0f, 0f, 0f, 50f, 1f, 800, 1400))
        assertNull(CardTouchBoundsCalculator.calculate(0f, 0f, 90f, 50f, 1f, 0, 1400))
        assertNull(CardTouchBoundsCalculator.calculate(Float.NaN, 0f, 90f, 50f, 1f, 800, 1400))
        assertNull(CardTouchBoundsCalculator.calculate(900f, 0f, 950f, 50f, 1f, 800, 1400))
    }

    @Test
    fun `rounded card bounds preserve tiny border margin without extra modal area`() {
        assertEquals(
            CardTouchBounds(99, 99, 302, 202),
            CardTouchBoundsCalculator.calculate(
                left = 100.0f, top = 100.0f, right = 400.0f, bottom = 300.0f,
                paddingPx = 1f, viewportWidth = 1080, viewportHeight = 2400,
            ),
        )
    }
}
