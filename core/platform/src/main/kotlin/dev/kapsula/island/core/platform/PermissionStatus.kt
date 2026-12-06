package dev.kapsula.island.core.platform

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Статус разрешений и системных доступов (07 §4–5). Один источник правды для
 * онбординга, экрана «Разрешения» и бейджа «нужно разрешение» у строк оповещений.
 *
 * Ничего не запрашивает — только читает состояние; запросы живут в UI.
 */
object PermissionStatus {

    /** Полное имя класса службы доступности (совпадает с манифестом `service:accessibility`). */
    private const val ACCESSIBILITY_CLASS =
        "dev.kapsula.island.service.accessibility.KapsulaAccessibilityService"

    /** Полное имя класса прослушивателя уведомлений (манифест `service:listener`). */
    private const val LISTENER_CLASS =
        "dev.kapsula.island.service.listener.KapsulaNotificationListener"

    /** Ключ системной настройки со списком включённых прослушивателей уведомлений. */
    private const val SETTING_NOTIFICATION_LISTENERS = "enabled_notification_listeners"

    fun accessibilityEnabled(context: Context): Boolean =
        isComponentEnabled(context, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, ACCESSIBILITY_CLASS)

    /** Службу могут выключить в системных настройках, пока Activity неактивна. */
    fun observeAccessibility(context: Context): Flow<Boolean> =
        callbackFlow {
            val appContext = context.applicationContext
            val resolver = appContext.contentResolver
            val observer =
                object : ContentObserver(null) {
                    override fun onChange(selfChange: Boolean) {
                        trySend(accessibilityEnabled(appContext))
                    }
                }
            resolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
                false,
                observer,
            )
            trySend(accessibilityEnabled(appContext))
            awaitClose { resolver.unregisterContentObserver(observer) }
        }.distinctUntilChanged()

    fun notificationListenerEnabled(context: Context): Boolean =
        isComponentEnabled(context, SETTING_NOTIFICATION_LISTENERS, LISTENER_CLASS)

    /** POST_NOTIFICATIONS (Android 13+, 07 §4). Без него служба работает, но уведомление невидимо. */
    fun notificationsGranted(context: Context): Boolean =
        runtimeGranted(context, Manifest.permission.POST_NOTIFICATIONS)

    /** Оптимизация батареи отключена для приложения — иначе OEM может закрыть службу (07 §4). */
    fun batteryOptimizationIgnored(context: Context): Boolean {
        val power = context.getSystemService(PowerManager::class.java) ?: return false
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** «Не беспокоить» и режим звонка (07 §1). */
    fun notificationPolicyGranted(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.isNotificationPolicyAccessGranted
    }

    fun runtimeGranted(
        context: Context,
        permission: String,
    ): Boolean = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /** Разрешение на уведомления запрашивается только на Android 13 и новее. */
    fun notificationsRuntimeRequired(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private fun isComponentEnabled(
        context: Context,
        setting: String,
        className: String,
    ): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, setting) ?: return false
        val expected = ComponentName(context.packageName, className)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
    }
}
