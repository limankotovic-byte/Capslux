package dev.kapsula.island.core.model

/**
 * Кадр кольца: что рисовать в текущий момент. Считается чистой функцией
 * [HaloTimeline], поэтому проверяется тестом без Android и без кадрового цикла.
 */
data class HaloRingState(
    val visible: Boolean = false,
    val alpha: Float = 0f,
    /** Измеренная доля этапа; `null` — процент неизвестен (ТЗ §2.2). */
    val progress: Float? = null,
    val indeterminate: Boolean = false,
    /** Пауза или простой источника: процент сохраняется, вид приглушается (ТЗ §2.3). */
    val dimmed: Boolean = false,
    val failed: Boolean = false,
    /** Финализация: 100 % этапа ещё не означают завершения операции (ТЗ §2.1.7). */
    val finalizing: Boolean = false,
    /** Мягкий импульс завершения 0…1 (ТЗ §2.1.7). */
    val pulse: Float = 0f,
    /** 1 — кольцо полностью приняло прогресс из пилюли (ТЗ §2.1.4). */
    val handoff: Float = 0f,
) {
    val animating: Boolean
        get() = visible && (alpha < (if (dimmed) HaloTimeline.DIMMED_ALPHA else 1f) || handoff < 1f || pulse > 0f)

    companion object {
        val Hidden = HaloRingState()
    }
}

/**
 * Таймлайн Halo (ТЗ §2.1): пилюля видна заданное время, затем за 350–650 мс прогресс
 * передаётся в кольцо; завершение — импульс 0.4–0.8 с и уход 0.5–1.0 с.
 *
 * Пилюля и кольцо — разные окна и координаты, поэтому вместо физического morph
 * используется кроссфейд цветового акцента (ТЗ это допускает, §2.1.4).
 */
object HaloTimeline {
    /** Кроссфейд «пилюля → кольцо», внутри требуемых 350–650 мс. */
    const val HANDOFF_MS: Long = 500L

    /** Мягкий импульс завершения, внутри 0.4–0.8 с. */
    const val PULSE_MS: Long = 600L

    /** Уход кольца, внутри 0.5–1.0 с. */
    const val EXIT_MS: Long = 750L

    /** Режим «Halo без ожидания окончания»: сколько кольцо держится после передачи. */
    const val BRIEF_HOLD_MS: Long = 4_000L

    /** Приглушение при паузе и простое: процент читается, но не спорит с пилюлей. */
    const val DIMMED_ALPHA: Float = 0.55f

    fun state(
        task: HaloTask?,
        config: HaloConfig,
        shownAtMillis: Long,
        finishedAtMillis: Long? = null,
        finishedStatus: HaloStatus? = null,
        nowMillis: Long = 0L,
        finishedProgress: Float? = null,
        animate: Boolean = true,
        handoffMillis: Long = HANDOFF_MS,
        transition: HaloFusionTransition? = null,
    ): HaloRingState =
        when {
            // Выключенный Halo не рисует ничего: поведение Kapsula остаётся прежним (ТЗ §11).
            !config.enabled -> {
                HaloRingState.Hidden
            }

            task != null -> {
                if (config.showsRingFor(
                        task,
                    )
                ) {
                    active(task, config, shownAtMillis, nowMillis, animate, handoffMillis, transition)
                } else {
                    HaloRingState.Hidden
                }
            }

            finishedAtMillis != null && animate -> {
                finished(
                    finishedAtMillis,
                    finishedStatus,
                    nowMillis,
                    finishedProgress,
                )
            }

            else -> {
                HaloRingState.Hidden
            }
        }

    /** Активная задача: выдержка пилюли, кроссфейд в кольцо, приглушение и короткий режим. */
    private fun active(
        task: HaloTask,
        config: HaloConfig,
        shownAtMillis: Long,
        nowMillis: Long,
        animate: Boolean,
        handoffMillis: Long,
        transition: HaloFusionTransition?,
    ): HaloRingState {
        val delay = if (config.transferFromPill) config.pillDurationClampedMs.toLong() else 0L
        val elapsed = (nowMillis - shownAtMillis).coerceAtLeast(0L)
        val fade = if (animate) handoffMillis else 0L
        val handoff =
            if (fade > 0L) {
                HaloFusionMath.handoff((elapsed - delay).toFloat() / fade, transition)
            } else if (elapsed >=
                delay
            ) {
                1f
            } else {
                0f
            }
        val dimmed = task.status == HaloStatus.PAUSED || task.status == HaloStatus.STALLED
        val finalizing = task.status == HaloStatus.FINALIZING
        var alpha = handoff * if (dimmed) DIMMED_ALPHA else 1f
        if (!config.untilTransferEnd) {
            // Короткий режим: кольцо уходит само, не дожидаясь конца передачи.
            val exitAt = delay + BRIEF_HOLD_MS + fade
            alpha *=
                if (animate) {
                    1f - smooth((elapsed - exitAt).toFloat() / EXIT_MS)
                } else if (elapsed < exitAt) {
                    1f
                } else {
                    0f
                }
        }
        return HaloRingState(
            visible = alpha > 0f,
            alpha = alpha,
            progress = task.progress,
            indeterminate = task.progress == null,
            dimmed = dimmed,
            failed = task.status == HaloStatus.FAILED,
            finalizing = finalizing,
            handoff = handoff,
        )
    }

    /** После завершения: импульс только для подтверждённого успеха, затем уход. */
    private fun finished(
        finishedAtMillis: Long,
        status: HaloStatus?,
        nowMillis: Long,
        lastProgress: Float?,
    ): HaloRingState {
        val since = (nowMillis - finishedAtMillis).coerceAtLeast(0L)
        val success = status == HaloStatus.SUCCEEDED
        val pulseWindow = if (success) PULSE_MS else 0L
        if (since >= pulseWindow + EXIT_MS) return HaloRingState.Hidden
        val fade = smooth((since - pulseWindow).toFloat() / EXIT_MS)
        val progress = if (success) 1f else lastProgress
        return HaloRingState(
            visible = true,
            alpha = 1f - fade,
            progress = progress,
            indeterminate = progress == null,
            failed = status == HaloStatus.FAILED,
            pulse = if (success) pulseValue(since) else 0f,
            handoff = 1f,
        )
    }

    /** 0 → 1 → 0: свечение «дышит» и возвращается, не мигая. */
    private fun pulseValue(since: Long): Float {
        val half = PULSE_MS / 2L
        return if (since <= half) smooth(since.toFloat() / half) else smooth(1f - (since - half).toFloat() / half)
    }

    /** Сглаживание 0…1: вход и выход без резких границ. */
    internal fun smooth(value: Float): Float {
        val clamped = value.coerceIn(0f, 1f)
        return clamped * clamped * (SMOOTH_CUBIC - SMOOTH_QUADRATIC * clamped)
    }

    private const val SMOOTH_CUBIC = 3f
    private const val SMOOTH_QUADRATIC = 2f
}
