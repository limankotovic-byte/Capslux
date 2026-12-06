package dev.kapsula.island.service.reliability

import android.content.Context
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.data.SettingsRepository
import dev.kapsula.island.core.platform.PermissionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Точка входа надёжности при старте процесса (06 §5): посчитать запуск, поставить
 * периодический watchdog и следить за переключателем острова и разрешением службы.
 * Тяжёлую работу не делаем на главном потоке.
 */
object ReliabilityBootstrap {

    fun onProcessStart(
        context: Context,
        repository: SettingsRepository,
        scope: CoroutineScope,
    ) {
        val appContext = context.applicationContext
        ReliabilityWork.ensurePeriodic(appContext)
        scope.launch {
            ProcessStarts.record(appContext)
            val center = ReliabilityCenter(appContext)
            repository.settings.map { it.island.enabled }.distinctUntilChanged()
                .combine(PermissionStatus.observeAccessibility(appContext)) { enabled, allowed -> enabled to allowed }
                .catch { failure -> KapsulaLog.w(TAG, "не удалось наблюдать за состоянием острова", failure) }
                .collect { (enabled, allowed) -> center.sync(enabled, allowed) }
        }
    }

    private const val TAG = "KapsulaReliability"
}
