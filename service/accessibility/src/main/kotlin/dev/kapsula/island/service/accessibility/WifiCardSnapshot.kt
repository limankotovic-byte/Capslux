package dev.kapsula.island.service.accessibility

import android.content.Context
import android.net.wifi.WifiManager

/** Connection facts, NOT an internet speed test. All values may be unavailable on OEM ROMs. */
internal data class WifiCardSnapshot(
    val ssid: String?,
    val rssiDbm: Int?,
    val frequencyMhz: Int?,
    val channel: Int?,
    val linkSpeedMbps: Int?,
    val txLinkSpeedMbps: Int?,
    val rxLinkSpeedMbps: Int?,
)

internal object WifiChannel {
    // IEEE 802.11 center frequencies and 5 MHz channel spacing.
    private const val CHANNEL_SPACING_MHZ = 5
    private const val TWO_GHZ_FIRST_FREQ = 2412
    private const val TWO_GHZ_LAST_FREQ = 2472
    private const val TWO_GHZ_OFFSET_FREQ = 2407
    private const val TWO_GHZ_CHANNEL_14_FREQ = 2484
    private const val TWO_GHZ_CHANNEL_14 = 14
    private const val FIVE_GHZ_FIRST_FREQ = 5000
    private const val FIVE_GHZ_LAST_FREQ = 5895
    private const val SIX_GHZ_SPECIAL_FREQ = 5935
    private const val SIX_GHZ_SPECIAL_CHANNEL = 2
    private const val SIX_GHZ_FIRST_FREQ = 5955
    private const val SIX_GHZ_LAST_FREQ = 7115
    private const val SIX_GHZ_OFFSET_FREQ = 5950
    private const val TWO_GHZ_BAND_LOW = 2400
    private const val TWO_GHZ_BAND_HIGH = 2500
    private const val SIX_GHZ_BAND_LOW = 5925
    private const val SIX_GHZ_BAND_HIGH = 7125

    private const val RSSI_EXCELLENT_DBM = -50
    private const val RSSI_GOOD_DBM = -60
    private const val RSSI_FAIR_DBM = -70
    private const val RSSI_WEAK_DBM = -80
    private const val QUALITY_EXCELLENT = 4
    private const val QUALITY_GOOD = 3
    private const val QUALITY_FAIR = 2
    private const val QUALITY_WEAK = 1
    private const val QUALITY_NONE = 0

    fun fromFrequency(frequencyMhz: Int): Int? = when (frequencyMhz) {
        in TWO_GHZ_FIRST_FREQ..TWO_GHZ_LAST_FREQ ->
            (frequencyMhz - TWO_GHZ_OFFSET_FREQ) / CHANNEL_SPACING_MHZ
        TWO_GHZ_CHANNEL_14_FREQ -> TWO_GHZ_CHANNEL_14
        in FIVE_GHZ_FIRST_FREQ..FIVE_GHZ_LAST_FREQ ->
            (frequencyMhz - FIVE_GHZ_FIRST_FREQ) / CHANNEL_SPACING_MHZ
        SIX_GHZ_SPECIAL_FREQ -> SIX_GHZ_SPECIAL_CHANNEL
        in SIX_GHZ_FIRST_FREQ..SIX_GHZ_LAST_FREQ ->
            (frequencyMhz - SIX_GHZ_OFFSET_FREQ) / CHANNEL_SPACING_MHZ
        else -> null
    }

    fun band(frequencyMhz: Int): String? = when (frequencyMhz) {
        in TWO_GHZ_BAND_LOW..TWO_GHZ_BAND_HIGH -> "2.4"
        in FIVE_GHZ_FIRST_FREQ..FIVE_GHZ_LAST_FREQ -> "5"
        in SIX_GHZ_BAND_LOW..SIX_GHZ_BAND_HIGH -> "6"
        else -> null
    }

    fun quality(rssiDbm: Int): Int = when {
        rssiDbm >= RSSI_EXCELLENT_DBM -> QUALITY_EXCELLENT
        rssiDbm >= RSSI_GOOD_DBM -> QUALITY_GOOD
        rssiDbm >= RSSI_FAIR_DBM -> QUALITY_FAIR
        rssiDbm >= RSSI_WEAK_DBM -> QUALITY_WEAK
        else -> QUALITY_NONE
    }

}

/**
 * Wi-Fi 5/6 link speed is the PHY negotiation rate, not measured throughput.
 * SSID/BSSID may be deliberately redacted without location access; never guess.
 */
internal class WifiCardReader(context: Context) {
    private companion object {
        const val WIFI_MIN_RSSI_DBM = -100
        const val WIFI_MAX_RSSI_DBM = -15
        const val MIN_VALID_METRIC = 0
    }

    private val manager = context.applicationContext.getSystemService(WifiManager::class.java)

    @Suppress("DEPRECATION")
    fun snapshot(): WifiCardSnapshot {
        val wifi = runCatching { manager?.connectionInfo }.getOrNull()
        val frequency = wifi?.frequency?.takeIf { it > MIN_VALID_METRIC }
        val rssi = wifi?.rssi?.takeIf { it in WIFI_MIN_RSSI_DBM..WIFI_MAX_RSSI_DBM }
        val ssid = wifi?.ssid?.trim('"')?.takeIf {
            it.isNotBlank() && it != "<unknown ssid>" && it != "0x"
        }
        val speed = wifi?.linkSpeed?.takeIf { it > MIN_VALID_METRIC }
        val rxSpeed = wifi?.rxLinkSpeedMbps?.takeIf { it > MIN_VALID_METRIC }
        val txSpeed = wifi?.txLinkSpeedMbps?.takeIf { it > MIN_VALID_METRIC }
        return WifiCardSnapshot(
            ssid = ssid,
            rssiDbm = rssi,
            frequencyMhz = frequency,
            channel = frequency?.let(WifiChannel::fromFrequency),
            linkSpeedMbps = speed,
            txLinkSpeedMbps = txSpeed,
            rxLinkSpeedMbps = rxSpeed,
        )
    }
}
