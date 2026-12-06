package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.IslandState

/**
 * A companion reveal may start only when the compact parent is actually drawn.
 * Otherwise its 760 ms timeline would be spent behind an expanded card.
 */
internal object CompanionVisibilityGate {
    /** A queued event has not started its reveal; fraction zero is not dismissal. */
    fun shouldRetire(queued: Boolean, animating: Boolean, targetVisible: Boolean): Boolean =
        !queued && !animating && !targetVisible

    fun isReady(
        state: IslandState,
        cardProgress: Float,
        cardAnimating: Boolean,
        pillAnimating: Boolean,
    ): Boolean {
        val settledPosition = cardProgress.isFinite() && cardProgress <= 0f
        val notTransitioning = !cardAnimating && !pillAnimating
        return state == IslandState.COLLAPSED && settledPosition && notTransitioning
    }
}
