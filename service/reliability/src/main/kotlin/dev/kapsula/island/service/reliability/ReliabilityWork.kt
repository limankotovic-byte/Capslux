package dev.kapsula.island.service.reliability

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.data.SettingsRepository
import dev.kapsula.island.core.data.di.kapsulaDataStore
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Watchdog острова (06 §3.5, R-02): периодически сверяет желаемое состояние службы
 * с фактическим, поднимает foreground-сервис и сообщает, если остров замолчал.
 *
 * Службу доступности переподключает Android; работа не может выдать разрешение
 * или принудительно запустить службу. Момент проверки определяет WorkManager.
 */
class WatchdogWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val center = ReliabilityCenter(context)
        val enabled =
            runCatching { SettingsRepository(context.kapsulaDataStore).current().island.enabled }.getOrElse { failure ->
                if (failure is CancellationException) throw failure
                KapsulaLog.w(TAG, "watchdog не прочитал настройки", failure)
                return Result.retry()
            }
        center.sync(enabled)
        val snapshot = center.snapshot(enabled)
        KapsulaLog.d(
            TAG,
            "watchdog: остров=${snapshot.status}, " +
                "keep-alive=${snapshot.keepAliveRunning}, возраст отметки=${snapshot.heartbeatAgeMs}",
        )
        when (snapshot.status) {
            IslandServiceStatus.NOT_RESPONDING -> notifyStopped(context)
            IslandServiceStatus.CONNECTING -> ReliabilityWork.enqueueConnectionCheck(context)
            else -> ReliabilityNotifications.dismissAlert(context)
        }
        return Result.success()
    }

    /** Подсказка «остров остановился»: не чаще раза в полчаса, только с разрешением. */
    private fun notifyStopped(context: Context) {
        if (!ReliabilityNotifications.canNotify(context)) return
        val now = System.currentTimeMillis()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (now - prefs.getLong(KEY_LAST_ALERT, 0L) < ALERT_INTERVAL_MS) return
        val manager = NotificationManagerCompat.from(context)
        runCatching {
            manager.notify(
                ReliabilityNotifications.ALERT_NOTIFICATION_ID,
                ReliabilityNotifications.alertNotification(
                    context = context,
                    title = context.getString(R.string.reliability_alert_title),
                    text = context.getString(R.string.reliability_alert_text),
                ),
            )
        }.onSuccess {
            prefs.edit().putLong(KEY_LAST_ALERT, now).apply()
            KapsulaLog.w(TAG, "служба доступности включена, но остров не отвечает")
        }.onFailure { failure ->
            KapsulaLog.w(TAG, "не удалось показать подсказку", failure)
        }
    }

    companion object {
        private const val TAG = "KapsulaWatchdog"
        private const val PREFS_NAME = "kapsula_watchdog"
        private const val KEY_LAST_ALERT = "last_alert_ms"
        private const val ALERT_INTERVAL_MS = 30 * 60 * 1000L
    }
}

/**
 * Постановка работ watchdog (06 §3.5): периодическая 15 мин с flex 5 мин и разовая
 * после загрузки/обновления с задержкой 30–90 с (берём 60 с — середина диапазона).
 */
object ReliabilityWork {

    const val PERIODIC_NAME = "kapsula_watchdog"
    const val STARTUP_NAME = "kapsula_watchdog_startup"
    const val NOW_NAME = "kapsula_watchdog_now"
    private const val CONNECTION_NAME = "kapsula_watchdog_connection"

    private const val PERIOD_MINUTES = 15L
    private const val FLEX_MINUTES = 5L
    private const val STARTUP_DELAY_SECONDS = 60L

    fun ensurePeriodic(context: Context) {
        val request =
            PeriodicWorkRequest
                .Builder(WatchdogWorker::class.java, PERIOD_MINUTES, TimeUnit.MINUTES, FLEX_MINUTES, TimeUnit.MINUTES)
                .build()
        runCatching {
            WorkManager
                .getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }.onFailure { failure -> KapsulaLog.w(TAG, "не удалось поставить периодический watchdog", failure) }
    }

    /** Разовый запуск после загрузки или обновления приложения. */
    fun enqueueStartup(context: Context) {
        val request =
            OneTimeWorkRequestBuilder<WatchdogWorker>()
                .setInitialDelay(STARTUP_DELAY_SECONDS, TimeUnit.SECONDS)
                .build()
        enqueue(context, STARTUP_NAME, request)
    }

    /** Повторяем проверку после отведённого Android времени на подключение службы. */
    internal fun enqueueConnectionCheck(context: Context) {
        val request =
            OneTimeWorkRequestBuilder<WatchdogWorker>()
                .setInitialDelay(ReliabilityMath.CONNECTION_GRACE_MS, TimeUnit.MILLISECONDS)
                .build()
        enqueue(context, CONNECTION_NAME, request, ExistingWorkPolicy.KEEP)
    }

    /** Проверка без начальной задержки — кнопка «Исправить». */
    fun enqueueNow(context: Context): Boolean =
        enqueue(context, NOW_NAME, OneTimeWorkRequestBuilder<WatchdogWorker>().build())

    private fun enqueue(
        context: Context,
        name: String,
        request: androidx.work.OneTimeWorkRequest,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE,
    ): Boolean =
        runCatching {
            WorkManager
                .getInstance(context.applicationContext)
                .enqueueUniqueWork(name, policy, request)
            true
        }.getOrElse { failure ->
            KapsulaLog.w(TAG, "не удалось поставить watchdog «$name»", failure)
            false
        }

    private const val TAG = "KapsulaWatchdog"
}
