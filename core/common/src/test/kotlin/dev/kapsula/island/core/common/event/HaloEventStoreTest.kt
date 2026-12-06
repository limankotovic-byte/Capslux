package dev.kapsula.island.core.common.event

import dev.kapsula.island.core.model.HaloEventKind
import dev.kapsula.island.core.model.HaloFocusPolicy
import dev.kapsula.island.core.model.HaloSignal
import dev.kapsula.island.core.model.HaloSource
import dev.kapsula.island.core.model.HaloStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class HaloEventStoreTest {
    @BeforeEach
    fun reset() {
        HaloEventStore.clear()
    }

    private fun signal(
        key: String = "k1",
        progress: Float? = 0.4f,
        now: Long = 1_000L,
        kind: HaloEventKind = HaloEventKind.DOWNLOAD,
        text: String = "",
        removed: Boolean = false,
    ) = HaloSignal(
        key = key,
        packageName = "org.mozilla.firefox",
        kind = kind,
        title = "Song.flac",
        text = text,
        progress = progress,
        ongoing = !removed,
        nowMillis = now,
        removed = removed,
    )

    /** ТЗ §11: дубликаты уведомления не создают вторые задачи. */
    @Test
    fun `обновления одного уведомления склеиваются в одну задачу`() {
        repeat(20) { index ->
            HaloEventStore.update(signal(progress = index / 20f, now = 1_000L + index * 100L))
        }
        val snapshot = HaloEventStore.snapshot.value
        assertEquals(1, snapshot.tasks.size)
        assertEquals(0.95f, snapshot.tasks.single().progress)
        assertEquals(1_000L, snapshot.tasks.single().startedAtMillis, "начало не сдвигается обновлениями")
    }

    @Test
    fun `групповая сводка не попадает в список задач`() {
        HaloEventStore.update(
            HaloSignal(key = "group", packageName = "p", kind = HaloEventKind.DOWNLOAD, groupSummary = true),
        )
        assertEquals(0, HaloEventStore.snapshot.value.tasks.size)
    }

    @Test
    fun `первое наблюдение с нулём помечается как начинающееся`() {
        HaloEventStore.update(signal(progress = 0f))
        assertEquals(
            HaloStatus.STARTING,
            HaloEventStore.snapshot.value.tasks
                .single()
                .status,
        )
    }

    @Test
    fun `операция без процента сразу считается идущей`() {
        HaloEventStore.update(signal(progress = null))
        assertEquals(
            HaloStatus.RUNNING,
            HaloEventStore.snapshot.value.tasks
                .single()
                .status,
        )
    }

    @Test
    fun `удаление возвращает итоговое состояние и убирает задачу`() {
        HaloEventStore.update(signal())
        val finished = HaloEventStore.remove(signal(removed = true, text = "Загрузка завершена"))
        assertEquals(HaloStatus.SUCCEEDED, finished?.status)
        assertEquals(0, HaloEventStore.snapshot.value.tasks.size)
    }

    @Test
    fun `финальное обновление закрывает только отслеживаемую задачу и не повторяет завершение`() {
        HaloEventStore.update(signal(key = "a"))
        HaloEventStore.update(signal(key = "b"))
        val finished = signal(key = "a", progress = 1f, text = "Загрузка завершена", now = 2_000L).copy(ongoing = false)
        HaloEventStore.update(finished)
        assertNull(HaloEventStore.snapshot.value.byId("a"))
        assertNotNull(HaloEventStore.snapshot.value.byId("b"))
        assertEquals(
            HaloStatus.SUCCEEDED,
            HaloEventStore.completion.value
                ?.task
                ?.status,
        )
        HaloEventStore.dismissCompletion()
        HaloEventStore.update(finished)
        assertNull(HaloEventStore.completion.value)
    }

    @Test
    fun `пауза сохраняет предыдущий процент но новый этап может снова стать неопределённым`() {
        HaloEventStore.update(signal(progress = 0.68f))
        HaloEventStore.update(signal(progress = null, text = "Пауза").copy(ongoing = false))
        assertEquals(
            0.68f,
            HaloEventStore.snapshot.value
                .byId("k1")
                ?.progress,
        )
        HaloEventStore.update(signal(progress = null, text = "Установка"))
        assertNull(
            HaloEventStore.snapshot.value
                .byId("k1")
                ?.progress,
        )
    }

    @Test
    fun `уведомление без полосы не запускает задачу и может заменить активную полоску`() {
        val ordinary = signal(progress = null).copy(ongoing = false)
        HaloEventStore.update(ordinary)
        assertNull(HaloEventStore.snapshot.value.byId("k1"))
        HaloEventStore.update(signal())
        HaloEventStore.update(ordinary)
        assertNull(HaloEventStore.snapshot.value.byId("k1"))
        assertEquals(
            HaloStatus.UNKNOWN_END,
            HaloEventStore.completion.value
                ?.task
                ?.status,
        )
    }

    @Test
    fun `ошибка при нулевом прогрессе не создаёт активную задачу`() {
        HaloEventStore.update(signal(progress = 0f, text = "Ошибка сети"))
        assertNull(HaloEventStore.snapshot.value.byId("k1"))
        assertNull(HaloEventStore.completion.value)
    }

    /** ТЗ §2.3: нет обновлений — не ошибка, процент сохраняется. */
    @Test
    fun `молчание источника приглушает задачу но не теряет процент`() {
        HaloEventStore.update(signal(progress = 0.68f, now = 1_000L))
        HaloEventStore.markStalled(
            nowMillis = 1_000L + HaloEventStore.STALE_AFTER_MS,
            thresholdMs = HaloEventStore.STALE_AFTER_MS,
        )
        val task =
            HaloEventStore.snapshot.value.tasks
                .single()
        assertEquals(HaloStatus.STALLED, task.status)
        assertEquals(0.68f, task.progress)
    }

    @Test
    fun `пауза не переводится в приглушение`() {
        HaloEventStore.update(signal(progress = 0.5f, text = "Пауза"))
        HaloEventStore.markStalled(nowMillis = 100_000L, thresholdMs = 1_000L)
        assertEquals(
            HaloStatus.PAUSED,
            HaloEventStore.snapshot.value.tasks
                .single()
                .status,
        )
    }

    /** ТЗ §2.3: без явного результата не показываем ложное «Готово». */
    @Test
    fun `исчезновение без результата не даёт успеха`() {
        HaloEventStore.update(signal())
        val finished = HaloEventStore.remove(signal(removed = true))
        assertEquals(HaloStatus.UNKNOWN_END, finished?.status)
    }

    @Test
    fun `несколько задач держатся независимо`() {
        HaloEventStore.update(signal(key = "a", progress = 0.2f, now = 1_000L))
        HaloEventStore.update(signal(key = "b", progress = 0.8f, now = 2_000L))
        HaloEventStore.update(signal(key = "a", progress = 0.3f, now = 3_000L))
        assertEquals(2, HaloEventStore.snapshot.value.tasks.size)
        assertEquals(
            0.3f,
            HaloEventStore.snapshot.value
                .byId("a")
                ?.progress,
        )
        assertEquals(
            0.8f,
            HaloEventStore.snapshot.value
                .byId("b")
                ?.progress,
        )
    }

    @Test
    fun `фокус по умолчанию берёт последнюю активную с известным процентом`() {
        HaloEventStore.update(signal(key = "a", progress = null, now = 5_000L))
        HaloEventStore.update(signal(key = "b", progress = 0.5f, now = 1_000L))
        val focused = HaloEventStore.focused(HaloFocusPolicy.LAST_ACTIVE)
        assertEquals("b", focused?.id, "задача без процента уступает задаче с процентом")
    }

    @Test
    fun `приоритет источника ставит установку выше загрузки`() {
        HaloEventStore.update(signal(key = "download", kind = HaloEventKind.DOWNLOAD, now = 5_000L))
        HaloEventStore.update(signal(key = "install", kind = HaloEventKind.INSTALL, now = 1_000L))
        assertEquals("install", HaloEventStore.focused(HaloFocusPolicy.SOURCE_PRIORITY)?.id)
    }

    /** ТЗ §7, §9: приоритет пакета складывается с приоритетом вида события. */
    @Test
    fun `приоритет приложения перевешивает приоритет вида события`() {
        HaloEventStore.update(signal(key = "install", kind = HaloEventKind.INSTALL, now = 1_000L))
        HaloEventStore.update(signal(key = "transfer", kind = HaloEventKind.TRANSFER, now = 2_000L))
        val focused =
            HaloEventStore.focused(
                policy = HaloFocusPolicy.SOURCE_PRIORITY,
                allows = { true },
                priorityOf = { task -> if (task.id == "transfer") 10 else 0 },
            )
        assertEquals("transfer", focused?.id)
    }

    @Test
    fun `в режиме приоритета задача с неизвестным процентом может быть важнее`() {
        HaloEventStore.update(signal(key = "lower"))
        HaloEventStore.update(signal(key = "higher", progress = null))
        val selected =
            HaloEventStore.focused(HaloFocusPolicy.SOURCE_PRIORITY, { true }) {
                if (it.id == "higher") 1 else 0
            }
        assertEquals("higher", selected?.id)
    }

    /** ТЗ §9: выключенный пакет не попадает в фокус, даже если он самый свежий. */
    @Test
    fun `задача выключенного приложения не становится фокусной`() {
        HaloEventStore.update(signal(key = "older", progress = null, now = 1_000L))
        HaloEventStore.update(signal(key = "newer", progress = 0.9f, now = 2_000L))
        val focused =
            HaloEventStore.focused(
                policy = HaloFocusPolicy.LAST_ACTIVE,
                allows = { it.id != "newer" },
                priorityOf = { 0 },
            )
        assertEquals("older", focused?.id)
    }

    @Test
    fun `выбранная задача важнее правила`() {
        HaloEventStore.update(signal(key = "a", progress = 0.2f, now = 1_000L))
        HaloEventStore.update(signal(key = "b", progress = 0.9f, now = 5_000L))
        HaloEventStore.select("a")
        val focused = HaloEventStore.focused(HaloFocusPolicy.SELECTED)
        assertEquals("a", focused?.id)
        assertNotNull(
            HaloEventStore.snapshot.value
                .byId("a")
                ?.isUserSelected
                ?.let { focused },
        )
    }

    @Test
    fun `выключение модуля очищает состояние`() {
        HaloEventStore.update(signal())
        HaloEventStore.clear()
        assertEquals(true, HaloEventStore.snapshot.value.isEmpty)
        assertNull(HaloEventStore.focused(HaloFocusPolicy.LAST_ACTIVE))
    }

    @Test
    fun `уровень доверия сохраняется в задаче`() {
        HaloEventStore.update(
            HaloSignal(
                key = "txt",
                packageName = "org.example",
                kind = HaloEventKind.DOWNLOAD,
                progress = 0.5f,
                source = HaloSource.SAFE_TEXT_FALLBACK,
                nowMillis = 1L,
            ),
        )
        assertEquals(
            HaloSource.SAFE_TEXT_FALLBACK,
            HaloEventStore.snapshot.value.tasks
                .single()
                .source,
        )
    }

    @Test
    fun `notice keys are bounded and duplicate updates replace earlier entries`() {
        repeat(20) { index ->
            HaloEventStore.setNotice("org.telegram.messenger", index * 1_000L, "chat:$index")
        }
        assertEquals(16, HaloEventStore.flow.value.notices.size)
        HaloEventStore.setNotice("org.telegram.messenger", 24_000L, "chat:19")
        assertEquals(16, HaloEventStore.flow.value.notices.size)
        assertEquals(
            1,
            HaloEventStore.flow.value.notices
                .count { it.notificationKey == "chat:19" },
        )
    }

    @Test
    fun `dismissing a notification removes only its Halo reminder`() {
        HaloEventStore.setNotice("org.telegram.messenger", 1_000L, "tg:1")
        HaloEventStore.setNotice("com.google.android.gm", 2_000L, "gm:1")
        HaloEventStore.clearNotice("tg:1")
        assertEquals(1, HaloEventStore.flow.value.notices.size)
        assertEquals(
            "gm:1",
            HaloEventStore.flow.value.notice
                ?.notificationKey,
        )
        HaloEventStore.clear()
        assertEquals(0, HaloEventStore.flow.value.notices.size)
        assertNull(HaloEventStore.flow.value.notice)
    }
}
