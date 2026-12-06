package dev.kapsula.island.service.actions

import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.Rule
import dev.kapsula.island.core.model.RuleCondition
import dev.kapsula.island.core.model.RuleConditionType
import dev.kapsula.island.core.model.RuleTime

/**
 * Состояние телефона в момент срабатывания правила — только простые значения,
 * чтобы проверка условий оставалась чистой функцией и тестировалась без Android.
 */
data class RuleContext(
    /** Пакет приложения на переднем плане (из трекера окон службы доступности). */
    val foregroundPackage: String? = null,
    /** Минуты от начала суток, 0...1439. */
    val minutesOfDay: Int = 0,
    val charging: Boolean = false,
    val powerSave: Boolean = false,
    val silent: Boolean = false,
    val screenOff: Boolean = false,
    val headphones: Boolean = false,
    val batteryLow: Boolean = false,
)

/**
 * Проверка правил «если … → действие» (05 §4.1, P-8; 02 §5.1).
 * Условия одного правила соединяются «и»; правило без условий срабатывает всегда,
 * поэтому его ставят последним как «иначе».
 */
object RuleMatcher {

    /** Первое подходящее правило в порядке списка — приоритет задаёт пользователь. */
    fun firstMatch(
        rules: List<Rule>,
        context: RuleContext,
    ): Rule? = rules.firstOrNull { matches(it, context) }

    /** Scoped rules take priority; legacy shared rules remain the fallback. */
    fun firstForGesture(rules: List<Rule>, context: RuleContext, gesture: GestureType?): Rule? {
        val scoped = if (gesture == null) emptyList() else rules.filter { it.gesture == gesture }
        return firstMatch(scoped.filter { it.conditions.isNotEmpty() }, context)
            ?: firstMatch(scoped.filter { it.conditions.isEmpty() }, context)
            ?: firstMatch(rules.filter { it.gesture == null }, context)
    }

    fun matches(
        rule: Rule,
        context: RuleContext,
    ): Boolean = rule.enabled && rule.conditions.all { matches(it, context) }

    fun matches(
        condition: RuleCondition,
        context: RuleContext,
    ): Boolean =
        when (condition.type) {
            RuleConditionType.APP -> condition.value.isNotEmpty() && condition.value == context.foregroundPackage
            RuleConditionType.TIME -> inTimeRange(condition.value, context.minutesOfDay)
            RuleConditionType.STATE -> stateMatches(condition.value, context)
        }

    /**
     * Диапазон «HH:mm-HH:mm» в минутах суток. Конец меньше начала — диапазон
     * через полночь («22:00-06:00»). Неразобранная строка условию не соответствует.
     */
    fun inTimeRange(
        range: String,
        minutesOfDay: Int,
    ): Boolean = RuleTime.contains(range, minutesOfDay)

    private fun stateMatches(
        key: String,
        context: RuleContext,
    ): Boolean =
        when (key) {
            "charging" -> context.charging
            "power_save" -> context.powerSave
            "silent" -> context.silent
            "screen_off" -> context.screenOff
            "headphones" -> context.headphones
            "battery_low" -> context.batteryLow
            else -> false
        }
}
