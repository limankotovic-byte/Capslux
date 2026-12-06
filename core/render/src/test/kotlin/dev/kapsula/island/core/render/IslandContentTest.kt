package dev.kapsula.island.core.render

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Интерактивная карточка: живые значения слайдеров и состояние чипов (04 §2). */
class IslandContentTest {

    private val content = IslandContent(
        title = "Медиа",
        sliders = listOf(IslandSlider(IslandSliderIds.VOLUME, 0.5f)),
        chips = listOf(IslandChip(IslandChipIds.MUTE, "Без звука", selected = false)),
    )

    @Test
    fun `перетаскивание меняет только свой слайдер`() {
        val updated = content.withSliderValue(IslandSliderIds.VOLUME, 0.8f)
        assertEquals(0.8f, updated.sliders.single().value)
        assertEquals("Медиа", updated.title)
    }

    @Test
    fun `значение слайдера зажимается в диапазон`() {
        assertEquals(0f, content.withSliderValue(IslandSliderIds.VOLUME, -3f).sliders.single().value)
        assertEquals(1f, content.withSliderValue(IslandSliderIds.VOLUME, 7f).sliders.single().value)
    }

    @Test
    fun `чип переключается независимо`() {
        val selected = content.withChipSelected(IslandChipIds.MUTE, true)
        assertTrue(selected.chips.single().selected)
        assertFalse(content.withChipSelected(IslandChipIds.MUTE, false).chips.single().selected)
    }
}
