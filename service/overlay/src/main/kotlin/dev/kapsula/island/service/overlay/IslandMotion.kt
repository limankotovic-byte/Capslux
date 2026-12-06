package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.AnimationConfig
import dev.kapsula.island.core.model.CardMotionProfile
import dev.kapsula.island.core.model.CubicBezier
import dev.kapsula.island.core.model.MotionStyle
import dev.kapsula.island.core.model.MotionTokens
import dev.kapsula.island.core.model.nextMotion

/** Clock-driven card transitions; [AnimatorEngine] supplies frame timestamps. */
class IslandMotion(
    speedPercent: Int = 100,
    private var style: Style = Style.ACCENT,
) {
    enum class Style {
        /** Стиль «Акцент»: 300 мс, cubic-bezier(0.2, 0, 0, 1). */
        ACCENT,

        /** Стиль «Пружина»: быстрый физический отклик вместо временной кривой. */
        SPRING,
        CRT,
        APERTURE,
        EVENT_HORIZON,
        MAGIC_LAMP,
        HEXAGON,
        PHOENIX,
    }

    private var configuration = AnimationConfig(style = MotionStyle.valueOf(style.name))
    private var lastRandom: MotionStyle? = null
    val activeStyle: MotionStyle get() = MotionStyle.valueOf(style.name)

    var progress: Float = 0f
        private set

    private var speedPercent = speedPercent.coerceIn(
        MotionTokens.SPEED_MIN_PERCENT,
        MotionTokens.SPEED_MAX_PERCENT,
    )
    private var animation: TimedSegment? = null
    private val spring =
        SpringSimulation(
            stiffness = MotionTokens.ELASTIC_OPEN_STIFFNESS,
            dampingRatio = MotionTokens.ELASTIC_OPEN_DAMPING,
        )
    private var lastSpringFrame = 0L
    private var springStartedAt = 0L
    private var springTarget = 0f

    val isAnimating: Boolean
        get() = animation != null || !spring.isSettled

    val isExpanded: Boolean
        get() = !isAnimating && progress >= 1f

    fun configure(config: AnimationConfig) {
        speedPercent = config.speedPercent.coerceIn(MotionTokens.SPEED_MIN_PERCENT, MotionTokens.SPEED_MAX_PERCENT)
        configuration = config
        // A complete open/close cycle uses one style; setting changes apply on next opening.
        if (!isAnimating && progress == 0f && !config.randomMotion) {
            style = Style.valueOf(config.style.effective.name)
        }
    }

    /** Shared choice for the ordinary card and the separate accessory shell. */
    internal fun selectNextStyle(): MotionStyle {
        val selected = configuration.nextMotion(lastRandom)
        if (configuration.randomMotion) lastRandom = selected
        style = Style.valueOf(selected.name)
        return selected
    }

    fun expand(nowMs: Long) {
        if (!isAnimating && progress == 0f) selectNextStyle()
        moveTo(1f, nowMs)
    }

    fun collapse(nowMs: Long) = moveTo(0f, nowMs)

    private fun moveTo(target: Float, nowMs: Long) {
        val opening = target > 0f
        if (style == Style.SPRING) {
            // A running spring already holds its position and velocity; retarget it in place.
            if (animation != null || spring.isSettled) spring.reset(progress.toDouble())
            spring.setTarget(target.toDouble())
            spring.configure(
                MotionTokens.elasticStiffness(speedPercent, opening),
                if (opening) MotionTokens.ELASTIC_OPEN_DAMPING else MotionTokens.ELASTIC_CLOSE_DAMPING,
            )
            springTarget = target
            lastSpringFrame = nowMs
            springStartedAt = nowMs
            animation = null
        } else {
            spring.reset(progress.toDouble())
            spring.setTarget(progress.toDouble())
            val mode = MotionStyle.valueOf(style.name)
            val easing = CardMotionProfile.easing(mode, opening)
            val baseDuration = CardMotionProfile.scaledDuration(mode, opening, speedPercent)
            val duration = if (CardMotionProfile.isCinematic(mode)) {
                (baseDuration * kotlin.math.abs(target - progress)).toLong().coerceAtLeast(MIN_CINEMATIC_STEP_MS)
            } else baseDuration
            animation =
                TimedSegment(
                    progress,
                    target,
                    nowMs,
                    duration,
                    easing,
                )
        }
    }

    /**
     * Тик кадра. @return true, если движение продолжается.
     */
    fun tick(nowMs: Long): Boolean {
        val segment = animation
        return when {
            segment != null -> tickSegment(segment, nowMs)
            !spring.isSettled -> tickSpring(nowMs)
            else -> false
        }
    }

    private fun tickSegment(
        segment: TimedSegment,
        nowMs: Long,
    ): Boolean {
        val elapsed = (nowMs - segment.startMs).coerceAtLeast(0)
        val t = if (segment.durationMs <= 0) 1.0 else elapsed.toDouble() / segment.durationMs
        progress = (segment.from + (segment.to - segment.from) * segment.easing.transform(t)).toFloat()
        if (t >= 1.0) {
            progress = segment.to
            animation = null
            return false
        }
        return true
    }

    private fun tickSpring(nowMs: Long): Boolean {
        val elapsed = (nowMs - lastSpringFrame).coerceAtLeast(0)
        lastSpringFrame = nowMs
        val settled = spring.advance((elapsed / MILLIS_PER_SECOND).coerceAtMost(MAX_FRAME_SECONDS))
        progress = spring.value.toFloat()
        // Предохранитель: подвисший кадр не должен держать движение бесконечно.
        val timedOut = nowMs - springStartedAt > springTimeoutMs
        if (settled || timedOut) {
            progress = springTarget
            spring.reset(springTarget.toDouble())
            return false
        }
        return true
    }

    /** Предохранитель движения: медленная «Скорость» не должна растягивать анимацию. */
    private val springTimeoutMs: Long
        get() =
            (OVERLAY_SPRING_TIMEOUT_MS.toDouble() * SPEED_NORMAL_PERCENT / speedPercent)
                .coerceAtLeast(MIN_TIMEOUT_MS)
                .toLong()

    fun contentAlpha(phaseRatio: Float = MotionTokens.PHASE_SECOND_NARROW): Float =
        CardMotionProfile.contentAlpha(activeStyle, progress, phaseRatio)

    fun resetToCollapsed() {
        animation = null
        progress = 0f
        spring.reset(0.0)
        spring.setTarget(0.0)
    }

    private data class TimedSegment(
        val from: Float,
        val to: Float,
        val startMs: Long,
        val durationMs: Long,
        val easing: CubicBezier,
    )

    private companion object {
        const val MILLIS_PER_SECOND = 1_000.0
        const val MAX_FRAME_SECONDS = 0.064
        const val SPEED_NORMAL_PERCENT = 100.0

        /** Предохранитель: даже при сбое кадра движение завершится. */
        const val OVERLAY_SPRING_TIMEOUT_MS = 1_200L
        const val MIN_TIMEOUT_MS = 400.0

        /** Один кадр при 60 Гц: кинематографический профиль не сжимается короче. */
        const val MIN_CINEMATIC_STEP_MS = 16L

    }
}
