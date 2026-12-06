package dev.kapsula.island.service.actions

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Process
import android.provider.Settings

/**
 * Действия с железом и приложениями (09 Этап 4): фонарик,
 * Wi-Fi, Bluetooth, запуск приложения и ярлыка, открытие системных экранов.
 *
 * Где система запрещает приложению менять состояние напрямую (Wi-Fi и Bluetooth),
 * открывается соответствующая
 * системная панель — предсказуемый результат вместо «тихо ничего не произошло».
 */
internal class DeviceActions(private val service: AccessibilityService) {

    private val cameraManager: CameraManager? = service.getSystemService(CameraManager::class.java)
    private var torchOn = false

    /** Фонарик: переключаем вспышку камеры, состояние держим сами (API не отдаёт «включён ли»). */
    fun toggleTorch(): Boolean {
        val cameraId = cameraManager?.cameraIdList?.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        torchOn = !torchOn
        cameraManager?.setTorchMode(cameraId, torchOn)
        return true
    }

    fun wifi(): Boolean = openSettings(Settings.Panel.ACTION_WIFI)

    fun bluetooth(): Boolean = openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)

    fun openPackage(packageName: String): Boolean {
        val intent = packageName
            .takeIf { it.isNotEmpty() }
            ?.let(service.packageManager::getLaunchIntentForPackage)
            ?: return false
        service.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    /** Ярлык приложения: `LauncherApps.startShortcut` требует и пакет, и id ярлыка. */
    fun openShortcut(
        packageName: String,
        shortcutId: String,
    ): Boolean {
        val launcherApps = service.getSystemService(android.content.pm.LauncherApps::class.java)
        if (launcherApps == null || packageName.isEmpty() || shortcutId.isEmpty()) return false
        launcherApps.startShortcut(packageName, shortcutId, null, null, Process.myUserHandle())
        return true
    }

    fun openSettings(action: String): Boolean =
        runCatching {
            service.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)

    fun openKapsula(): Boolean =
        runCatching {
            service.startActivity(
                Intent(Intent.ACTION_MAIN)
                    .setClassName(service.packageName, KAPSULA_MAIN_ACTIVITY)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)

    /** Global screenshot exists since API 28, below our minimum API 33. */
    fun takeScreenshot(): Boolean =
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)

    private companion object {
        const val KAPSULA_MAIN_ACTIVITY = "dev.kapsula.island.MainActivity"
    }
}
