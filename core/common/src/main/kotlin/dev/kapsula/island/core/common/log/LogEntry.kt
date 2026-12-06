package dev.kapsula.island.core.common.log

/**
 * Одна запись журнала: время старта/события, уровень, тег, сообщение и — при наличии — ошибка.
 * Хранится только в памяти процесса (06 §1: без внешних SDK, данные не покидают устройство).
 */
data class LogEntry(
    val timestampMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val error: Throwable? = null,
)
