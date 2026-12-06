package dev.kapsula.island.core.model

import kotlin.math.PI
import kotlin.math.sin

/** Reversible, bounded transition decoration. Does not represent measured progress. */
object HaloTransitionMath {
    /** Небольшой забег вперёд по шкале прогресса, чтобы частицы не отставали от кромки. */
    private const val TRAVEL_LEAD = 1.25f

    /** Доля разброса по индексу частицы, дающая живой строй вместо синхронной волны. */
    private const val TRAVEL_STAGGER = 0.25f

    fun fraction(coverage: Float): Float =
        HaloTimeline.smooth((if (coverage.isFinite()) coverage else 1f).coerceIn(0f, 1f))

    fun envelope(coverage: Float): Float = sin(PI * fraction(coverage)).toFloat().coerceIn(0f, 1f)

    fun particleTravel(
        coverage: Float,
        index: Int,
        count: Int,
    ): Float {
        val stagger = if (count > 1) index.coerceIn(0, count - 1).toFloat() / (count - 1) else 0f
        return HaloTimeline.smooth((fraction(coverage) * TRAVEL_LEAD - stagger * TRAVEL_STAGGER).coerceIn(0f, 1f))
    }
}
