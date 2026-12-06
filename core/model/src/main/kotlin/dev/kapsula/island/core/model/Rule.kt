package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/**
 * Тип условия правила (05 §4.1, P-8): «если приложение / время / состояние → действие».
 * Набор намеренно маленький: условие должно читаться одной строкой в редакторе.
 */
@Serializable
enum class RuleConditionType {
    /** Приложение на переднем плане: в [RuleCondition.value] лежит имя пакета. */
    APP,

    /** Время в диапазоне «HH:mm-HH:mm» (может переходить через полночь). */
    TIME,

    /** Состояние устройства: ключ из [RuleStateCatalog]. */
    STATE,
}

/** Одно условие правила. Пустая строка значения означает «не настроено». */
@Serializable
data class RuleCondition(
    val type: RuleConditionType,
    val value: String = "",
)

/**
 * Правило «если … → действие» (05 §4.1, P-8; 02 §5.1 «Разные действия в зависимости
 * от ситуации»). Условия соединяются «и»; правило без условий срабатывает всегда —
 * так делается правило по умолчанию в конце списка.
 */
@Serializable
data class Rule(
    val id: String,
    val enabled: Boolean = true,
    val conditions: List<RuleCondition> = emptyList(),
    val action: ActionSpec,
    /** Своё имя для журнала и списка; пусто — подставляется описание действия. */
    val title: String = "",
    /** null keeps existing shared rules compatible with older settings. */
    val gesture: GestureType? = null,
)

/** Состояния устройства, доступные как условие правила. */
object RuleStateCatalog {
    /** Вариант состояния: ключ (хранится в настройках) и подписи для редактора. */
    data class StateOption(
        val key: String,
        val title: String,
        val subtitle: String,
    )

    val ALL: List<StateOption> =
        listOf(
            StateOption("charging", "Идёт зарядка", "Устройство подключено к питанию"),
            StateOption("power_save", "Энергосбережение", "Включён режим экономии заряда"),
            StateOption("silent", "Без звука или вибрация", "Режим звонка не «обычный»"),
            StateOption("screen_off", "Экран погашен", "Телефон в кармане или на столе"),
            StateOption("headphones", "Наушники подключены", "Проводные или Bluetooth"),
            StateOption("battery_low", "Низкий заряд", "Батарея разряжена ниже четверти"),
        )

    fun find(key: String): StateOption? = ALL.firstOrNull { it.key == key }

    fun title(key: String): String = find(key)?.title ?: key
}
