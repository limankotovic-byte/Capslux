package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.AnimationConfig
import dev.kapsula.island.core.model.MotionStyle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IslandMotionTest {

    @Test
    fun `стиль Акцент - раскрытие завершается к базовым 300 мс`() {
        val motion = IslandMotion(speedPercent = 100, style = IslandMotion.Style.ACCENT)

        motion.expand(nowMs = 0L)

        assertTrue(motion.tick(0L), "движение не началось")
        assertTrue(motion.tick(150L), "движение не должно закончиться на середине")
        assertFalse(motion.tick(300L), "движение не закончилось к 300 мс")
        assertEquals(1f, motion.progress)
        assertFalse(motion.isAnimating)
        assertTrue(motion.isExpanded)
    }

    @Test
    fun `стиль Пружина - раскрытие доводит до цели физикой`() {
        val motion = IslandMotion(style = IslandMotion.Style.SPRING)

        motion.expand(nowMs = 0L)

        var ticks = 0
        while (motion.isAnimating && ticks <= 45) {
            motion.tick(ticks * 16L)
            ticks++
        }
        assertTrue(ticks <= 45, "пружина не уложилась примерно в 700 мс")
        assertEquals(1f, motion.progress)
        assertTrue(motion.isExpanded)
    }

    @Test
    fun `стиль Пружина - есть видимый отскок`() {
        val motion = IslandMotion(style = IslandMotion.Style.SPRING)
        motion.expand(nowMs = 0L)
        var peak = 0f
        repeat(45) { tick ->
            motion.tick(tick * 16L)
            peak = maxOf(peak, motion.progress)
        }
        // Недодемпфированная пружина перелетает цель — это и даёт «пружинистость».
        assertTrue(peak >= 1.06f, "отскок не виден: максимум прогресса $peak")
        assertTrue(peak <= 1.14f, "отскок слишком большой: $peak")
    }

    @Test
    fun `сворачивание идёт от текущего прогресса`() {
        val motion = IslandMotion(speedPercent = 100, style = IslandMotion.Style.ACCENT)
        motion.expand(0L)
        motion.tick(150L) // ~середина раскрытия
        val atHalf = motion.progress

        motion.collapse(1000L)
        motion.tick(1000L)

        assertTrue(motion.progress in 0f..1f)
        assertTrue(motion.progress > atHalf - 0.05f, "прыжок прогресса при сворачивании")
    }

    @Test
    fun `alpha контента проявляется в конце раскрытия`() {
        val motion = IslandMotion(style = IslandMotion.Style.ACCENT)

        // До движения контента нет.
        assertEquals(0f, motion.contentAlpha(), 1e-3f)
        // Полное раскрытие → контент полностью виден.
        motion.expand(0L)
        motion.tick(300L)
        assertEquals(1f, motion.contentAlpha(), 1e-3f)
        // И снова исчезает при полном сворачивании.
        motion.collapse(0L)
        motion.tick(240L)
        assertEquals(0f, motion.contentAlpha(), 1e-3f)
    }

    @Test
    fun `скорость масштабирует длительность в пределах F-04`() {
        val slow = IslandMotion(speedPercent = 50, style = IslandMotion.Style.ACCENT)
        slow.expand(0L)
        slow.tick(0L)
        // 300 мс / 0.5 = 600 → clamp 440.
        assertTrue(slow.tick(439L))
        assertFalse(slow.tick(440L))

        val fast = IslandMotion(speedPercent = 200, style = IslandMotion.Style.ACCENT)
        fast.expand(0L)
        fast.tick(0L)
        // 300 мс / 2 = 150 → clamp 240.
        assertTrue(fast.tick(239L))
        assertFalse(fast.tick(240L))
    }

    @Test
    fun `elastic reverses without losing momentum and settles`() {
        val motion = IslandMotion(style = IslandMotion.Style.SPRING)
        motion.expand(0L)
        motion.tick(48L)
        val before = motion.progress
        motion.collapse(48L)
        motion.tick(49L)
        assertTrue(motion.progress > before)
        for (time in 65L..1200L step 16L) motion.tick(time)
        assertEquals(0f, motion.progress)
        assertFalse(motion.isAnimating)
    }

    @Test
    fun `CRT opens and closes with exact endpoints`() {
        val motion = IslandMotion(style = IslandMotion.Style.CRT)
        motion.expand(0L)
        assertTrue(motion.tick(180L))
        assertEquals(0f, motion.contentAlpha())
        assertTrue(motion.tick(430L))
        assertTrue(motion.contentAlpha() > 0f)
        assertFalse(motion.tick(570L))
        assertEquals(1f, motion.progress)
        motion.collapse(700L)
        assertTrue(motion.tick(935L))
        assertFalse(motion.tick(1170L))
        assertEquals(0f, motion.progress)
    }

    @Test
    fun `cinematic modes reverse from the current frame without jumping`() {
        val styles = listOf(
            MotionStyle.APERTURE, MotionStyle.EVENT_HORIZON, MotionStyle.MAGIC_LAMP, MotionStyle.HEXAGON,
        )
        for (style in styles) {
            val motion = IslandMotion()
            val config = AnimationConfig(style = style)
            motion.configure(config)
            motion.expand(0L)
            val halfTime = config.expandDurationMs / 2
            assertTrue(motion.tick(halfTime))
            val before = motion.progress
            assertEquals(0.5f, before, 0.001f)
            motion.collapse(halfTime)
            motion.tick(halfTime)
            assertEquals(before, motion.progress, 0.001f)
            assertFalse(motion.tick(halfTime + config.collapseDurationMs))
            assertEquals(0f, motion.progress)
            motion.expand(1000L)
            assertFalse(motion.tick(1000L + config.expandDurationMs))
            assertEquals(1f, motion.progress)
            assertEquals(1f, motion.contentAlpha())
        }
    }

    @Test
    fun `random mode does not repeat and keeps the same style until fully closed`() {
        val motion = IslandMotion()
        val config = AnimationConfig(randomMotion = true)
        motion.configure(config)
        var previous: MotionStyle? = null
        repeat(40) { cycle ->
            val now = cycle * 4000L
            motion.expand(now)
            val selected = motion.activeStyle
            assertTrue(selected in MotionStyle.selectable)
            assertTrue(selected != previous)
            for (t in 0L..1200L step 16L) motion.tick(now + t)
            assertEquals(1f, motion.progress)
            motion.configure(config.copy(speedPercent = 100))
            motion.collapse(now + 1500L)
            for (t in 0L..1200L step 16L) {
                motion.tick(now + 1500L + t)
                assertEquals(selected, motion.activeStyle)
            }
            assertEquals(0f, motion.progress)
            previous = selected
        }
    }

    @Test
    fun `retired cascade setting uses elastic physics`() {
        val motion = IslandMotion()
        motion.configure(AnimationConfig(style = MotionStyle.CASCADE))
        motion.expand(0L)
        var peak = 0f
        for (now in 0L..800L step 16L) {
            motion.tick(now)
            peak = maxOf(peak, motion.progress)
        }
        assertTrue(peak > 1f)
        assertEquals(1f, motion.progress)
    }

    @Test
    fun `resetToCollapsed обнуляет состояние`() {
        val motion = IslandMotion(style = IslandMotion.Style.ACCENT)
        motion.expand(0L)
        motion.tick(300L)

        motion.resetToCollapsed()

        assertEquals(0f, motion.progress)
        assertFalse(motion.isAnimating)
        assertFalse(motion.isExpanded)
    }
}
