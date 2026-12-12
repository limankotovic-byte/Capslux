package dev.kapsula.island.core.common.log

/**
 * Логгер с кольцевым буфером фиксированной ёмкости (09 Этап 0: «логгер с ring-buffer»).
 *
 * Потокобезопасен: пишут из сервисов, источников событий и UI одновременно.
 * Каждая запись дополнительно уходит в [Sink] — так приложение подключает
 * android.util.Log, не завязывая ядро на Android SDK.
 */
class RingBufferLogger(
    override val capacity: Int = DEFAULT_CAPACITY,
    private val clock: () -> Long = System::currentTimeMillis,
    private val sink: Sink? = null,
    private val redact: Boolean = false,
) : KapsulaLogger {
    init {
        require(capacity > 0) { "Ёмкость буфера должна быть положительной, получено: $capacity" }
    }

    fun interface Sink {
        fun log(entry: LogEntry)
    }

    private val buffer = arrayOfNulls<LogEntry>(capacity)
    private var writeIndex = 0
    private var size = 0

    override fun d(
        tag: String,
        message: String,
        error: Throwable?,
    ) = record(LogLevel.DEBUG, tag, message, error)

    override fun i(
        tag: String,
        message: String,
        error: Throwable?,
    ) = record(LogLevel.INFO, tag, message, error)

    override fun w(
        tag: String,
        message: String,
        error: Throwable?,
    ) = record(LogLevel.WARN, tag, message, error)

    override fun e(
        tag: String,
        message: String,
        error: Throwable?,
    ) = record(LogLevel.ERROR, tag, message, error)

    override fun entries(): List<LogEntry> =
        synchronized(this) {
            val result = ArrayList<LogEntry>(size)
            val oldest = (writeIndex - size + capacity) % capacity
            repeat(size) { i -> result += buffer[(oldest + i) % capacity]!! }
            result
        }

    override fun recent(count: Int): List<LogEntry> = entries().takeLast(count.coerceAtLeast(0))

    override fun clear() {
        synchronized(this) {
            buffer.fill(null)
            writeIndex = 0
            size = 0
        }
    }

    private fun record(
        level: LogLevel,
        tag: String,
        message: String,
        error: Throwable?,
    ) {
        val safe = if (error == null) level.name else error.javaClass.simpleName
        val entry =
            LogEntry(
                timestampMs = clock(),
                level = level,
                tag = tag,
                message = if (redact) safe else message,
                error = if (redact) null else error,
            )
        synchronized(this) {
            buffer[writeIndex] = entry
            writeIndex = (writeIndex + 1) % capacity
            if (size < capacity) size++
        }
        sink?.log(entry)
    }

    companion object {
        const val DEFAULT_CAPACITY: Int = 512
    }
}
