package dev.kapsula.island.core.render

/**
 * Pixel-only header sizing shared by all expanded event cards.
 * A percentage may occupy the trailing column, but never the label column.
 * The same rule handles narrow screens and large font preferences.
 */
internal object CardHeaderColumns {
    private const val VALUE_FRACTION = 0.43f
    private const val MIN_LABEL_DP = 54f
    private const val VALUE_GAP_DP = 9f
    private const val MIN_VALUE_SP = 14f

    /** Space available to a numeric value, while preserving an actual title column. */
    fun valueRoom(availablePx: Float, density: Float): Float =
        minOf(
            availablePx.coerceAtLeast(0f) * VALUE_FRACTION,
            (availablePx - MIN_LABEL_DP * density - VALUE_GAP_DP * density).coerceAtLeast(0f),
        )

    /** Fit the entire percentage without an ellipsis, or return null to hide it. */
    fun valueFontSize(
        desiredPx: Float,
        measuredAtDesiredPx: Float,
        allowedPx: Float,
        density: Float,
    ): Float? {
        if (allowedPx <= 0f || measuredAtDesiredPx <= 0f) return null
        val scaled = desiredPx * minOf(1f, allowedPx / measuredAtDesiredPx)
        return scaled.takeIf { it >= MIN_VALUE_SP * density }
    }

    /** One dedicated row keeps an expand-chevron off headers when there are no sliders. */
    fun standaloneChevronRows(expandable: Boolean, sliderCount: Int): Int =
        if (expandable && sliderCount == 0) 1 else 0

    /** Rendered label width after the actual numeric glyphs have been measured. */
    fun labelRoom(availablePx: Float, measuredValuePx: Float, density: Float): Float =
        (availablePx - if (measuredValuePx > 0f) measuredValuePx + VALUE_GAP_DP * density else 0f)
            .coerceAtLeast(0f)
}
