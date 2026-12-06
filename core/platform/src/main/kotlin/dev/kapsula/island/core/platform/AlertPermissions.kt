package dev.kapsula.island.core.platform

import android.Manifest
import android.content.Context
import dev.kapsula.island.core.model.AlertPermission

/**
 * Проверка разрешений конкретного оповещения (07 §1, `AlertPermission`).
 * Отделено от [PermissionStatus], чтобы карта «оповещение → доступ» жила рядом
 * с моделью каталога, а не с общими системными проверками.
 */
object AlertPermissions {

    /** Выдано ли разрешение, нужное оповещению; null — оповещение не требует доступа. */
    fun granted(
        context: Context,
        permission: AlertPermission?,
    ): Boolean =
        when (permission) {
            null -> true
            AlertPermission.FINE_LOCATION -> runtimeOrSystem(context, Manifest.permission.ACCESS_FINE_LOCATION)
            AlertPermission.BLUETOOTH_CONNECT -> runtimeOrSystem(context, Manifest.permission.BLUETOOTH_CONNECT)
            AlertPermission.READ_MEDIA_IMAGES -> runtimeOrSystem(context, Manifest.permission.READ_MEDIA_IMAGES)
            // «Нет сигнала» слушает TelephonyCallback: нужен READ_PHONE_STATE, не CALL_PHONE.
            AlertPermission.PHONE_STATE -> runtimeOrSystem(context, Manifest.permission.READ_PHONE_STATE)
            AlertPermission.NOTIFICATION_POLICY -> PermissionStatus.notificationPolicyGranted(context)
        }

    /** Разрешение рантайма для запроса из UI, либо null, если запрашивается системный экран. */
    fun runtimePermissionFor(permission: AlertPermission?): String? =
        when (permission) {
            AlertPermission.FINE_LOCATION -> Manifest.permission.ACCESS_FINE_LOCATION
            AlertPermission.BLUETOOTH_CONNECT -> Manifest.permission.BLUETOOTH_CONNECT
            AlertPermission.READ_MEDIA_IMAGES -> Manifest.permission.READ_MEDIA_IMAGES
            AlertPermission.PHONE_STATE -> Manifest.permission.READ_PHONE_STATE
            else -> null
        }

    private fun runtimeOrSystem(
        context: Context,
        permission: String,
    ): Boolean = PermissionStatus.runtimeGranted(context, permission)
}
