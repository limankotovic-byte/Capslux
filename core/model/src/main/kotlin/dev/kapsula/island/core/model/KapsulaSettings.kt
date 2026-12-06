package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Корневая схема настроек: всё, что живёт в DataStore и переносится бэкапом (06 §4). */
@Serializable
data class KapsulaSettings(
    val schemaVersion: Int = SettingsSchema.CURRENT_VERSION,
    val island: IslandSettings = IslandSettings(),
    /** Свечение вокруг камеры (Camera Halo); отдельно от поведения самой Kapsula. */
    val halo: HaloConfig = HaloConfig(),
    val ongoing: OngoingEventsConfig = OngoingEventsConfig(),
    val vpnCard: VpnCardConfig = VpnCardConfig(),
    val alerts: List<AlertConfig> = emptyList(),
    val style: StyleConfig = StyleConfig(),
    val font: FontConfig = FontConfig(),
    val animation: AnimationConfig = AnimationConfig(),
    val gestures: List<GestureBinding> = emptyList(),
    val behavior: BehaviorConfig = BehaviorConfig(),
    val companion: CompanionConfig = CompanionConfig(),
    /** Правила «если … → действие» (05 §4.1, P-8): порядок списка — приоритет. */
    val rules: List<Rule> = emptyList(),
    /** Виджет на раскрытой карточке острова (05 §4.1, P-4). */
    val widget: WidgetSettings = WidgetSettings(),
    val theme: ThemeConfig = ThemeConfig(),
    /** Первый запуск пройден — онбординг разрешений больше не показывается сам. */
    val onboardingCompleted: Boolean = false,
)

/** Quick Dock slots are ordered and empty slots never execute an action. */
@Serializable
data class BehaviorConfig(
    val musicSwipes: Boolean = true,
    val cameraTouch: Boolean = true,
    val dock: List<ActionSpec?> = List(DOCK_SIZE) { null },
) {
    fun slots(): List<ActionSpec?> =
        List(DOCK_SIZE) { index ->
            dock.getOrNull(index)?.takeIf { it.id in ActionCatalog.dockIds }
        }

    fun withSlot(
        index: Int,
        action: ActionSpec?,
    ): BehaviorConfig {
        if (index !in 0 until DOCK_SIZE) return this
        val updated = slots().toMutableList()
        updated[index] = action?.takeIf { it.id in ActionCatalog.dockIds }
        return copy(dock = updated)
    }

    companion object {
        const val DOCK_SIZE = 5
    }
}

/** Removed gesture actions must not reappear from existing settings or old backups. */
fun KapsulaSettings.withoutRetiredActions(): KapsulaSettings {
    val retired = setOf("brightness", "rotate")
    return copy(
        gestures =
            gestures.filter {
                it.gesture in ActionCatalog.customGestures && it.action.id in ActionCatalog.flowIds
            },
        behavior = behavior.copy(dock = behavior.slots()),
        rules = rules.filterNot { it.action.id in retired },
    )
}

/** Версия схемы настроек и значения по умолчанию. */
object SettingsSchema {
    /**
     * Текущая версия схемы. При любом несовместимом изменении моделей:
     * увеличить на 1, добавить шаг в [dev.kapsula.island.core.data.SettingsMigrations]
     * и юнит-тест миграции в core/data.
     */
    const val CURRENT_VERSION: Int = 2

    val DEFAULTS: KapsulaSettings = KapsulaSettings().withThemePreset(ThemePreset.BIOLUMINESCENCE).resetCardEffects()
}
