package dev.kapsula.island.service.sources

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter

/** Приёмник одного действия: регистрируется динамически и снимается в [stop]. */
internal class ActionReceiver(
    private val context: Context,
    private val actions: List<String>,
    private val dataScheme: String? = null,
    private val onIntent: (Intent) -> Unit,
) {
    private var receiver: BroadcastReceiver? = null

    fun register() {
        if (receiver != null) return
        val newReceiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                onIntent(intent)
            }
        }
        val filter = IntentFilter().apply {
            actions.forEach(::addAction)
            dataScheme?.let(::addDataScheme)
        }
        context.registerReceiver(newReceiver, filter)
        receiver = newReceiver
    }

    fun unregister() {
        receiver?.let { runCatching { context.unregisterReceiver(it) } }
        receiver = null
    }
}
