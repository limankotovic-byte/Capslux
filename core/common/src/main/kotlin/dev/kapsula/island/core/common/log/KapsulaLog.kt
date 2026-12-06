package dev.kapsula.island.core.common.log

/**
 * Общий журнал приложения: и UI, и сервисы (доступность, уведомления, источники)
 * пишут в один ring-buffer, который читает «Центр надёжности» (09 Этап 5).
 * Приложение может подменить [logger] реализацией с выводом в android.util.Log.
 */
object KapsulaLog {
    @Volatile
    var logger: KapsulaLogger = RingBufferLogger()

    fun d(
        tag: String,
        message: String,
    ) = logger.d(tag, message)

    fun i(
        tag: String,
        message: String,
    ) = logger.i(tag, message)

    fun w(
        tag: String,
        message: String,
        error: Throwable? = null,
    ) = logger.w(tag, message, error)

    fun e(
        tag: String,
        message: String,
        error: Throwable? = null,
    ) = logger.e(tag, message, error)
}
