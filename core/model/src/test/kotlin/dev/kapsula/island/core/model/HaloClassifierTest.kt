package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class HaloClassifierTest {
    private fun signal(
        progress: Float? = 0.4f,
        text: String = "",
        title: String = "Song.flac",
        kind: HaloEventKind = HaloEventKind.DOWNLOAD,
        ongoing: Boolean = true,
        groupSummary: Boolean = false,
        removed: Boolean = false,
        indeterminate: Boolean = false,
    ) = HaloSignal(
        key = "0|dev.kapsula|1|null|10",
        packageName = "org.mozilla.firefox",
        kind = kind,
        title = title,
        text = text,
        progress = progress,
        indeterminate = indeterminate,
        ongoing = ongoing,
        groupSummary = groupSummary,
        nowMillis = 1_000L,
        removed = removed,
    )

    @Test
    fun `групповая сводка не создаёт задачу`() {
        assertNull(HaloClassifier.classify(signal(groupSummary = true)))
    }

    /** ТЗ §11: 100 % загрузки не приравнивается к завершению установки. */
    @Test
    fun `сто процентов при активной операции остаются финализацией`() {
        val task = HaloClassifier.classify(signal(progress = 1f, ongoing = true))
        assertEquals(HaloStatus.FINALIZING, task?.status)
        assertEquals(true, task?.isFinalStage)
    }

    @Test
    fun `сто процентов после закрытия операции это успех`() {
        val task = HaloClassifier.classify(signal(progress = 1f, ongoing = false, text = "Скачано"))
        assertEquals(HaloStatus.SUCCEEDED, task?.status)
    }

    @Test
    fun `без явного успеха даже полная полоса не означает готовность`() {
        assertEquals(HaloStatus.FINALIZING, HaloClassifier.classify(signal(1f, ongoing = false))?.status)
        assertEquals(HaloStatus.RUNNING, HaloClassifier.classify(signal(0.999f))?.status)
    }

    @Test
    fun `явно неопределённый прогресс и некорректные числа не становятся процентом`() {
        assertNull(HaloClassifier.classify(signal(0.42f, indeterminate = true))?.progress)
        assertNull(HaloClassifier.classify(signal(Float.NaN))?.progress)
        assertNull(HaloClassifier.classify(signal(Float.POSITIVE_INFINITY))?.progress)
    }

    @Test
    fun `имя файла и отрицание не считаются сообщением о результате`() {
        assertEquals(HaloStatus.RUNNING, HaloClassifier.classify(signal(title = "error.log"))?.status)
        listOf("not completed", "не завершено", "incomplete", "Завершение загрузки", "complete.zip").forEach { text ->
            assertEquals(
                HaloStatus.UNKNOWN_END,
                HaloClassifier.classify(signal(removed = true, text = text))?.status,
                text,
            )
        }
    }

    @Test
    fun `стадии распознаются по тексту источника`() {
        assertEquals(HaloStage.INSTALL, HaloClassifier.classify(signal(text = "Установка…"))?.stage)
        assertEquals(HaloStage.FINALIZING, HaloClassifier.classify(signal(progress = 1f))?.stage)
        assertEquals(HaloStage.TRANSFER, HaloClassifier.classify(signal(kind = HaloEventKind.TRANSFER))?.stage)
        assertEquals(HaloStage.DOWNLOAD, HaloClassifier.classify(signal())?.stage)
    }

    @Test
    fun `пауза ошибка и отмена различаются`() {
        assertEquals(HaloStatus.PAUSED, HaloClassifier.classify(signal(text = "Загрузка приостановлена"))?.status)
        assertEquals(HaloStatus.PAUSED, HaloClassifier.classify(signal(text = "Paused"))?.status)
        assertEquals(HaloStatus.FAILED, HaloClassifier.classify(signal(text = "Не удалось скачать файл"))?.status)
        assertEquals(HaloStatus.FAILED, HaloClassifier.classify(signal(text = "Download failed"))?.status)
        assertEquals(HaloStatus.CANCELED, HaloClassifier.classify(signal(text = "Загрузка отменена"))?.status)
    }

    /** ТЗ §2.3 и §11: исчезновение без результата не даёт ложного «Готово». */
    @Test
    fun `исчезновение без результата закрывается как неизвестный конец`() {
        val task = HaloClassifier.classify(signal(removed = true))
        assertEquals(HaloStatus.UNKNOWN_END, task?.status)
        assertEquals(false, task?.status?.isFinished?.let { it && task.status == HaloStatus.SUCCEEDED })
    }

    @Test
    fun `исчезновение с явным результатом даёт итоговое состояние`() {
        assertEquals(HaloStatus.SUCCEEDED, HaloClassifier.classify(signal(removed = true, text = "Завершено"))?.status)
        assertEquals(HaloStatus.FAILED, HaloClassifier.classify(signal(removed = true, text = "Ошибка сети"))?.status)
        assertEquals(HaloStatus.CANCELED, HaloClassifier.classify(signal(removed = true, text = "Отменено"))?.status)
    }

    @Test
    fun `процент зажимается и неизвестный процент остаётся неизвестным`() {
        assertEquals(1f, HaloClassifier.classify(signal(progress = 1.5f, ongoing = false))?.progress)
        assertEquals(0f, HaloClassifier.classify(signal(progress = -0.2f))?.progress)
        val unknown = HaloClassifier.classify(signal(progress = null, indeterminate = true))
        assertNull(unknown?.progress)
        assertEquals(HaloStatus.RUNNING, unknown?.status)
    }

    @Test
    fun `текст не превращает произвольное сообщение в загрузку`() {
        // Классификатор не решает, «трансфер ли это»: вид события задаёт адаптер.
        val message =
            HaloClassifier.classify(
                signal(kind = HaloEventKind.MESSAGE, progress = null, text = "Привет, 50 % скидка"),
            )
        assertEquals(HaloEventKind.MESSAGE, message?.kind)
        assertNull(message?.progress)
    }
}
