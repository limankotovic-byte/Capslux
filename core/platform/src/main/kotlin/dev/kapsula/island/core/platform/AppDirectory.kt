package dev.kapsula.island.core.platform

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.os.Process

/** Приложение, которое можно выбрать в списке действий «Открыть приложение» / «Ярлык». */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
)

/** Ярлык приложения: динамический, закреплённый или объявленный в манифесте (05 §4.1, P-5). */
data class AppShortcut(
    val packageName: String,
    val id: String,
    val label: String,
    val icon: Drawable?,
)

/**
 * Список приложений и ярлыков для действий жеста и правил (05 §4.1, P-5; F-15).
 * Ничего не меняет на устройстве — только читает то, что видно пользователю.
 */
object AppDirectory {

    /**
     * Приложения с запускаемым экраном, по алфавиту; сам Kapsula в список не попадает.
     *
     * [withIcons] выключают там, где значки не нужны (поиск): декодирование ста
     * с лишним значков занимает секунды и для главного потока службы это ANR.
     */
    fun launchable(
        context: Context,
        withIcons: Boolean = true,
    ): List<InstalledApp> {
        val packageManager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val self = context.packageName
        return packageManager
            .queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .asSequence()
            .mapNotNull { resolve -> resolve.activityInfo?.applicationInfo }
            .filter { it.packageName != self }
            .distinctBy { it.packageName }
            .map { info ->
                InstalledApp(
                    packageName = info.packageName,
                    label = packageManager.getApplicationLabel(info).toString(),
                    icon = if (withIcons) runCatching { packageManager.getApplicationIcon(info) }.getOrNull() else null,
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    /** Метка приложения или сам пакет, если приложение уже удалили. */
    fun label(
        context: Context,
        packageName: String,
    ): String {
        val packageManager = context.packageManager
        return runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
    }

    /**
     * Ярлыки приложения: динамические, закреплённые и объявленные в манифесте.
     * Пустой список — у приложения нет ярлыков или системе нечего показать.
     */
    fun shortcuts(
        context: Context,
        packageName: String,
    ): List<AppShortcut> {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val query =
            LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST,
                )
            }
        val shortcuts: List<ShortcutInfo> =
            runCatching { launcherApps.getShortcuts(query, Process.myUserHandle()) }
                .getOrNull()
                .orEmpty()
        return shortcuts
            .filter { it.isEnabled }
            .map { info ->
                AppShortcut(
                    packageName = info.`package`,
                    id = info.id,
                    label = info.shortLabel?.toString() ?: info.id,
                    icon = runCatching { launcherApps.getShortcutIconDrawable(info, 0) }.getOrNull(),
                )
            }
            .sortedBy { it.label.lowercase() }
    }
}
