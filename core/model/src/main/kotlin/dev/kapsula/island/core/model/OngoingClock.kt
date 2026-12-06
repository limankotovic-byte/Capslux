package dev.kapsula.island.core.model

/**
 * A read-only, monotonic mirror of a provider-owned stopwatch or countdown.
 *
 * Android's notification chronometer publishes a `when` timestamp and a
 * count-down flag. We convert that timestamp to a monotonic snapshot at
 * observation time; Kapslux does not own or control the provider's clock.
 * Missing time is represented as null, never fabricated from notification age.
 */
enum class OngoingClockMode { STOPWATCH, COUNTDOWN }

data class OngoingClock(
    val mode: OngoingClockMode,
    val sampleTimeMs: Long?,
    val sampledAtElapsedRealtimeMs: Long,
    val running: Boolean,
    /** Only set if a provider exposes the actual original timer duration. */
    val totalDurationMs: Long? = null,
) {
    fun timeAt(nowElapsedRealtimeMs: Long): Long? {
        val sample = sampleTimeMs?.coerceAtLeast(0L) ?: return null
        val delta =
            if (running) {
                (nowElapsedRealtimeMs - sampledAtElapsedRealtimeMs).coerceAtLeast(0L)
            } else {
                0L
            }
        return when (mode) {
            OngoingClockMode.STOPWATCH -> (sample + delta).coerceAtLeast(0L)
            OngoingClockMode.COUNTDOWN -> (sample - delta).coerceAtLeast(0L)
        }
    }

    /** Total-timer progress only if the true total has been reported. */
    fun remainingFraction(nowElapsedRealtimeMs: Long): Float? {
        val total = totalDurationMs?.takeIf { it > 0L } ?: return null
        val left = if (mode == OngoingClockMode.COUNTDOWN) timeAt(nowElapsedRealtimeMs) else null
        return left?.let { (it.toDouble() / total).toFloat().coerceIn(0f, 1f) }
    }

    fun displayAt(nowElapsedRealtimeMs: Long): String {
        val millis = timeAt(nowElapsedRealtimeMs) ?: return "--:--"
        val seconds =
            if (mode == OngoingClockMode.COUNTDOWN) {
                (millis + MILLIS_PER_SECOND - 1L) / MILLIS_PER_SECOND
            } else {
                millis / MILLIS_PER_SECOND
            }
        val hours = seconds / SECONDS_PER_HOUR
        val minutes = seconds / SECONDS_PER_MINUTE % SECONDS_PER_MINUTE
        val rest = seconds % SECONDS_PER_MINUTE
        return if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:${rest.toString().padStart(2, '0')}"
        } else {
            "${(seconds / SECONDS_PER_MINUTE).toString().padStart(2, '0')}:${rest.toString().padStart(2, '0')}"
        }
    }

    companion object {
        const val MILLIS_PER_SECOND = 1_000L
        private const val SECONDS_PER_MINUTE = 60L
        private const val SECONDS_PER_HOUR = 3_600L
    }
}

/** Parse a provider's explicitly displayed time, without inferring duration. */
object OngoingClockText {
    private val time = Regex("""(?<!\d)(?:(\d{1,2}):)?(\d{1,2}):(\d{2})(?!\d)""")
    private const val HOURS_GROUP = 1
    private const val MINUTES_GROUP = 2
    private const val SECONDS_GROUP = 3
    private const val SECONDS_PER_MINUTE = 60L

    fun parse(text: String): Long? = time.find(text)?.let(::durationMillis)

    /** Minutes and seconds always participate in a match, so they cannot fail to parse. */
    private fun durationMillis(match: MatchResult): Long? {
        val hours = match.groupValues[HOURS_GROUP].takeIf(String::isNotEmpty)?.toLongOrNull() ?: 0L
        val minutes = match.groupValues[MINUTES_GROUP].toLong()
        val seconds = match.groupValues[SECONDS_GROUP].toLong()
        val accepted = (hours == 0L || minutes < SECONDS_PER_MINUTE) && seconds < SECONDS_PER_MINUTE
        return if (accepted) {
            ((hours * SECONDS_PER_MINUTE + minutes) * SECONDS_PER_MINUTE + seconds) *
                OngoingClock.MILLIS_PER_SECOND
        } else {
            null
        }
    }
}
