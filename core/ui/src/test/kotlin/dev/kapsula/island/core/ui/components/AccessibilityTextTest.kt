package dev.kapsula.island.core.ui.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Сборка подписей скринридера (02 §10). Зависящие от языка слова приходят
 * из [AccessibilityLabels], поэтому здесь используются литералы-заглушки.
 * Тесты чистые — Compose и Android для них не нужны.
 */
class AccessibilityTextTest {

    private val collapsed = "Превью острова: свернуто"
    private val expanded = "Превью острова: развёрнуто"

    @Test
    fun `описание превью перечисляет состояние и содержимое капсулы`() {
        val text =
            AccessibilityText.islandPreview(
                stateLabel = collapsed,
                title = "Зарядка началась",
                subtitle = "Батарея 62 %",
                value = "62 %",
            )

        assertEquals("Превью острова: свернуто. Зарядка началась. Батарея 62 %", text)
    }

    @Test
    fun `другое значение не теряется даже если цифры похожи`() {
        val text = AccessibilityText.islandPreview(collapsed, "Громкость", "Ранее 62 %", "2 %")

        assertEquals("Превью острова: свернуто. Громкость. Ранее 62 %. 2 %", text)
    }

    @Test
    fun `развёрнутое превью отличается только состоянием`() {
        val closed = AccessibilityText.islandPreview(collapsed, "Громкость", "50 %", "50 %")
        val open = AccessibilityText.islandPreview(expanded, "Громкость", "50 %", "50 %")

        assertTrue(closed.startsWith("Превью острова: свернуто"))
        assertTrue(open.startsWith("Превью острова: развёрнуто"))
    }

    @Test
    fun `пустые и повторяющиеся части содержимого не дублируются`() {
        val text = AccessibilityText.islandPreview(collapsed, "Громкость", "", null)
        assertEquals("Превью острова: свернуто. Громкость", text)

        val repeated = AccessibilityText.islandPreview(collapsed, "Громкость", "Громкость", null)
        assertEquals("Превью острова: свернуто. Громкость", repeated)
    }

    @Test
    fun `действие кнопки шага называет настройку`() {
        assertEquals(
            "Уменьшить: Прозрачность фона",
            AccessibilityText.stepAction("Уменьшить", "Прозрачность фона"),
        )
        assertEquals("Увеличить", AccessibilityText.stepAction("Увеличить", null))
        assertEquals("Увеличить", AccessibilityText.stepAction("Увеличить", "  "))
    }

    @Test
    fun `сцена жеста читается как жест и действие`() {
        assertEquals(
            "Двойной тап: Открыть приложение",
            AccessibilityText.gesture("Двойной тап", "Открыть приложение"),
        )
    }
}
