@file:Suppress("MagicNumber") // ARGB-сдвиги: 16/8/0 — красный, зелёный, синий.

package dev.kapsula.island.core.ui.theme

/** Линейное смешивание двух ARGB-цветов: нужно для светлой схемы из тёмной рампы. */
internal fun blend(
    from: Long,
    to: Long,
    ratio: Float,
): Long {
    val r = blendChannel(from, to, ratio, 16)
    val g = blendChannel(from, to, ratio, 8)
    val b = blendChannel(from, to, ratio, 0)
    return 0xFF000000L or (r shl 16) or (g shl 8) or b
}

private fun blendChannel(
    from: Long,
    to: Long,
    ratio: Float,
    shift: Int,
): Long {
    val a = ((from shr shift) and 0xFF).toFloat()
    val b = ((to shr shift) and 0xFF).toFloat()
    return (a + (b - a) * ratio).toLong() and 0xFF
}
