package dev.kapsula.island.service.reliability

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.data.SettingsRepository
import dev.kapsula.island.core.data.di.kapsulaDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Восстановление после перезагрузки и обновления (R-03, 06 §5): ставит watchdog
 * и пытается поднять foreground-сервис, пока системное событие позволяет запуск из фона.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        KapsulaLog.i(TAG, "системное событие $action — восстанавливаю надёжность")
        ReliabilityWork.ensurePeriodic(context)
        ReliabilityWork.enqueueStartup(context)
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    withTimeoutOrNull(READ_TIMEOUT_MS) {
                        val settings = SettingsRepository(appContext.kapsulaDataStore).current()
                        ReliabilityCenter(appContext).sync(settings.island.enabled)
                    }
                }.onFailure { failure ->
                    if (failure is CancellationException) throw failure
                    KapsulaLog.w(TAG, "не удалось восстановить foreground-сервис при запуске", failure)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "KapsulaBoot"
        const val READ_TIMEOUT_MS = 5_000L
    }
}
