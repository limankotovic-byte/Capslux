package dev.kapsula.island.service.overlay

internal class LabelSwapMotion {
    var previousLabel: String? = null
        private set
    private var startedAt = 0L

    val isActive: Boolean get() = previousLabel != null

    fun start(old: String, new: String, now: Long): Boolean {
        if (old.isBlank() || old == new) return false
        previousLabel = old
        startedAt = now
        return true
    }

    fun fraction(now: Long): Float =
        if (!isActive) 1f else ((now - startedAt).toFloat() / DURATION_MS).coerceIn(0f, 1f)

    fun clear() {
        previousLabel = null
    }

    private companion object {
        const val DURATION_MS = 170f
    }
}
