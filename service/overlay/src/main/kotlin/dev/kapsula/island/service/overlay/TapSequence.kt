package dev.kapsula.island.service.overlay

import kotlin.math.abs

/** Main-thread tap arbitration; the view owns the timer and cancels on competing gestures. */
internal class TapSequence(
    private val timeoutMs: Long,
    private val slopPx: Int,
) {
    data class Result(val count: Int, val x: Float, val y: Float)

    private var pending: Result? = null
    private var lastAtMs = 0L

    fun begin(nowMs: Long, x: Float, y: Float): Result? {
        val previous = pending ?: return null
        val separate = nowMs - lastAtMs > timeoutMs ||
            abs(x - previous.x) > slopPx || abs(y - previous.y) > slopPx
        return if (separate) confirm() else null
    }

    fun record(nowMs: Long, x: Float, y: Float, maxTaps: Int): Result? {
        pending = Result((pending?.count ?: 0) + 1, x, y)
        lastAtMs = nowMs
        return if (requireNotNull(pending).count >= maxTaps) confirm() else null
    }

    fun confirm(): Result? = pending.also { cancel() }

    fun cancel() {
        pending = null
        lastAtMs = 0L
    }
}
