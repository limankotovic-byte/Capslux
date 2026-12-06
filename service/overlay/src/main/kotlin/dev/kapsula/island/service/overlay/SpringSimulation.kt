package dev.kapsula.island.service.overlay

/**
 * Пружина — собственный пошаговый интегратор (04 §3: «пружина, шаг 1/256 за кадр»).
 * Чистая математика: продвигается дельтами времени, кадры задаёт движок извне.
 */
class SpringSimulation(
    stiffness: Double = STIFFNESS_DEFAULT,
    dampingRatio: Double = DAMPING_RATIO_DEFAULT,
    private val epsilon: Double = POSITION_EPSILON,
) {
    private var stiffness = stiffness
    private var dampingRatio = dampingRatio

    private var position = 0.0
    private var velocity = 0.0
    private var target = 0.0

    fun reset(position: Double, velocity: Double = 0.0) {
        this.position = position
        this.velocity = velocity
    }

    fun setTarget(target: Double) {
        this.target = target
    }

    /** Сменить параметры пружины без сброса позиции (например, при смене «Скорости»). */
    fun configure(
        stiffness: Double,
        dampingRatio: Double,
    ) {
        this.stiffness = stiffness
        this.dampingRatio = dampingRatio
    }

    /**
     * Продвигает физику на [deltaSeconds] фиксированными подшагами 1/256 с.
     * @return true, если цель достигнута (позиция и скорость в пределах epsilon).
     */
    fun advance(deltaSeconds: Double): Boolean {
        val damping = 2.0 * dampingRatio * kotlin.math.sqrt(stiffness)
        var remaining = deltaSeconds
        while (remaining > 0.0) {
            val dt = minOf(SUBSTEP_SECONDS, remaining)
            val acceleration = -stiffness * (position - target) - damping * velocity
            velocity += acceleration * dt
            position += velocity * dt
            remaining -= dt
        }
        return isSettled
    }

    val isSettled: Boolean
        get() = kotlin.math.abs(position - target) < epsilon && kotlin.math.abs(velocity) < VELOCITY_EPSILON

    val value: Double get() = position

    companion object {
        /** Шаг интегрирования: 1/256 с (04 §3). */
        const val SUBSTEP_SECONDS: Double = 1.0 / 256.0

        /** Значения по умолчанию — быстрая, слегка недодемпфированная пружина. */
        const val STIFFNESS_DEFAULT: Double = 170.0
        const val DAMPING_RATIO_DEFAULT: Double = 0.9

        const val POSITION_EPSILON: Double = 1e-3

        /** Скорость, ниже которой кадр считается неподвижным (доли/с). */
        const val VELOCITY_EPSILON: Double = 0.02
    }
}
