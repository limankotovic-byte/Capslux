package dev.kapsula.island.core.model

/**
 * Снимок наблюдения за уведомлением — вход классификатора. Собирается адаптером
 * уведомлений, поэтому классификатор остаётся чистой функцией и проверяется тестом.
 */
data class HaloSignal(
    /** Стабильный ключ задачи: `sbn.key` (или равнозначная ему комбинация). */
    val key: String,
    val packageName: String,
    val kind: HaloEventKind,
    val title: String = "",
    val text: String = "",
    val subText: String = "",
    /** Доля 0f..1f из структурированных полей или из ограниченного текстового разбора. */
    val progress: Float? = null,
    val indeterminate: Boolean = false,
    val ongoing: Boolean = true,
    /** Сводка группы: не создаёт отдельную задачу (ТЗ §6.2). */
    val groupSummary: Boolean = false,
    val source: HaloSource = HaloSource.STRUCTURED_NOTIFICATION,
    val nowMillis: Long = 0L,
    /** Уведомление исчезло: результат берём только из явного текста, иначе UNKNOWN_END. */
    val removed: Boolean = false,
    val direction: TransferDirection? = null,
)

/**
 * Классификация наблюдения в задачу (ТЗ §2.2, §2.3, §6):
 * пауза, ошибка, отмена, финализация и честный «неизвестный конец».
 *
 * Ключевое правило: 100 % скачивания — это не «готово», если источник продолжает
 * отчитываться об операции (идёт установка или финализация).
 */
object HaloClassifier {
    /** Порог «этап дошёл до конца»: значения ниже считаются незавершёнными. */
    const val COMPLETE_THRESHOLD: Float = 1f

    fun classify(signal: HaloSignal): HaloTask? {
        if (signal.groupSummary) return null
        val haystack = statusText(signal)
        val progress = signal.progress?.takeIf { !signal.indeterminate && it.isFinite() }?.coerceIn(0f, 1f)
        val status = statusOf(signal, haystack, progress)
        return HaloTask(
            id = signal.key,
            sourcePackage = signal.packageName,
            kind = signal.kind,
            status = status,
            progress = progress,
            stage = stageOf(haystack, signal.kind, status),
            lastSourceUpdateMillis = signal.nowMillis,
            source = signal.source,
            startedAtMillis = signal.nowMillis,
            title = signal.title,
            direction = signal.direction,
        )
    }

    private fun statusText(signal: HaloSignal): String =
        FILENAME.replace("${signal.title} ${signal.text} ${signal.subText}".lowercase(), " ")

    private fun statusOf(
        signal: HaloSignal,
        haystack: String,
        progress: Float?,
    ): HaloStatus =
        when {
            signal.removed -> explicitEnd(haystack)
            hasAny(haystack, ERROR_KEYS) -> HaloStatus.FAILED
            hasAny(haystack, CANCEL_KEYS) -> HaloStatus.CANCELED
            hasAny(haystack, PAUSE_KEYS) -> HaloStatus.PAUSED
            !signal.ongoing && isSuccess(haystack) -> HaloStatus.SUCCEEDED
            progress == null -> HaloStatus.RUNNING
            progress >= COMPLETE_THRESHOLD -> HaloStatus.FINALIZING
            else -> HaloStatus.RUNNING
        }

    /** Исчезновение уведомления без явного результата — закрываем как неизвестный конец. */
    private fun explicitEnd(haystack: String): HaloStatus =
        when {
            hasAny(haystack, ERROR_KEYS) -> HaloStatus.FAILED
            hasAny(haystack, CANCEL_KEYS) -> HaloStatus.CANCELED
            isSuccess(haystack) -> HaloStatus.SUCCEEDED
            else -> HaloStatus.UNKNOWN_END
        }

    private fun stageOf(
        haystack: String,
        kind: HaloEventKind,
        status: HaloStatus,
    ): HaloStage? =
        when {
            status == HaloStatus.FINALIZING -> HaloStage.FINALIZING
            hasAny(haystack, INSTALL_KEYS) -> HaloStage.INSTALL
            kind == HaloEventKind.INSTALL -> HaloStage.INSTALL
            kind == HaloEventKind.TRANSFER -> HaloStage.TRANSFER
            kind == HaloEventKind.DOWNLOAD -> HaloStage.DOWNLOAD
            else -> null
        }

    private fun hasAny(
        haystack: String,
        keys: List<String>,
    ): Boolean = keys.any(haystack::contains)

    // Русские и английские формулировки системных и сторонних приложений.
    private val ERROR_KEYS =
        listOf("ошибка", "не удалось", "сбой", "error", "failed", "failure", "unsuccessful")
    private val CANCEL_KEYS = listOf("отмен", "cancel", "aborted")
    private val PAUSE_KEYS = listOf("пауза", "приостанов", "paused", "waiting", "ожидание")

    // Android использует ICU: JVM-флаг (?U) не поддерживается. Категории Unicode явные.
    private const val WORD_CHAR = """\p{L}\p{M}\p{N}_"""
    private const val WORD_START = "(?<![$WORD_CHAR])"
    private const val WORD_END = "(?![$WORD_CHAR])"
    private val FILENAME = Regex("""[$WORD_CHAR-]+(?:\.[$WORD_CHAR-]+)*\.[a-z0-9]{1,8}$WORD_END""")

    private fun isSuccess(text: String): Boolean = !INCOMPLETE.containsMatchIn(text) && SUCCESS.containsMatchIn(text)

    private val INCOMPLETE =
        Regex(
            """$WORD_START(?:not\s+(?:yet\s+)?(?:completed?|finished|done)|""" +
                """не\s+(?:заверш[её]н[$WORD_CHAR]*|скачан[$WORD_CHAR]*|готово))$WORD_END""",
        )
    private val SUCCESS =
        Regex(
            """$WORD_START(?:заверш[её]н[аоы]?|скачан[аоы]?|готово|""" +
                """completed?|finished|done|successful(?:ly)?)$WORD_END(?![.-][$WORD_CHAR])""",
        )
    private val INSTALL_KEYS = listOf("установ", "install", "финализац", "finaliz")
}
