package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/**
 * A user-supplied diagnostics target, not a hidden server extracted from another VPN app.
 * Connecting a TCP socket is an RTT test for this host/port, not an ICMP echo or VPN tunnel latency.
 */
@Serializable
data class VpnCardConfig(
    val probeHost: String = "",
    val probePort: Int = 443,
) {
    val canProbe: Boolean
        get() =
            probeHost.isNotBlank() && probePort in 1..65535 && !probeHost.contains("://") &&
                probeHost.length <= 253 &&
                probeHost.all {
                    it.isLetterOrDigit() || it == '.' || it == '-' || it == ':'
                }
}
