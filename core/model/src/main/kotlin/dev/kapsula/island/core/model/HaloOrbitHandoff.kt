package dev.kapsula.island.core.model

/**
 * Pure visual ownership. Never changes the event's actual progress.
 * A single reversible fraction is shared by opening and closing.
 */
object HaloOrbitHandoff {
    private const val HANDOFF_END = 0.40f

    fun visibleFraction(
        pill: Float,
        card: Float,
        accessory: Float = 0f,
    ): Float {
        val occupied = maxOf(safeFraction(pill), safeFraction(card), safeFraction(accessory))
        return 1f - HaloTimeline.smooth((occupied / HANDOFF_END).coerceIn(0f, 1f))
    }

    private fun safeFraction(value: Float): Float = if (value.isFinite()) value.coerceIn(0f, 1f) else 1f
}
