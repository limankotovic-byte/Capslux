package dev.kapsula.island.service.actions

import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.Rule
import dev.kapsula.island.core.model.RuleCondition
import dev.kapsula.island.core.model.RuleConditionType
import dev.kapsula.island.core.model.RuleStateCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Проверка условий правил «если … → действие» (05 §4.1, P-8; F-18). */
class RuleMatcherTest {

    @Test
    fun `правило без условий срабатывает всегда`() {
        val rule = rule(action = "torch")

        assertTrue(RuleMatcher.matches(rule, RuleContext()))
    }

    @Test
    fun `выключенное правило не срабатывает`() {
        val rule = rule(action = "torch").copy(enabled = false)

        assertFalse(RuleMatcher.matches(rule, RuleContext()))
    }

    @Test
    fun `условие по приложению сравнивает пакет переднего плана`() {
        val rule = rule(condition = RuleCondition(RuleConditionType.APP, "org.telegram.messenger"), action = "nav_home")

        assertTrue(RuleMatcher.matches(rule, RuleContext(foregroundPackage = "org.telegram.messenger")))
        assertFalse(RuleMatcher.matches(rule, RuleContext(foregroundPackage = "com.android.chrome")))
        assertFalse(RuleMatcher.matches(rule, RuleContext()))
    }

    @Test
    fun `условия одного правила соединяются и`() {
        val rule =
            rule(
                conditions =
                    listOf(
                        RuleCondition(RuleConditionType.APP, "com.android.chrome"),
                        RuleCondition(RuleConditionType.STATE, "charging"),
                    ),
                action = "nav_home",
            )

        assertTrue(RuleMatcher.matches(rule, RuleContext(foregroundPackage = "com.android.chrome", charging = true)))
        assertFalse(RuleMatcher.matches(rule, RuleContext(foregroundPackage = "com.android.chrome")))
    }

    @Test
    fun `диапазон времени внутри суток`() {
        assertTrue(RuleMatcher.inTimeRange("09:00-18:00", minutes(9, 0)))
        assertTrue(RuleMatcher.inTimeRange("09:00-18:00", minutes(13, 30)))
        assertTrue(RuleMatcher.inTimeRange("09:00-18:00", minutes(18, 0)))
        assertFalse(RuleMatcher.inTimeRange("09:00-18:00", minutes(8, 59)))
        assertFalse(RuleMatcher.inTimeRange("09:00-18:00", minutes(18, 1)))
    }

    @Test
    fun `диапазон времени через полночь`() {
        assertTrue(RuleMatcher.inTimeRange("22:00-06:00", minutes(23, 15)))
        assertTrue(RuleMatcher.inTimeRange("22:00-06:00", minutes(3, 0)))
        assertFalse(RuleMatcher.inTimeRange("22:00-06:00", minutes(12, 0)))
    }

    @Test
    fun `неразобранная строка времени не совпадает`() {
        assertFalse(RuleMatcher.inTimeRange("", minutes(12, 0)))
        assertFalse(RuleMatcher.inTimeRange("вечер", minutes(12, 0)))
        assertFalse(RuleMatcher.inTimeRange("25:00-30:00", minutes(12, 0)))
    }

    @Test
    fun `каждое состояние из каталога читается из контекста`() {
        val context =
            RuleContext(
                charging = true,
                powerSave = true,
                silent = true,
                screenOff = true,
                headphones = true,
                batteryLow = true,
            )

        RuleStateCatalog.ALL.forEach { option ->
            val condition = RuleCondition(RuleConditionType.STATE, option.key)
            assertTrue(RuleMatcher.matches(condition, context), "состояние ${option.key} не совпало")
        }
        assertFalse(RuleMatcher.matches(RuleCondition(RuleConditionType.STATE, "неизвестное"), context))
    }

    @Test
    fun `первое подходящее правило выигрывает`() {
        val first =
            rule(condition = RuleCondition(RuleConditionType.STATE, "charging"), action = "torch")
                .copy(id = "первое")
        val fallback = rule(action = "nav_home").copy(id = "иначе")

        val matched = RuleMatcher.firstMatch(listOf(first, fallback), RuleContext(charging = true))
        assertEquals("первое", matched?.id)

        val other = RuleMatcher.firstMatch(listOf(first, fallback), RuleContext(charging = false))
        assertEquals("иначе", other?.id)
    }

    @Test
    fun `правил нет — нет совпадения`() {
        assertNull(RuleMatcher.firstMatch(emptyList(), RuleContext()))
    }

    @Test
    fun `scoped rules do not leak between gestures and fallback runs last`() {
        val shared = rule(action = "nav_home").copy(id = "shared")
        val tap = rule(condition = RuleCondition(RuleConditionType.STATE, "charging"), action = "torch")
            .copy(id = "tap", gesture = GestureType.TAP)
        val fallback = rule(action = "none").copy(id = "tap-fallback", gesture = GestureType.TAP)
        val all = listOf(shared, fallback, tap)
        assertEquals("tap", RuleMatcher.firstForGesture(all, RuleContext(charging = true), GestureType.TAP)?.id)
        assertEquals("tap-fallback", RuleMatcher.firstForGesture(all, RuleContext(), GestureType.TAP)?.id)
        assertEquals(
            "shared",
            RuleMatcher.firstForGesture(all, RuleContext(charging = true), GestureType.DOUBLE_TAP)?.id,
        )
        assertEquals("shared", RuleMatcher.firstForGesture(all, RuleContext(), null)?.id)
    }

    private fun minutes(
        hours: Int,
        minutes: Int,
    ): Int = hours * 60 + minutes

    private fun rule(
        conditions: List<RuleCondition> = emptyList(),
        action: String,
    ): Rule = Rule(id = "id", conditions = conditions, action = ActionSpec(action))

    private fun rule(
        condition: RuleCondition,
        action: String,
    ): Rule = rule(conditions = listOf(condition), action = action)
}
