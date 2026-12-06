package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Формулировки правил и разбор диапазона времени (02 §5.1; 05 §4.1, P-8). */
class RuleTextTest {
    private val appLabel: (String) -> String = { packageName ->
        if (packageName == "org.telegram") "Telegram" else packageName
    }
    private val actionTitle: (String) -> String = { id -> ActionCatalog.find(id)?.title ?: id }

    @Test
    fun `правило читается как предложение если … то`() {
        val rule =
            Rule(
                id = "r1",
                conditions =
                    listOf(
                        RuleCondition(RuleConditionType.APP, "org.telegram"),
                        RuleCondition(RuleConditionType.STATE, "charging"),
                    ),
                action = ActionSpec("torch"),
            )

        assertEquals("Если приложение Telegram и идёт зарядка → Фонарик", RuleText.rule(rule, actionTitle, appLabel))
    }

    @Test
    fun `правило без условий читается как всегда`() {
        val rule = Rule(id = "r2", action = ActionSpec("nav_home"))

        assertEquals("Всегда → Домой", RuleText.rule(rule, actionTitle, appLabel))
    }

    @Test
    fun `своё название перекрывает описание`() {
        val rule = Rule(id = "r3", title = "Ночной режим", action = ActionSpec("none"))

        assertEquals("Ночной режим", RuleText.title(rule, actionTitle, appLabel))
    }

    @Test
    fun `время разбирается по частям суток`() {
        assertEquals(540, RuleTime.parseTime("09:00"))
        assertEquals(0, RuleTime.parseTime("00:00"))
        assertEquals(1439, RuleTime.parseTime("23:59"))
        assertNull(RuleTime.parseTime("24:00"))
        assertNull(RuleTime.parseTime("9"))
        assertNull(RuleTime.parseTime("вечер"))
    }

    @Test
    fun `формат диапазона проверяется без учёта текущего времени`() {
        assertTrue(RuleTime.isRange("18:00-23:59"))
        assertTrue(RuleTime.isRange("22:00-06:00"))
        assertFalse(RuleTime.isRange("18:00"))
        assertFalse(RuleTime.isRange("25:00-26:00"))
    }

    @Test
    fun `диапазон через полночь покрывает обе стороны суток`() {
        assertNull(RuleTime.parseRange("09:00"))
        assertEquals(540 to 1080, RuleTime.parseRange("09:00-18:00"))
        assertEquals(1320 to 360, RuleTime.parseRange("22:00-06:00"))
    }
}
