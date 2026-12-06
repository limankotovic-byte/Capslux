package dev.kapsula.island.service.actions

import android.content.Context
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.model.ActionCatalog
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.Rule
import dev.kapsula.island.core.model.RuleText

/**
 * Движок правил «если … → действие» (05 §4.1, P-8; 02 §5.1).
 *
 * Правила применяются, когда жест назначен на действие «Правила»: берётся состояние
 * телефона, выбирается первое подходящее правило (порядок списка = приоритет)
 * и выполняется его действие. Каждое срабатывание пишет строку в общий журнал,
 * поэтому «Центр надёжности» показывает работу правил (F-18).
 */
class RulesEngine(
    private val service: Context,
    private val rules: () -> List<Rule>,
    private val foregroundPackage: () -> String?,
    private val execute: (ActionSpec) -> Boolean,
) {
    private val state = DeviceStateReader(service)

    fun apply(gesture: GestureType? = null): Boolean {
        val list = rules()
        if (list.isEmpty()) {
            KapsulaLog.d(TAG, "Правил нет: добавьте их в «Поведение → Правила»")
            return false
        }
        val context = state.read(foregroundPackage())
        val rule = RuleMatcher.firstForGesture(list, context, gesture)
        if (rule == null) {
            KapsulaLog.d(TAG, "Ни одно правило не подошло (${describe(context)})")
        }
        return rule != null && run(rule)
    }

    /** Выполнение выбранного правила с записью в журнал (F-18). */
    private fun run(rule: Rule): Boolean {
        val name = RuleText.title(rule, ::actionTitle, ::appLabel)
        val actionId = rule.action.id
        if (actionId == ACTION_RULES) {
            KapsulaLog.w(TAG, "Правило «$name» ссылается на «Правила»: пропускаем")
            return false
        }
        val done = execute(rule.action)
        val suffix = if (done) "" else " — действие не выполнено"
        KapsulaLog.i(TAG, "Правило «$name» → «${actionTitle(actionId)}»$suffix")
        return done
    }

    private fun actionTitle(id: String): String = ActionCatalog.find(id)?.title ?: id

    /** Подпись приложения для журнала: имя пакета, если метку получить не удалось. */
    private fun appLabel(packageName: String): String =
        runCatching {
            service.packageManager.getApplicationLabel(service.packageManager.getApplicationInfo(packageName, 0))
                .toString()
        }.getOrDefault(packageName)

    /** Короткая сводка состояния — попадает в журнал, когда правило не подошло. */
    private fun describe(context: RuleContext): String {
        val states =
            buildList {
                if (context.charging) add("зарядка")
                if (context.powerSave) add("энергосбережение")
                if (context.silent) add("без звука")
                if (context.screenOff) add("экран погашен")
                if (context.headphones) add("наушники")
                if (context.batteryLow) add("низкий заряд")
            }
        val packageName = context.foregroundPackage?.let { "приложение $it" } ?: "приложение неизвестно"
        val time =
            "%02d:%02d".format(
                context.minutesOfDay / MINUTES_PER_HOUR,
                context.minutesOfDay % MINUTES_PER_HOUR,
            )
        return (listOf(packageName, "время $time") + states).joinToString(", ")
    }

    companion object {
        /** Идентификатор действия «Правила» (02 §5.1) — движок не выполняет его рекурсивно. */
        const val ACTION_RULES: String = "rules"

        private const val TAG = "KapsulaRules"
        private const val MINUTES_PER_HOUR = 60
    }
}
