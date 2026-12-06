package dev.kapsula.island.service.reliability

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.kapsula.island.core.platform.PermissionStatus

/**
 * Уведомления надёжности (06 §3.5, 07 §4): постоянное уведомление foreground-сервиса
 * и подсказка «Остров остановился». Каналы статуса и восстановления разделены.
 */
internal object ReliabilityNotifications {

    const val CHANNEL_ID = "kapsula_reliability"
    const val SERVICE_CHANNEL_ID = "capslux_running_status"
    const val SERVICE_NOTIFICATION_ID = 1001
    const val ALERT_NOTIFICATION_ID = 1002

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val name = context.getString(R.string.reliability_channel_name)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_LOW).apply {
                    description = context.getString(R.string.reliability_channel_description)
                    setShowBadge(false)
                },
            )
        }
        if (manager.getNotificationChannel(SERVICE_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    SERVICE_CHANNEL_ID,
                    context.getString(R.string.reliability_service_title),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { setShowBadge(false) },
            )
        }
    }

    /** Постоянное уведомление службы: без него foreground-сервис система снимет. */
    fun serviceNotification(context: Context): Notification {
        ensureChannel(context)
        val connected = PermissionStatus.accessibilityEnabled(context)
        return base(context, SERVICE_CHANNEL_ID)
            .setContentTitle(context.getString(R.string.reliability_service_title))
            .setContentText(
                context.getString(
                    if (connected) {
                        R.string.reliability_service_connected
                    } else {
                        R.string.reliability_service_disconnected
                    },
                ),
            )
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    /** Подсказка, когда остров перестал отвечать: открывает приложение. */
    fun alertNotification(
        context: Context,
        title: String,
        text: String,
    ): Notification {
        ensureChannel(context)
        return base(context)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(launchIntent(context))
            .build()
    }

    fun canNotify(context: Context): Boolean = PermissionStatus.notificationsGranted(context)

    fun dismissAlert(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(ALERT_NOTIFICATION_ID)
    }

    private fun base(context: Context, channelId: String = CHANNEL_ID): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)

    private fun launchIntent(context: Context): PendingIntent {
        val intent =
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            REQUEST_LAUNCH,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private const val REQUEST_LAUNCH = 41
}
