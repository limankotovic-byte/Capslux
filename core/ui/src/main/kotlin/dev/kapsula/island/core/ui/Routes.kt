package dev.kapsula.island.core.ui

/**
 * Идентификаторы подэкранов (02 §1). Модули экранов не знают друг о друге:
 * они ссылаются на эти строки, а маршрутизацию выполняет приложение.
 */
object Routes {
    const val POSITION = "island.position"
    const val SHAPE = "island.shape"
    const val FONT = "island.font"
    const val ANIMATION = "island.animation"
    const val COMPANION = "island.companion"
    const val HIDE_ISLAND = "island.hide"
    const val APP_ICON = "island.icon"
    const val CAMERA_HALO = "island.halo"
    const val CAMERA_HALO_APPS = "island.halo.apps"

    const val ACTION_PICKER = "behavior.action"
    const val RULES = "behavior.rules"
    const val RULE_EDITOR = "behavior.rule"
    const val WIDGETS = "behavior.widgets"

    const val RELIABILITY = "settings.reliability"
    const val UPDATES = "settings.updates"
    const val PERMISSIONS = "settings.permissions"
    const val WHATS_NEW = "settings.whatsNew"
    const val ABOUT = "settings.about"
    const val LICENSES = "settings.licenses"
    const val BACKUP = "settings.backup"
    const val SUPPORT = "settings.support"
}

/** Пункт верхнего уровня (02 §1: четыре вкладки). */
enum class KapsulaTab { HOME, ISLAND, BEHAVIOR, SETTINGS }
