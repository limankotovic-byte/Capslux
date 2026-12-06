package dev.kapsula.island.core.model

/**
 * Человекочитаемые формулировки правил (02 §5.1): одна и та же строка «если … → …»
 * показывается в списке правил, в предложении редактора и в журнале.
 * Подписи приложений подставляет вызывающий: у модели нет доступа к PackageManager.
 */
object RuleText {
    /** «Если приложение Telegram и время 09:00-18:00 и идёт зарядка». */
    fun condition(
        condition: RuleCondition,
        appLabel: (String) -> String,
    ): String =
        when (condition.type) {
            RuleConditionType.APP -> "приложение ${appLabel(condition.value)}"
            RuleConditionType.TIME -> "время ${timeRangeText(condition.value)}"
            RuleConditionType.STATE -> RuleStateCatalog.title(condition.value)
        }

    /** «Если приложение Telegram и время 09:00-18:00 → Фонарик». */
    fun rule(
        rule: Rule,
        actionTitle: (String) -> String,
        appLabel: (String) -> String,
    ): String {
        val head =
            if (rule.conditions.isEmpty()) {
                "Всегда"
            } else {
                "Если " + rule.conditions.joinToString(" и ") { condition(it, appLabel).lowercaseFirst() }
            }
        return "$head → ${actionTitle(rule.action.id)}"
    }

    /** Имя правила для списка и журнала: своё название или описание по действию. */
    fun title(
        rule: Rule,
        actionTitle: (String) -> String,
        appLabel: (String) -> String,
    ): String = rule.title.ifBlank { rule(rule, actionTitle, appLabel) }

    /** «09:00-18:00» в читаемый вид; непонятная строка отдаётся как есть. */
    private fun timeRangeText(range: String): String = range.trim()

    private fun String.lowercaseFirst(): String = replaceFirstChar { it.lowercase() }
}
