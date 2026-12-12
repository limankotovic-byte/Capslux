package dev.kapsula.island.di

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import dev.kapsula.island.core.model.KapsulaSettings
import android.content.Context
import android.util.Log
import dev.kapsula.island.core.common.log.LogEntry
import dev.kapsula.island.core.common.log.LogLevel
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.common.log.KapsulaLogger
import dev.kapsula.island.core.common.log.RingBufferLogger
import dev.kapsula.island.core.data.di.settingsRepository
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.service.reliability.ReliabilityCenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Ручной DI-контейнер (06 §1). Сервисы этапов 1–5 получают зависимости отсюда.
 */
class AppContainer(context: Context) {

    /** Скоуп жизни процесса: фоновая работа репозиториев и будущих сервисов. */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val logger: KapsulaLogger = RingBufferLogger(
        sink = AndroidLogSink,
        redact = context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE == 0,
    )

    init {
        // Сервисы (доступность, уведомления, источники) стартуют в этом же процессе
        // и пишут в общий журнал — значит, видят тот же буфер и вывод в logcat.
        KapsulaLog.logger = logger
    }

    val settingsRepository = context.settingsRepository

    /** Атомарные правки настроек для UI (06 §4): запись уходит в фоновый скоуп. */
    private val writes = kotlinx.coroutines.sync.Mutex()
    val settingsUpdater = object : SettingsUpdater {
        override fun update(transform: (KapsulaSettings) -> KapsulaSettings) {
            applicationScope.launch(Dispatchers.Main.immediate) {
                runCatching { commit(transform) }.onFailure { logger.e("Settings", "write", it) }
            }
        }

        override suspend fun commit(transform: (KapsulaSettings) -> KapsulaSettings): KapsulaSettings =
            writes.withLock {
                withContext(Dispatchers.Default) { settingsRepository.update(transform) }
            }
    }

    /** Синхронизатор надёжности и история смертей процесса (06 §3.5). */
    val reliability = ReliabilityCenter(context)
}

/** Мост ring-buffer → android.util.Log: ядро про Android SDK не знает. */
internal object AndroidLogSink : RingBufferLogger.Sink {
    override fun log(entry: LogEntry) {
        val priority =
            when (entry.level) {
                LogLevel.DEBUG -> Log.DEBUG
                LogLevel.INFO -> Log.INFO
                LogLevel.WARN -> Log.WARN
                LogLevel.ERROR -> Log.ERROR
            }
        val errorText = entry.error?.let { Log.getStackTraceString(it) }.orEmpty()
        Log.println(priority, "Kapsula.${entry.tag}", entry.message + errorText)
    }
}
