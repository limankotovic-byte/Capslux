package dev.kapsula.island.service.reliability

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicReference

/**
 * Отметка службы пишется в память общего процесса, а не на диск: старую отметку
 * нельзя принимать за работу службы после перезапуска. На стороне UI и watchdog
 * её возраст считается по uptime, который не включает глубокий сон устройства.
 */
object HeartbeatRecorder {

    /** Свежая отметка — не старше этого окна. */
    const val STALE_WINDOW_MS: Long = 90_000L

    internal const val INTERVAL_MS: Long = 30_000L
    private val heartbeat = Heartbeat(SystemClock::uptimeMillis)

    /** Вызывается на главном потоке службы, пока она подключена и остров включён. */
    suspend fun recordUntilCancelled(): Unit = heartbeat.recordUntilCancelled()

    internal fun ageMs(): Long? = heartbeat.ageMs()
}

internal class Heartbeat(
    private val uptimeMs: () -> Long,
) {
    private class Session(
        @Volatile var lastMarkMs: Long,
    )

    private val active = AtomicReference<Session?>()

    suspend fun recordUntilCancelled() {
        val session = Session(uptimeMs())
        active.set(session)
        try {
            while (true) {
                delay(HeartbeatRecorder.INTERVAL_MS)
                session.lastMarkMs = uptimeMs()
            }
        } finally {
            active.compareAndSet(session, null)
        }
    }

    fun ageMs(): Long? = active.get()?.lastMarkMs?.let { (uptimeMs() - it).coerceAtLeast(0L) }
}

internal object ProcessStarts {
    private const val PREFS_NAME = "kapsula_reliability"
    private const val KEY_TIMESTAMPS = "process_start_timestamps"

    fun record(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val prefs = prefs(context)
        val timestamps = recent(prefs, nowMs) + nowMs
        prefs.edit().putString(KEY_TIMESTAMPS, timestamps.joinToString(",")).apply()
    }

    fun count(context: Context, nowMs: Long): Int = recent(prefs(context), nowMs).size

    private fun recent(prefs: SharedPreferences, nowMs: Long): List<Long> =
        prefs.getString(KEY_TIMESTAMPS, null).orEmpty().split(',')
            .mapNotNull(String::toLongOrNull)
            .filter { ReliabilityMath.isWithinDay(it, nowMs) }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
