package dev.kapsula.island.service.reliability

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import android.os.SystemClock
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.platform.PermissionIntents
import dev.kapsula.island.core.platform.PermissionStatus

/**
 * Синхронизатор «желаемое ⇄ фактическое» (06 §5) и источник данных для «Центра
 * надёжности»: сверяет настройки с реальным состоянием службы, поднимает или гасит
 * foreground-сервис и читает причины смертей процесса.
 */
class ReliabilityCenter(
    context: Context,
) {
    private val appContext: Context = context.applicationContext

    /** Привести фактическое состояние к желаемому (06 §5: ReliabilityCenter.sync). */
    fun sync(
        islandEnabled: Boolean,
        accessibilityEnabled: Boolean = PermissionStatus.accessibilityEnabled(appContext),
    ) {
        if (!ReliabilityMath.shouldKeepAlive(islandEnabled, accessibilityEnabled)) {
            if (KeepAliveService.stop(appContext)) {
                KapsulaLog.i(TAG, "остров выключен — останавливаю foreground-сервис")
            }
            ReliabilityNotifications.dismissAlert(appContext)
        } else if (!KeepAliveService.isRunning && KeepAliveService.start(appContext)) {
            KapsulaLog.i(TAG, "остров включён — запрошен запуск foreground-сервиса")
        }
    }

    /** Снимок фактического состояния для экрана «Центр надёжности». */
    fun snapshot(
        islandEnabled: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): ReliabilitySnapshot {
        val accessibility = PermissionStatus.accessibilityEnabled(appContext)
        val age = HeartbeatRecorder.ageMs()
        val processAge = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()
        return ReliabilitySnapshot(
            status = ReliabilityMath.islandStatus(islandEnabled, accessibility, age, processAge),
            accessibilityEnabled = accessibility,
            keepAliveRunning = KeepAliveService.isRunning,
            heartbeatAgeMs = age,
            starts24h = ProcessStarts.count(appContext, nowMs),
            exits = readExits(appContext, nowMs),
        )
    }

    /** Служба подключилась и получила настройки: убираем старую подсказку об остановке. */
    fun islandConnected() {
        ReliabilityNotifications.dismissAlert(appContext)
        sync(islandEnabled = true)
    }

    /**
     * «Исправить» (06 §3.5): восстановить то, что можно восстановить без пользователя.
     * Настройки доступности и оптимизацию батареи открывает UI — из фона их не показать.
     *
     * @return подсказка о результате или нужном действии.
     */
    fun fix(islandEnabled: Boolean): String {
        val result =
            when {
                !islandEnabled -> appContext.getString(R.string.reliability_fix_enable_island)
                !PermissionStatus.accessibilityEnabled(appContext) ->
                    appContext.getString(R.string.reliability_fix_enable_accessibility)
                else -> {
                    sync(islandEnabled = true)
                    if (ReliabilityWork.enqueueNow(appContext)) {
                        appContext.getString(R.string.reliability_fix_queued)
                    } else {
                        appContext.getString(R.string.reliability_fix_not_scheduled)
                    }
                }
            }
        KapsulaLog.i(TAG, "исправление: $result")
        return result
    }

    /** Экран системных настроек батареи: OEM-ограничения видны только там (07 §4). */
    fun openBatterySettings(): Boolean =
        runCatching {
            appContext.startActivity(PermissionIntents.batteryOptimizationSettings())
            true
        }.getOrElse { failure ->
            KapsulaLog.w(TAG, "не удалось открыть настройки батареи", failure)
            false
        }

    private companion object {
        const val TAG = "KapsulaReliability"
        const val MAX_EXITS = 20

        /** Причины смертей процесса за всё время, что помнит система (R-05). */
        fun readExits(
            context: Context,
            nowMs: Long,
        ): List<ProcessExit> {
            val reasons = readReasons(context) ?: return emptyList()
            return reasons.map { info ->
                ProcessExit(
                    atMs = info.timestamp,
                    reasonCode = info.reason,
                    label = ExitReasons.label(context, info.reason),
                    unexpected = ExitReasons.isUnexpected(info.reason),
                )
            }.filter { ReliabilityMath.isWithinDay(it.atMs, nowMs) }.sortedByDescending(ProcessExit::atMs)
        }

        private fun readReasons(context: Context): List<android.app.ApplicationExitInfo>? {
            val manager = context.getSystemService(ActivityManager::class.java) ?: return null
            return runCatching {
                manager.getHistoricalProcessExitReasons(context.packageName, 0, MAX_EXITS)
            }.onFailure { failure ->
                KapsulaLog.w(TAG, "история смертей процесса недоступна", failure)
            }.getOrNull()
        }
    }
}
