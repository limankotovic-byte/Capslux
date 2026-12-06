package dev.kapsula.island.service.accessibility

import android.os.SystemClock
import dev.kapsula.island.core.model.VpnCardConfig
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** User-triggered TCP connect latency to a user-chosen destination.
 *  This is neither ICMP ping nor a measurement of INCY's tunnel egress.
 */
internal object VpnTcpProbe {
    suspend fun measure(config: VpnCardConfig): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            require(config.canProbe) { "Host unavailable" }
            val begin = SystemClock.elapsedRealtime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(config.probeHost, config.probePort), TIMEOUT_MS)
            }
            (SystemClock.elapsedRealtime() - begin).coerceAtLeast(0L)
        }
    }

    private const val TIMEOUT_MS = 1_500
}
