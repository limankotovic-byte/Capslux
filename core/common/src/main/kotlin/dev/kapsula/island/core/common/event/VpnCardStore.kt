package dev.kapsula.island.core.common.event

/** Transient connection hints from another app's public notification.
 *  They are never stored on disk, backed up, logged or interpreted as secret VPN credentials.
 */
data class VpnNotificationHint(
    val packageName: String,
    val provider: String,
    val title: String,
    val description: String,
)

data class VpnCardSnapshot(
    val transportConnected: Boolean,
    val notification: VpnNotificationHint?,
)

/** Android exposes the VPN transport but not the chosen remote node. */
object VpnCardStore {
    const val DNSNET = "dev.clombardo.dnsnet"
    const val INCY = "llc.itdev.incy"

    private val hints = LinkedHashMap<String, VpnNotificationHint>()
    private var connected: Boolean = false

    @Synchronized
    fun setVpnTransportConnected(value: Boolean) {
        connected = value
    }

    @Synchronized
    fun onPosted(
        key: String,
        packageName: String,
        title: String,
        description: String,
    ) {
        val name =
            when (packageName) {
                DNSNET -> "DNSNet"
                INCY -> "INCY"
                else -> return
            }
        hints.remove(key)
        hints[key] =
            VpnNotificationHint(
                packageName,
                name,
                title.take(MAX_LENGTH),
                description.take(MAX_LENGTH),
            )
        while (hints.size > MAX_HINTS) hints.remove(hints.keys.first())
    }

    @Synchronized
    fun onRemoved(key: String) {
        hints.remove(key)
    }

    @Synchronized
    fun clearNotifications() {
        hints.clear()
    }

    @Synchronized
    fun snapshot(): VpnCardSnapshot =
        VpnCardSnapshot(
            transportConnected = connected,
            notification = if (connected) hints.values.lastOrNull() else null,
        )

    private const val MAX_HINTS = 8
    private const val MAX_LENGTH = 160
}
