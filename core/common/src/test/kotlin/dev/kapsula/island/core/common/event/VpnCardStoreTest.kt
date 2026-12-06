package dev.kapsula.island.core.common.event

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VpnCardStoreTest {
    @Test
    fun `inactive VPN never claims that a remembered notification is active`() {
        VpnCardStore.clearNotifications()
        VpnCardStore.setVpnTransportConnected(false)
        VpnCardStore.onPosted("dns-1", VpnCardStore.DNSNET, "DNSNet", "Running")
        assertFalse(VpnCardStore.snapshot().transportConnected)
        assertNull(VpnCardStore.snapshot().notification)
        VpnCardStore.setVpnTransportConnected(true)
        assertEquals("DNSNet", VpnCardStore.snapshot().notification?.provider)
        VpnCardStore.onRemoved("dns-1")
        assertNull(VpnCardStore.snapshot().notification)
        VpnCardStore.setVpnTransportConnected(false)
    }

    @Test
    fun `unknown apps do not supply fake VPN profile details`() {
        VpnCardStore.clearNotifications()
        VpnCardStore.setVpnTransportConnected(true)
        VpnCardStore.onPosted("unknown", "org.any.app", "My server", "10ms")
        assertTrue(VpnCardStore.snapshot().transportConnected)
        assertNull(VpnCardStore.snapshot().notification)
        VpnCardStore.clearNotifications()
        VpnCardStore.setVpnTransportConnected(false)
    }
}
