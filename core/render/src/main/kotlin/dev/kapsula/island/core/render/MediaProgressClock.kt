package dev.kapsula.island.core.render

/** Stable media clock extrapolation between sparse MediaSession updates. */
object MediaProgressClock {
    fun positionMs(
        reportedMs: Long,
        durationMs: Long,
        speed: Float,
        elapsedMs: Long,
    ): Long {
        if (durationMs <= 0L) return 0L
        val validSpeed = speed.takeIf { it.isFinite() && it > 0f } ?: 0f
        val delta = (elapsedMs.coerceAtLeast(0L) * validSpeed).toLong()
        return (reportedMs.coerceIn(0L, durationMs) + delta).coerceIn(0L, durationMs)
    }

}
