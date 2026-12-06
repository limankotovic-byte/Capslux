package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.CompanionMotion
import dev.kapsula.island.core.render.IslandContent

internal class CompanionExchangeMotion {
    private val reveal = PillReveal()
    var previousMain: IslandContent? = null
        private set
    var previousCompanion: IslandContent? = null
        private set

    val isAnimating: Boolean get() = reveal.isAnimating
    val fraction: Float get() = reveal.fraction

    fun start(main: IslandContent?, companion: IslandContent, now: Long, speedPercent: Int) {
        previousMain = main
        previousCompanion = companion
        reveal.clear()
        reveal.move(
            visible = true,
            now = now,
            speedPercent = speedPercent,
            durationMs = CompanionMotion.exchangeDurationMs(speedPercent),
            linear = true,
        )
    }

    fun tick(now: Long): Boolean = reveal.tick(now)

    fun clear() {
        reveal.clear()
        previousMain = null
        previousCompanion = null
    }
}
