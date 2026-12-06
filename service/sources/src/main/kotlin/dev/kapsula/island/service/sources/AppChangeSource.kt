package dev.kapsula.island.service.sources

import android.content.Context
import android.content.Intent

/**
 * Приложения (05 §1): установка и удаление приложений.
 * Обновления того же приложения (замена) не показываются.
 */
class AppChangeSource(
    private val context: Context,
    private val publisher: AlertPublisher,
) : EventSource {

    override val id: String = "apps"

    private val receiver = ActionReceiver(
        context = context,
        actions = listOf(Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REMOVED),
        dataScheme = SCHEME_PACKAGE,
    ) { intent ->
        handle(intent)
    }

    override fun start() {
        receiver.register()
    }

    override fun stop() {
        receiver.unregister()
    }

    private fun handle(intent: Intent) {
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
        val packageName = intent.data?.schemeSpecificPart ?: return
        val signal = if (intent.action == Intent.ACTION_PACKAGE_ADDED) {
            Signals.appInstalled
        } else {
            Signals.appRemoved
        }
        publisher.publish(kind = signal.kind, value = appLabel(packageName))
    }

    private fun appLabel(packageName: String): String = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(packageName)

    private companion object {
        const val SCHEME_PACKAGE = "package"
    }
}
