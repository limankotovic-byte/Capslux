package dev.kapsula.island.core.common.log

/** Fixed vocabulary only; no user-supplied strings can enter this channel. */
enum class DiagnosticEvent {
    GLASS_WINDOW_REJECTED,
    GLASS_RUNTIME_FAILED,
    GLASS_PLATFORM_UNAVAILABLE,
    POWER_SAVER_ENTERED,
}

object SafeDiagnostics {
    /** Потолок счётчика: отчёт не растёт бесконечно в долгоживущем процессе. */
    private const val MAX_COUNT = 100_000

    private val counts = mutableMapOf<DiagnosticEvent, Int>()

    @Synchronized
    fun record(event: DiagnosticEvent) {
        counts[event] = ((counts[event] ?: 0) + 1).coerceAtMost(MAX_COUNT)
    }

    @Synchronized
    fun snapshot(): Map<DiagnosticEvent, Int> = counts.toMap()
}

/** Never serialize raw messages, tags, exceptions or exact timestamps. */
object SafeLogSummary {
    fun countByLevel(entries: List<LogEntry>): Map<LogLevel, Int> =
        LogLevel.entries.associateWith { level -> entries.count { it.level == level } }
}

/** Latest overlay geometry only; no user content or identifiers. */
data class CameraDiagnosticGeometry(
    val screenWidth: Int,
    val screenHeight: Int,
    val capsuleLeft: Int,
    val capsuleTop: Int,
    val capsuleWidth: Int,
    val capsuleHeight: Int,
    val cameraCenterX: Int,
    val cameraCenterY: Int,
    val cameraDiameter: Int,
    val hasCameraAnchor: Boolean,
    val waterdrop: Boolean,
)

object SafeCameraDiagnostics {
    @Volatile
    private var latest: CameraDiagnosticGeometry? = null

    fun update(value: CameraDiagnosticGeometry?) {
        latest = value
    }

    fun snapshot(): CameraDiagnosticGeometry? = latest
}
