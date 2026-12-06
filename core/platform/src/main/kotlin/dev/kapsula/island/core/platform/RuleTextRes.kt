package dev.kapsula.island.core.platform

import android.content.Context
import dev.kapsula.island.core.model.Rule
import dev.kapsula.island.core.model.RuleCondition
import dev.kapsula.island.core.model.RuleConditionType

/**
 * Ресурсные формулировки правил (S6): заменяют [dev.kapsula.island.core.model.RuleText],
 * когда предложение «если ... → ...» показывается пользователю. Смысл и порядок слов
 * прежние, но «Всегда», «Если», «и», «приложение» и «время» берутся из ресурсов модуля,
 * а подписи состояний — из [RuleStateTitles]. Подписи приложений и действий по-прежнему
 * подставляет вызывающий: у модуля нет доступа к PackageManager и каталогу действий.
 */
object RuleTextRes {
    /** «Если приложение Telegram и время 09:00-18:00 и идёт зарядка». */
    fun condition(
        context: Context,
        condition: RuleCondition,
        appLabel: (String) -> String,
    ): String =
        when (condition.type) {
            RuleConditionType.APP -> context.getString(R.string.rules_text_app, appLabel(condition.value))
            RuleConditionType.TIME -> context.getString(R.string.rules_text_time, timeRangeText(condition.value))
            RuleConditionType.STATE -> RuleStateTitles.title(context, condition.value)
        }

    /** «Если приложение Telegram и время 09:00-18:00 → Фонарик». */
    fun rule(
        context: Context,
        rule: Rule,
        actionTitle: (String) -> String,
        appLabel: (String) -> String,
    ): String {
        val head =
            if (rule.conditions.isEmpty()) {
                context.getString(R.string.rules_text_always)
            } else {
                context.getString(
                    R.string.rules_text_if,
                    rule.conditions.joinToString(context.getString(R.string.rules_text_and)) {
                        condition(context, it, appLabel).lowercaseFirst()
                    },
                )
            }
        return context.getString(R.string.rules_text_rule, head, actionTitle(rule.action.id))
    }

    /** Имя правила для списка и журнала: своё название или описание по действию. */
    fun title(
        context: Context,
        rule: Rule,
        actionTitle: (String) -> String,
        appLabel: (String) -> String,
    ): String = rule.title.ifBlank { rule(context, rule, actionTitle, appLabel) }

    /** «09:00-18:00» в читаемый вид; непонятная строка отдаётся как есть. */
    private fun timeRangeText(range: String): String = range.trim()

    private fun String.lowercaseFirst(): String = replaceFirstChar { it.lowercase() }
}
