package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloTimelineTest {
    private val config = HaloConfig(pillDurationMs = 4_000)

    private fun task(
        progress: Float? = 0.5f,
        status: HaloStatus = HaloStatus.RUNNING,
    ) = HaloTask(
        id = "k1",
        sourcePackage = "org.mozilla.firefox",
        kind = HaloEventKind.DOWNLOAD,
        status = status,
        progress = progress,
    )

    /** ТЗ §2.1.3: пилюля видна 4 секунды, кольцо в это время ещё не показывается. */
    @Test
    fun `до конца показа пилюли кольцо не появляется`() {
        val state = HaloTimeline.state(task(), config, shownAtMillis = 0L, nowMillis = 3_900L)
        assertFalse(state.visible)
        assertEquals(0f, state.handoff)
    }

    /** ТЗ §2.1.4: переход занимает 350–650 мс и доходит до полного кольца. */
    @Test
    fun `переход пилюля кольцо укладывается в заданное окно`() {
        val start = HaloTimeline.state(task(), config, shownAtMillis = 0L, nowMillis = 4_000L)
        val middle = HaloTimeline.state(task(), config, shownAtMillis = 0L, nowMillis = 4_250L)
        val end = HaloTimeline.state(task(), config, shownAtMillis = 0L, nowMillis = 4_500L)
        assertEquals(0f, start.handoff)
        assertTrue(middle.handoff > 0f && middle.handoff < 1f)
        assertEquals(1f, end.handoff)
        assertTrue(HaloTimeline.HANDOFF_MS in 350L..650L)
    }

    @Test
    fun `после передачи кольцо держит измеренную долю`() {
        val state = HaloTimeline.state(task(progress = 0.68f), config, shownAtMillis = 0L, nowMillis = 10_000L)
        assertTrue(state.visible)
        assertEquals(0.68f, state.progress)
        assertEquals(1f, state.handoff)
        assertFalse(state.indeterminate)
    }

    @Test
    fun `неизвестный процент остаётся неизвестным`() {
        val state = HaloTimeline.state(task(progress = null), config, shownAtMillis = 0L, nowMillis = 10_000L)
        assertTrue(state.indeterminate)
        assertEquals(null, state.progress)
    }

    @Test
    fun `пилюля или скрытие не оставляют невидимое активное кольцо`() {
        for (mode in listOf(HaloUnknownProgress.PILL_ONLY, HaloUnknownProgress.HIDDEN)) {
            val state =
                HaloTimeline.state(
                    task(progress = null),
                    config.copy(unknownProgress = mode),
                    0L,
                    nowMillis = 10_000L,
                )
            assertEquals(HaloRingState.Hidden, state)
        }
    }

    /** ТЗ §2.3: пауза и простой приглушают кольцо, процент остаётся. */
    @Test
    fun `пауза и простой приглушают но не обнуляют процент`() {
        for (status in listOf(HaloStatus.PAUSED, HaloStatus.STALLED)) {
            val state = HaloTimeline.state(task(progress = 0.4f, status = status), config, 0L, nowMillis = 10_000L)
            assertTrue(state.dimmed, "status=$status")
            assertEquals(0.4f, state.progress)
            assertEquals(HaloTimeline.DIMMED_ALPHA, state.alpha, 0.001f)
            assertFalse(state.animating)
        }
    }

    /** ТЗ §2.1.7: 100 % этапа при активной операции — финализация, не «готово». */
    @Test
    fun `финализация помечается и не даёт импульса завершения`() {
        val state = HaloTimeline.state(task(progress = 1f, status = HaloStatus.FINALIZING), config, 0L, 10_000L)
        assertTrue(state.finalizing)
        assertEquals(0f, state.pulse)
        assertEquals(1f, state.progress)
    }

    @Test
    fun `успех даёт мягкий импульс и уход`() {
        val pulse =
            HaloTimeline.state(
                task = null,
                config = config,
                shownAtMillis = 0L,
                finishedAtMillis = 10_000L,
                finishedStatus = HaloStatus.SUCCEEDED,
                nowMillis = 10_300L,
            )
        assertTrue(pulse.visible)
        assertTrue(pulse.pulse > 0f)
        assertEquals(1f, pulse.progress)

        val fading =
            HaloTimeline.state(
                task = null,
                config = config,
                shownAtMillis = 0L,
                finishedAtMillis = 10_000L,
                finishedStatus = HaloStatus.SUCCEEDED,
                nowMillis = 11_000L,
            )
        assertTrue(fading.alpha < 1f)

        val gone =
            HaloTimeline.state(
                task = null,
                config = config,
                shownAtMillis = 0L,
                finishedAtMillis = 10_000L,
                finishedStatus = HaloStatus.SUCCEEDED,
                nowMillis = 12_000L,
            )
        assertFalse(gone.visible)
    }

    /** ТЗ §2.3: ошибка, отмена и неизвестный конец не дают успешного импульса. */
    @Test
    fun `ошибка отмена и неизвестный конец уходят без импульса успеха`() {
        for (status in listOf(HaloStatus.FAILED, HaloStatus.CANCELED, HaloStatus.UNKNOWN_END)) {
            val state =
                HaloTimeline.state(
                    null,
                    config,
                    0L,
                    finishedAtMillis = 1_000L,
                    finishedStatus = status,
                    nowMillis = 1_100L,
                )
            assertEquals(0f, state.pulse, "status=$status")
            assertEquals(status == HaloStatus.FAILED, state.failed, "status=$status")
            assertNull(state.progress, "status=$status не должен показывать заполненную дугу")
        }
    }

    @Test
    fun `выключенная передача из пилюли показывает кольцо сразу`() {
        val state =
            HaloTimeline.state(
                task(),
                config.copy(transferFromPill = false),
                shownAtMillis = 0L,
                nowMillis = HaloTimeline.HANDOFF_MS,
            )
        assertEquals(1f, state.handoff)
        assertTrue(state.visible)
    }

    @Test
    fun `без анимаций пилюля передаёт прогресс ровно по таймеру без импульса`() {
        val before = HaloTimeline.state(task(), config, 0L, nowMillis = 3_999L, animate = false)
        val after = HaloTimeline.state(task(), config, 0L, nowMillis = 4_000L, animate = false)
        val complete = HaloTimeline.state(null, config, 0L, 4_100L, HaloStatus.SUCCEEDED, 4_200L, animate = false)
        assertFalse(before.visible)
        assertTrue(after.visible)
        assertEquals(1f, after.handoff)
        assertFalse(after.animating)
        assertFalse(complete.visible)
    }

    @Test
    fun `неудачное завершение уходит с последней измеренной дугой`() {
        val state = HaloTimeline.state(null, config, 0L, 10_000L, HaloStatus.FAILED, 10_300L, finishedProgress = 0.42f)
        assertTrue(state.failed)
        assertEquals(0.42f, state.progress)
        assertFalse(state.indeterminate)
        assertEquals(0f, state.pulse)
    }

    @Test
    fun `короткий режим уводит кольцо не дожидаясь конца передачи`() {
        val brief = config.copy(untilTransferEnd = false)
        val during = HaloTimeline.state(task(), brief, 0L, nowMillis = 6_000L)
        val after =
            HaloTimeline.state(
                task(),
                brief,
                0L,
                nowMillis = 4_000L + HaloTimeline.HANDOFF_MS + HaloTimeline.BRIEF_HOLD_MS + HaloTimeline.EXIT_MS,
            )
        assertTrue(during.visible)
        assertFalse(after.visible)
    }

    @Test
    fun `пустое состояние не анимируется`() {
        val state = HaloTimeline.state(null, config, 0L, nowMillis = 5_000L)
        assertFalse(state.visible)
        assertFalse(state.animating)
    }

    /** ТЗ §11: при выключенном Halo Kapsula ведёт себя как прежде — кольца нет. */
    @Test
    fun `выключенный Halo не рисует кольцо даже для активной задачи`() {
        val off = config.copy(enabled = false)
        val running = HaloTimeline.state(task(), off, 0L, nowMillis = 10_000L)
        assertFalse(running.visible)
        assertFalse(running.animating)
        val finishing =
            HaloTimeline.state(
                null,
                off,
                0L,
                finishedAtMillis = 10_000L,
                finishedStatus = HaloStatus.SUCCEEDED,
                nowMillis = 10_100L,
            )
        assertFalse(finishing.visible)
        assertEquals(0f, finishing.pulse)
    }
}
