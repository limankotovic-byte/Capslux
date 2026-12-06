package dev.kapsula.island.service.reliability

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.kapsula.island.core.common.log.KapsulaLog

/**
 * Foreground-сервис острова (06 §3.5): держит процесс живым, пока остров включён,
 * и служит «якорем» для watchdog. Тип `specialUse` — потому что оверлей рисуется
 * службой доступности, а не активностью (07 §4).
 *
 * Ничего не делает сам: вся работа — у службы доступности; здесь только состояние
 * и постоянное уведомление, без которого система снимет сервис.
 */
class KeepAliveService : Service() {

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (!isRunning) {
            if (!startForegroundCompat()) {
                stopSelf(startId)
                return START_NOT_STICKY
            }
            isRunning = true
            KapsulaLog.i(TAG, "foreground-сервис запущен")
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        KapsulaLog.i(TAG, "foreground-сервис остановлен")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat(): Boolean =
        runCatching {
            ServiceCompat.startForeground(
                this,
                ReliabilityNotifications.SERVICE_NOTIFICATION_ID,
                ReliabilityNotifications.serviceNotification(this),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
            true
        }.getOrElse { failure ->
            KapsulaLog.w(TAG, "не удалось перевести сервис в foreground", failure)
            false
        }

    companion object {
        private const val TAG = "KapsulaKeepAlive"

        @Volatile
        var isRunning: Boolean = false
            private set

        /** Open only the foreground status channel; recovery alerts remain independent. */
        fun notificationSettings(context: Context): Intent {
            ReliabilityNotifications.ensureChannel(context)
            return Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, ReliabilityNotifications.SERVICE_CHANNEL_ID)
        }

        /** Запуск без падений: фон-сервис может быть запрещён политикой устройства. */
        fun start(context: Context): Boolean =
            runCatching {
                ContextCompat.startForegroundService(
                    context.applicationContext,
                    Intent(context.applicationContext, KeepAliveService::class.java),
                ) != null
            }.getOrElse { failure ->
                KapsulaLog.w(TAG, "не удалось запустить foreground-сервис", failure)
                false
            }

        fun stop(context: Context): Boolean =
            runCatching {
                context.applicationContext.stopService(Intent(context.applicationContext, KeepAliveService::class.java))
            }.getOrDefault(false)
    }
}
