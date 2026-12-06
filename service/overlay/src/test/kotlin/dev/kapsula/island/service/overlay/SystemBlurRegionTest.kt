package dev.kapsula.island.service.overlay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SystemBlurRegionTest {
    @Test
    fun `round inward to keep blur inside the painted capsule`() {
        assertEquals(
            SystemBlurRegion(11, 21, 89, 29, 14, 48),
            SystemBlurRegion.from(10.2f, 20.2f, 100.9f, 50.7f, 15f, 48, 1080, 2400),
        )
    }

    @Test
    fun `reject stale offscreen and invalid regions`() {
        assertNull(SystemBlurRegion.from(10f, 20f, 1100f, 80f, 10f, 30, 1080, 2400))
        assertNull(SystemBlurRegion.from(10f, 20f, 11f, 80f, 10f, 30, 1080, 2400))
        assertNull(SystemBlurRegion.from(10f, 20f, 110f, 80f, Float.NaN, 30, 1080, 2400))
        assertNull(SystemBlurRegion.from(10f, 20f, 110f, 80f, 10f, 0, 1080, 2400))
    }

    @Test
    fun `bound corner and GPU blur radius`() {
        assertEquals(
            SystemBlurRegion(10, 20, 100, 40, 20, 120),
            SystemBlurRegion.from(10f, 20f, 110f, 60f, 90f, 900, 1080, 2400),
        )
    }
}
