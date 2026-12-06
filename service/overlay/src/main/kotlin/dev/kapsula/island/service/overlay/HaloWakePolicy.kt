package dev.kapsula.island.service.overlay

internal object HaloWakePolicy {
    fun nextWake(
        now: Long,
        stallAt: Long,
        ownerWakeAt: Long,
        enter: Long,
        exit: Long,
        multiActivity: Boolean,
    ): Long = minOf(
        stallAt,
        ownerWakeAt,
        if (multiActivity) now + MULTI_ACTIVITY_REFRESH_MS else Long.MAX_VALUE,
        enter.takeIf { now < it } ?: Long.MAX_VALUE,
        exit.takeIf { now < it } ?: Long.MAX_VALUE,
    )

    private const val MULTI_ACTIVITY_REFRESH_MS = 1_000L
}
