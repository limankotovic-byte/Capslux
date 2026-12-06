package dev.kapsula.island.service.accessibility

import dev.kapsula.island.core.model.IslandSettings

/**
 * Решение «показывать ли остров» по пакету переднего плана (04 §5.1).
 * Полноэкранные приложения и клавиатура добавятся на следующих этапах,
 * когда появятся их метрики; модель решения уже учитывает настройки.
 */
object VisibilityPolicy {

    fun shouldHide(
        settings: IslandSettings,
        isLauncherForeground: Boolean,
        isKeyguardLocked: Boolean,
        foregroundPackage: String? = null,
    ): Boolean =
        !settings.enabled ||
            (settings.hideOnLauncher && isLauncherForeground) ||
            (settings.hideOnLockScreen && isKeyguardLocked) ||
            (foregroundPackage != null && foregroundPackage in settings.hiddenPackages)
}
