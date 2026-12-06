package dev.kapsula.island.core.model

/** Категории действий жеста: вкладки экрана выбора (02 §5.1; 12 п.19). */
enum class ActionCategory { ISLAND, MEDIA, APPS }

/** Действие, которое можно назначить жесту (02 §5.1). */
data class ActionItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ActionCategory,
)

/**
 * Каталог действий жеста (02 §5.1; 12 п.19): сам остров, медиа, приложения
 * и системные переключатели. Идентификаторы стабильны — на них ссылается
 * [ActionSpec] внутри привязки жеста, поэтому каталог живёт в модели,
 * а не в UI: его использует и редактор действия, и исполнитель в службе.
 */
object ActionCatalog {
    /** Отсутствие действия: жест ничего не делает (02 §5.1). */
    val NOTHING: ActionItem = ActionItem("none", "Ничего", "Игнорировать жест", ActionCategory.ISLAND)

    val ALL: List<ActionItem> =
        listOf(
            ActionItem("rules", "Правила", "Разное действие по ситуации", ActionCategory.ISLAND),
            ActionItem(
                "companion_swap",
                "Поменять со второй капсулой",
                "Смена мест с кружком",
                ActionCategory.ISLAND,
            ),
            ActionItem("quick_dock", "Quick Dock", "Quick Dock", ActionCategory.ISLAND),
            ActionItem("island_expand", "Развернуть остров", "Открыть раскрытую капсулу", ActionCategory.ISLAND),
            ActionItem("island_collapse", "Свернуть остров", "Вернуть капсулу к значкам", ActionCategory.ISLAND),
            NOTHING,
            ActionItem("media_toggle", "Пауза и воспроизведение", "Остановить или продолжить", ActionCategory.MEDIA),
            ActionItem("media_next", "Следующий трек", "Перейти к следующему в очереди", ActionCategory.MEDIA),
            ActionItem("media_previous", "Предыдущий трек", "Вернуться к прошлому треку", ActionCategory.MEDIA),
            ActionItem("media_seek_forward", "Перемотка вперёд", "Промотать трек вперёд", ActionCategory.MEDIA),
            ActionItem("media_seek_back", "Перемотка назад", "Промотать трек назад", ActionCategory.MEDIA),
            ActionItem("volume_up", "Громче", "Поднять громкость на шаг", ActionCategory.MEDIA),
            ActionItem("volume_down", "Тише", "Снизить громкость на шаг", ActionCategory.MEDIA),
            ActionItem("volume_mute", "Выключить звук", "Тишина до повторного жеста", ActionCategory.MEDIA),
            ActionItem("open_app", "Открыть приложение", "Запустить выбранное приложение", ActionCategory.APPS),
            ActionItem("app_shortcut", "Ярлык приложения", "Открыть ярлык из списка", ActionCategory.APPS),
            ActionItem("search", "Поиск", "Строка поиска на раскрытом острове", ActionCategory.APPS),
            ActionItem("nav_back", "Назад", "Системное действие «назад»", ActionCategory.APPS),
            ActionItem("nav_home", "Домой", "Вернуться на главный экран", ActionCategory.APPS),
            ActionItem("nav_recents", "Недавние", "Список недавних приложений", ActionCategory.APPS),
            ActionItem("nav_shade", "Шторка уведомлений", "Опустить панель уведомлений", ActionCategory.APPS),
            ActionItem(
                "nav_quick_settings",
                "Быстрые настройки",
                "Открыть панель быстрых настроек",
                ActionCategory.APPS,
            ),
            ActionItem("lock_screen", "Заблокировать экран", "Погасить экран и заблокировать", ActionCategory.APPS),
            ActionItem("screenshot", "Скриншот", "Снимок текущего экрана", ActionCategory.APPS),
            ActionItem("torch", "Фонарик", "Включить или выключить вспышку", ActionCategory.APPS),
            ActionItem("wifi", "Wi-Fi", "Включить или выключить Wi-Fi", ActionCategory.APPS),
            ActionItem("bluetooth", "Bluetooth", "Включить или выключить Bluetooth", ActionCategory.APPS),
            ActionItem("settings", "Настройки", "Открыть настройки Kapsula", ActionCategory.APPS),
        )

    val customGestures =
        setOf(
            GestureType.DOUBLE_TAP,
            GestureType.TRIPLE_TAP,
            GestureType.SWIPE_LEFT,
            GestureType.SWIPE_RIGHT,
        )

    val dockIds =
        setOf(
            "open_app",
            "torch",
            "media_toggle",
            "media_next",
            "media_previous",
            "volume_up",
            "volume_down",
            "volume_mute",
            "screenshot",
            "lock_screen",
            "settings",
        )

    val flowIds = dockIds + setOf("none", "quick_dock")

    /** Действие по идентификатору или `null`, если такого действия больше нет. */
    fun find(id: String): ActionItem? = ALL.firstOrNull { it.id == id }

    /** Действия одной категории в порядке каталога. */
    fun byCategory(category: ActionCategory): List<ActionItem> = ALL.filter { it.category == category }
}

/**
 * Разрешение жеста в действие (02 §5): что пользователь назначил, а если ничего —
 * поведение по умолчанию. Пустая привязка — это «Ничего», а не «не трогать»:
 * поэтому по умолчанию касание раскрывает остров (04 §2).
 */
fun List<GestureBinding>.actionFor(gesture: GestureType): ActionSpec? =
    firstOrNull { it.gesture == gesture && it.action.id != ActionCatalog.NOTHING.id }?.action

/** Действие по умолчанию для жеста, если у пользователя нет привязки. */
fun defaultActionFor(gesture: GestureType): ActionSpec? =
    when (gesture) {
        GestureType.DOUBLE_TAP -> ActionSpec("torch")
        GestureType.TRIPLE_TAP -> ActionSpec("quick_dock")
        GestureType.TAP -> ActionSpec("island_expand")
        GestureType.SWIPE_DOWN -> ActionSpec("island_collapse")
        else -> null
    }

/** Keep explicit "none" distinct from a missing binding (which uses the default). */
fun List<GestureBinding>.configuredGestureAction(gesture: GestureType): ActionSpec? =
    firstOrNull { it.gesture == gesture }?.action ?: defaultActionFor(gesture)
