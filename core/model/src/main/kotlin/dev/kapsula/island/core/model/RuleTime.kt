package dev.kapsula.island.core.model

/**
 * Диапазон времени условия правила: «HH:mm-HH:mm» в минутах суток.
 * Живёт в модели, потому что нужен и движку правил, и редактору для проверки ввода.
 */
object RuleTime {
    /** Минуты суток для «HH:mm» или `null`, если строка не разобрана. */
    fun parseTime(value: String): Int? {
        val parts = value.trim().split(':')
        if (parts.size != TIME_PARTS) return null
        val hours = parts[0].toIntOrNull()
        val minutes = parts[1].toIntOrNull()
        val valid = hours != null && minutes != null && hours in 0..MAX_HOURS && minutes in 0..MAX_MINUTES
        return if (valid) hours * MINUTES_PER_HOUR + minutes else null
    }

    /** Границы диапазона в минутах суток или `null`, если строка не разобрана. */
    fun parseRange(range: String): Pair<Int, Int>? {
        val parts = range.split('-')
        if (parts.size != RANGE_PARTS) return null
        val start = parseTime(parts[0])
        val end = parseTime(parts[1])
        return if (start == null || end == null) null else start to end
    }

    /** Разобран ли диапазон: так редактор проверяет ввод, не зная текущего времени. */
    fun isRange(value: String): Boolean = parseRange(value) != null

    /**
     * Попадает ли время в диапазон. Конец меньше начала — диапазон через полночь:
     * «22:00-06:00» покрывает и вечер, и утро.
     */
    fun contains(
        range: String,
        minutesOfDay: Int,
    ): Boolean {
        val bounds = parseRange(range) ?: return false
        val (start, end) = bounds
        return if (start <= end) {
            minutesOfDay in start..end
        } else {
            minutesOfDay >= start || minutesOfDay <= end
        }
    }

    private const val MINUTES_PER_HOUR = 60
    private const val TIME_PARTS = 2
    private const val RANGE_PARTS = 2
    private const val MAX_HOURS = 23
    private const val MAX_MINUTES = 59
}
