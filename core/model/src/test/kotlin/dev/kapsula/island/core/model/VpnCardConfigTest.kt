package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VpnCardConfigTest {
    @Test
    fun `manual TCP endpoint is opt-in`() {
        assertFalse(VpnCardConfig().canProbe)
        assertTrue(VpnCardConfig("vpn.example.org", 443).canProbe)
        assertTrue(VpnCardConfig("203.0.113.4", 8443).canProbe)
        assertFalse(VpnCardConfig("https://vpn.example.org", 443).canProbe)
        assertFalse(VpnCardConfig("vpn.example.org/path", 443).canProbe)
        assertFalse(VpnCardConfig("vpn.example.org", 0).canProbe)
        assertFalse(VpnCardConfig("vpn.example.org", 65536).canProbe)
    }

    @Test
    fun `new application palette is selectable but not forced as default`() {
        assertEquals("neon", KapsulaPalettes.NEON.id)
        assertEquals(KapsulaPalettes.NEON, KapsulaPalettes.byId("neon"))
        assertEquals(4, KapsulaPalettes.NEON.ramp.size)
        assertEquals("lavender", ThemeConfig().paletteId)
    }
}
