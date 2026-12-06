package dev.kapsula.island.feature.about

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.kapsula.island.core.platform.update.UpdateCheck
import dev.kapsula.island.core.platform.update.UpdateClient
import dev.kapsula.island.core.platform.update.UpdateChannel
import dev.kapsula.island.core.platform.update.UpdateConfig
import java.util.concurrent.TimeUnit

private const val UPDATE_PREFS = "kapslux_updates"
private const val KEY_NOTIFIED_VERSION = "notified_version"
private const val UPDATE_CHANNEL = "kapslux_releases"
private const val UPDATE_NOTIFICATION_ID = 7031
private const val DEFAULT_INTERVAL_HOURS = 24L

object UpdateMonitoring {
    private const val ENABLED = "enabled"
    private const val INTERVAL = "interval_hours"
    private val intervals = setOf(12L, 24L, 72L, 168L)
    private const val WORK = "kapslux_release_monitor"
    fun enabled(context: Context): Boolean =
        UpdateConfig.isConfigured && !UpdateChannel.isStoreManaged(context) &&
            context.getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, false)

    fun intervalHours(context: Context): Long =
        context.getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE)
            .getLong(INTERVAL, DEFAULT_INTERVAL_HOURS).takeIf { it in intervals } ?: DEFAULT_INTERVAL_HOURS

    fun setInterval(context: Context, hours: Long) {
        require(hours in intervals)
        context.getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE).edit().putLong(INTERVAL, hours).apply()
        if (enabled(context)) setEnabled(context, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, enabled).apply()
        sync(context, ExistingPeriodicWorkPolicy.UPDATE)
    }

    /** Reconcile the saved choice and current installer on startup or after an update. */
    fun sync(context: Context) = sync(context, ExistingPeriodicWorkPolicy.KEEP)

    private fun sync(context: Context, policy: ExistingPeriodicWorkPolicy) {
        val manager = WorkManager.getInstance(context)
        if (enabled(context)) {
            val request = PeriodicWorkRequestBuilder<ReleaseMonitorWorker>(intervalHours(context), TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .build()
            manager.enqueueUniquePeriodicWork(WORK, policy, request)
        } else {
            manager.cancelUniqueWork(WORK)
            context.getSystemService(NotificationManager::class.java)?.cancel(UPDATE_NOTIFICATION_ID)
        }
    }
}

class ReleaseMonitorWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!UpdateConfig.isConfigured || !UpdateMonitoring.enabled(context)) return Result.success()
        val check = UpdateClient(installedVersion(context)).check()
        if (check is UpdateCheck.Available && UpdateMonitoring.enabled(context)) {
            notifyUpdate(context, check.info.version)
        }
        return Result.success()
    }

    /** Показывает уведомление о новой версии один раз на версию; повторные проверки молчат. */
    private fun notifyUpdate(context: Context, version: String) {
        val prefs = context.getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE)
        val manager = context.getSystemService(NotificationManager::class.java)
        val alreadyNotified = prefs.getString(KEY_NOTIFIED_VERSION, null) == version
        if (alreadyNotified || manager == null || !manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel(
                UPDATE_CHANNEL,
                context.getString(R.string.about_update_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val builder = NotificationCompat.Builder(context, UPDATE_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.about_update_channel))
            .setContentText(context.getString(R.string.about_update_notice, version))
            .setAutoCancel(true)
        if (launch != null) {
            builder.setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    launch,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        }
        runCatching { manager.notify(UPDATE_NOTIFICATION_ID, builder.build()) }.onSuccess {
            prefs.edit().putString(KEY_NOTIFIED_VERSION, version).apply()
        }
    }
}
