package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Раздел бэкапа: стабильный id и подпись для интерфейса (05 §4.1, P-7). */
@Serializable
data class BackupSection(
    val id: String,
    val title: String,
)

/**
 * Документ резервной копии (06 §4): один читаемый JSON, в котором лежат версия схемы,
 * дата, версия приложения, список выбранных разделов и сами настройки.
 *
 * В файле хранятся только выбранные разделы. В модели отсутствующие поля принимают
 * значения по умолчанию, но при импорте применяются только поля из [sections].
 */
@Serializable
data class BackupDocument(
    val schemaVersion: Int = SettingsSchema.CURRENT_VERSION,
    val exportedAt: Long = 0L,
    val appVersion: String = "",
    val sections: List<BackupSection> = BackupSections.ALL,
    val settings: KapsulaSettings = KapsulaSettings(),
)

/**
 * Пять разделов бэкапа — те же группы, что в настройках приложения. Каждое поле
 * [KapsulaSettings] принадлежит ровно одному разделу (проверяется юнит-тестом).
 */
object BackupSections {
    val ALERTS = BackupSection("alerts", "Оповещения")
    val ISLAND = BackupSection("island", "Остров: положение, форма, шрифт, анимация")
    val BEHAVIOR = BackupSection("behavior", "Поведение: жесты и Quick Dock")
    val APPEARANCE = BackupSection("appearance", "Оформление")
    val APP = BackupSection("app", "Приложение и онбординг")

    val ALL: List<BackupSection> = listOf(ALERTS, ISLAND, BEHAVIOR, APPEARANCE, APP)

    val ids: Set<String> = ALL.map(BackupSection::id).toSet()

    internal val fieldsById: Map<String, Set<String>> =
        mapOf(
            ALERTS.id to setOf("alerts"),
            ISLAND.id to setOf("island", "halo", "ongoing", "vpnCard", "style", "font", "animation", "companion"),
            BEHAVIOR.id to setOf("gestures", "rules", "widget", "behavior"),
            APPEARANCE.id to setOf("theme"),
            APP.id to setOf("onboardingCompleted"),
        )

    fun byId(id: String): BackupSection? = ALL.firstOrNull { it.id == id }

    /** Импорт: берём из [imported] только выбранные разделы, остальное оставляем как было. */
    fun merge(
        current: KapsulaSettings,
        imported: KapsulaSettings,
        selectedIds: Set<String>,
    ): KapsulaSettings {
        val island = ISLAND.id in selectedIds
        val behavior = BEHAVIOR.id in selectedIds
        val appearance = APPEARANCE.id in selectedIds
        val app = APP.id in selectedIds
        val merged =
            current.copy(
                schemaVersion = SettingsSchema.CURRENT_VERSION,
                alerts = pick(ALERTS.id in selectedIds, imported.alerts, current.alerts),
                island = pick(island, imported.island, current.island),
                halo = pick(island, imported.halo, current.halo),
                ongoing = pick(island, imported.ongoing, current.ongoing),
                vpnCard = pick(island, imported.vpnCard, current.vpnCard),
                style =
                    if (island && !appearance) {
                        imported.style.copy(
                            appearance = current.resolvedPreset().islandAppearance,
                            material = current.theme.resolvedMaterial(),
                        )
                    } else {
                        pick(island, imported.style, current.style)
                    },
                font = pick(island, imported.font, current.font),
                animation = pick(island, imported.animation, current.animation),
                companion = pick(island, imported.companion, current.companion),
                gestures = pick(behavior, imported.gestures, current.gestures),
                behavior = pick(behavior, imported.behavior, current.behavior),
                rules = pick(behavior, imported.rules, current.rules),
                widget = pick(behavior, imported.widget, current.widget),
                theme = pick(appearance, imported.theme, current.theme),
                onboardingCompleted = pick(app, imported.onboardingCompleted, current.onboardingCompleted),
            )
        // Appearance-only imports must resolve against their own preset, not the current island mirror.
        return if (appearance && !island) {
            val preset = imported.theme.resolvedPreset()
            if (preset == ThemePreset.CLASSIC && current.resolvedPreset() == ThemePreset.CLASSIC &&
                imported.theme.preset == null
            ) {
                merged.synchronizeAppearance()
            } else {
                merged.copy(theme = merged.theme.copy(preset = preset)).synchronizeAppearance()
            }
        } else {
            merged.synchronizeAppearance()
        }
    }

    /** Значение импортируемого раздела, если раздел выбран, иначе текущее (P-9). */
    private fun <T> pick(
        selected: Boolean,
        imported: T,
        current: T,
    ): T = if (selected) imported else current
}
