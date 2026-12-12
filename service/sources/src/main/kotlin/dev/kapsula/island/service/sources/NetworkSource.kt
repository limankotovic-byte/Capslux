package dev.kapsula.island.service.sources

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TetheringInterface
import android.net.TetheringManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import dev.kapsula.island.core.common.event.VpnCardStore
import java.util.concurrent.Executor

/**
 * Сеть и сигнал (05 §1): Wi-Fi вкл/выкл, режим полёта, точка доступа, VPN, нет сигнала.
 * Имя Wi-Fi сети показывается только если выдано разрешение на геолокацию (07 §1).
 */
class NetworkSource(
    private val context: Context,
    private val publisher: AlertPublisher,
) : EventSource {

    override val id: String = "network"

    private var wifiInitialized = false

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            // Первый колбэк отдаёт текущее состояние при подписке — это не событие.
            if (!wifiInitialized) {
                wifiInitialized = true
                return
            }
            publisher.publish(kind = Signals.wifiConnected.kind, value = wifiName())
        }

        override fun onLost(network: Network) {
            if (!wifiInitialized) {
                wifiInitialized = true
                return
            }
            publisher.publish(kind = Signals.wifiDisconnected.kind)
        }
    }

    private val vpnNetworks = mutableSetOf<Network>()
    private val vpnCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val first = synchronized(vpnNetworks) {
                val wasEmpty = vpnNetworks.isEmpty()
                vpnNetworks.add(network)
                VpnCardStore.setVpnTransportConnected(true)
                wasEmpty
            }
            if (first) publisher.publish(kind = Signals.vpnConnected.kind)
        }

        override fun onLost(network: Network) {
            val last = synchronized(vpnNetworks) {
                val wasPresent = vpnNetworks.remove(network)
                val none = vpnNetworks.isEmpty()
                VpnCardStore.setVpnTransportConnected(!none)
                wasPresent && none
            }
            if (last) publisher.publish(kind = Signals.vpnDisconnected.kind)
        }
    }

    private val airplaneReceiver = ActionReceiver(context, listOf(Intent.ACTION_AIRPLANE_MODE_CHANGED)) { intent ->
        val on = intent.getBooleanExtra(EXTRA_AIRPLANE_STATE, false)
        publisher.publish(kind = if (on) Signals.airplaneEnabled.kind else Signals.airplaneDisabled.kind)
    }

    private var tetheringActive = false

    private val tetheringCallback = object : TetheringManager.TetheringEventCallback {
        override fun onTetheredInterfacesChanged(interfaces: MutableSet<TetheringInterface>) {
            val active = interfaces.isNotEmpty()
            if (active == tetheringActive) return
            tetheringActive = active
            publisher.publish(kind = if (active) Signals.hotspotEnabled.kind else Signals.hotspotDisabled.kind)
        }
    }

    private var tetheringManager: TetheringManager? = null
    private var telephonyManager: TelephonyManager? = null
    private var telephonyCallback: TelephonyCallback? = null

    override fun start() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        wifiInitialized = false
        airplaneReceiver.register()
        runCatching {
            connectivity?.registerNetworkCallback(wifiRequest(), wifiCallback)
            connectivity?.registerNetworkCallback(vpnRequest(), vpnCallback)
        }.onFailure { Log.w(TAG, "сетевые колбэки недоступны: ${it.javaClass.simpleName}") }

        runCatching {
            val manager = context.getSystemService(TetheringManager::class.java)
            manager?.registerTetheringEventCallback(mainExecutor(), tetheringCallback)
            tetheringManager = manager
        }.onFailure { Log.w(TAG, "точка доступа недоступна: ${it.javaClass.simpleName}") }

        observeSignal()
    }

    override fun stop() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        runCatching {
            connectivity?.unregisterNetworkCallback(wifiCallback)
        }
        runCatching {
            connectivity?.unregisterNetworkCallback(vpnCallback)
        }
        airplaneReceiver.unregister()
        tetheringManager?.let { manager ->
            runCatching { manager.unregisterTetheringEventCallback(tetheringCallback) }
        }
        tetheringManager = null
        telephonyCallback?.let { callback ->
            telephonyManager?.let { manager -> runCatching { manager.unregisterTelephonyCallback(callback) } }
        }
        telephonyCallback = null
        telephonyManager = null
        synchronized(vpnNetworks) { vpnNetworks.clear() }
        VpnCardStore.setVpnTransportConnected(false)
    }

    /** Нет сигнала: слушаем состояние сотовой службы; без READ_PHONE_STATE колбэк не выдаётся. */
    private fun observeSignal() {
        runCatching {
            val manager = context.getSystemService(TelephonyManager::class.java) ?: return
            val callback = object : TelephonyCallback(), TelephonyCallback.ServiceStateListener {
                override fun onServiceStateChanged(serviceState: android.telephony.ServiceState) {
                    if (serviceState.state == android.telephony.ServiceState.STATE_OUT_OF_SERVICE) {
                        publisher.publish(kind = Signals.noSignal.kind)
                    }
                }
            }
            manager.registerTelephonyCallback(mainExecutor(), callback)
            telephonyManager = manager
            telephonyCallback = callback
        }.onFailure { Log.w(TAG, "состояние сигнала недоступно: ${it.javaClass.simpleName}") }
    }

    private fun wifiName(): String {
        // Connectivity remains observable even when the user declines location access.
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) return ""
        return runCatching {
            val manager = context.getSystemService(android.net.wifi.WifiManager::class.java)
            manager?.connectionInfo?.ssid?.trim('"')?.takeIf {
                it.isNotBlank() && it != UNKNOWN_SSID && it != "0x"
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun wifiRequest(): NetworkRequest = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        .build()

    /** VPN-транспорт без INTERNET: иначе колбэк придёт и на обычную сеть. */
    private fun vpnRequest(): NetworkRequest = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        .build()

    private fun mainExecutor(): Executor = context.mainExecutor

    private companion object {
        const val TAG = "KapsulaNetworkSource"
        const val EXTRA_AIRPLANE_STATE = "state"
        const val UNKNOWN_SSID = "<unknown ssid>"
    }
}
