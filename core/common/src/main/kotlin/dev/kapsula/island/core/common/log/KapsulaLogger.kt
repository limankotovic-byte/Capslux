package dev.kapsula.island.core.common.log

/**
 * Единый контракт логгера проекта. Реализация с ring-buffer — [RingBufferLogger];
 * в «Центре надёжности» журнал читается через [entries] / [recent].
 */
interface KapsulaLogger {
    val capacity: Int

    fun d(
        tag: String,
        message: String,
        error: Throwable? = null,
    )

    fun i(
        tag: String,
        message: String,
        error: Throwable? = null,
    )

    fun w(
        tag: String,
        message: String,
        error: Throwable? = null,
    )

    fun e(
        tag: String,
        message: String,
        error: Throwable? = null,
    )

    /** Снимок буфера, от старых к новым. */
    fun entries(): List<LogEntry>

    /** Последние [count] записей (или меньше, если буфер ещё не полон). */
    fun recent(count: Int): List<LogEntry>

    /** Полная очистка буфера (например, после экспорта журнала пользователем). */
    fun clear()
}
