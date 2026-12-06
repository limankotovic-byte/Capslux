package dev.kapsula.island.service.accessibility

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WifiChannelTest {
    @Test
    fun `channel conversion covers 2_4 5 and 6 GHz`() {
        assertEquals(1, WifiChannel.fromFrequency(2412))
        assertEquals(6, WifiChannel.fromFrequency(2437))
        assertEquals(11, WifiChannel.fromFrequency(2462))
        assertEquals(14, WifiChannel.fromFrequency(2484))
        assertEquals(36, WifiChannel.fromFrequency(5180))
        assertEquals(149, WifiChannel.fromFrequency(5745))
        assertEquals(2, WifiChannel.fromFrequency(5935))
        assertEquals(1, WifiChannel.fromFrequency(5955))
        assertNull(WifiChannel.fromFrequency(0))
        assertNull(WifiChannel.fromFrequency(8000))
    }

    @Test
    fun `band and signal strength are derived only from reported values`() {
        assertEquals("2.4", WifiChannel.band(2412))
        assertEquals("5", WifiChannel.band(5745))
        assertEquals("6", WifiChannel.band(5955))
        assertNull(WifiChannel.band(0))
        assertEquals(4, WifiChannel.quality(-42))
        assertEquals(3, WifiChannel.quality(-55))
        assertEquals(2, WifiChannel.quality(-66))
        assertEquals(1, WifiChannel.quality(-75))
        assertEquals(0, WifiChannel.quality(-90))
    }
}
