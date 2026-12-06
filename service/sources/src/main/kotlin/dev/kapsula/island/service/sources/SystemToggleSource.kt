package dev.kapsula.island.service.sources

import android.content.Context
import android.location.LocationManager
import android.nfc.NfcManager
import android.nfc.NfcAdapter
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.telephony.SubscriptionManager
import android.util.Log
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AlertDescriptor

/** Observe stable user-facing switch states, not network availability or GPS usage. */
class SystemToggleSource(
    private val context: Context,
    private val publisher: AlertPublisher,
) : EventSource {
    override val id = "system_toggles"

    private val nfc = ToggleEdge()
    private val location = ToggleEdge()
    private val data = ToggleEdge()
    private var manager: TelephonyManager? = null

    private val nfcReceiver = ActionReceiver(context, listOf(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)) { intent ->
        when (intent.getIntExtra(NfcAdapter.EXTRA_ADAPTER_STATE, -1)) {
            NfcAdapter.STATE_ON -> publish(nfc, true, AlertCatalog.NFC_ENABLED, AlertCatalog.NFC_DISABLED)
            NfcAdapter.STATE_OFF -> publish(nfc, false, AlertCatalog.NFC_ENABLED, AlertCatalog.NFC_DISABLED)
        }
    }

    private val locationReceiver = ActionReceiver(context, listOf(LocationManager.MODE_CHANGED_ACTION)) {
        readLocation()?.let { publish(location, it, AlertCatalog.LOCATION_ENABLED, AlertCatalog.LOCATION_DISABLED) }
    }

    private val dataCallback = object : TelephonyCallback(), TelephonyCallback.UserMobileDataStateListener {
        override fun onUserMobileDataStateChanged(enabled: Boolean) {
            publish(data, enabled, AlertCatalog.MOBILE_DATA_ENABLED, AlertCatalog.MOBILE_DATA_DISABLED)
        }
    }

    private val subscriptionReceiver = ActionReceiver(
        context, listOf("android.intent.action.ACTION_DEFAULT_DATA_SUBSCRIPTION_CHANGED"),
    ) { observeData() }

    override fun start() {
        val nfcAdapter = runCatching { context.getSystemService(NfcManager::class.java)?.defaultAdapter }
        nfc.seed(nfcAdapter.getOrNull()?.isEnabled)
        location.seed(readLocation())
        runCatching { nfcReceiver.register() }.onFailure { Log.w(TAG, "NFC observer unavailable", it) }
        runCatching { locationReceiver.register() }.onFailure { Log.w(TAG, "Location observer unavailable", it) }
        runCatching { subscriptionReceiver.register() }
        observeData()
    }

    private fun readLocation(): Boolean? =
        runCatching { context.getSystemService(LocationManager::class.java)?.isLocationEnabled }.getOrNull()

    private fun observeData() {
        manager?.let { runCatching { it.unregisterTelephonyCallback(dataCallback) } }
        manager = null
        data.seed(null)
        runCatching {
            val base = context.getSystemService(TelephonyManager::class.java) ?: return
            val subId = SubscriptionManager.getDefaultDataSubscriptionId()
            if (!SubscriptionManager.isValidSubscriptionId(subId)) return
            val current = base.createForSubscriptionId(subId)
            data.seed(runCatching { current.isDataEnabled }.getOrNull())
            current.registerTelephonyCallback(context.mainExecutor, dataCallback)
            manager = current
        }.onFailure { Log.w(TAG, "Mobile data observer unavailable", it) }
    }

    override fun stop() {
        nfcReceiver.unregister()
        locationReceiver.unregister()
        subscriptionReceiver.unregister()
        manager?.let { runCatching { it.unregisterTelephonyCallback(dataCallback) } }
        manager = null
        nfc.seed(null)
        location.seed(null)
        data.seed(null)
    }

    private fun publish(edge: ToggleEdge, enabled: Boolean, on: AlertDescriptor, off: AlertDescriptor) {
        if (edge.changed(enabled)) publisher.publish(
            kind = if (enabled) on.kind else off.kind,
            active = enabled,
        )
    }

    private companion object {
        const val TAG = "KapsulaSystemToggles"
    }
}

/** The first snapshot is not an event; repeats and transitional states never duplicate alerts. */
internal class ToggleEdge {
    private var previous: Boolean? = null

    fun seed(value: Boolean?) {
        previous = value
    }

    fun changed(value: Boolean): Boolean {
        val old = previous
        previous = value
        return old != null && old != value
    }
}
