package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/**
 * Шрифт острова (02 §4). В оригинале 0.5.1 подэкран был заглушкой
 * «появится в следующем обновлении» — у нас подэкран реализован полноценно,
 * поэтому состав полей — наше решение по смыслу подписи строки.
 */
@Serializable
data class FontConfig(
    /** Stable identifier of a system or packaged font family. */
    val family: String = FAMILY_SYSTEM,
    /** Размер подписи в капсуле, sp. */
    val sizeSp: Int = 12,
    /** Бегущая строка для длинных значений. */
    val marquee: Boolean = false,
    /** Разрешить перенос подписи на вторую строку вместо усечения. */
    val twoLines: Boolean = false,
) {
    companion object {
        const val FAMILY_SYSTEM: String = "sans-serif"

        val FAMILIES: List<String> =
            listOf(
                FAMILY_SYSTEM,
                "sans-serif-medium",
                "sans-serif-condensed",
                "serif",
                "monospace",
                "exo2",
                "comfortaa",
                "unbounded",
                "jetbrainsmono",
            )

        const val MIN_SIZE_SP: Int = 9
        const val MAX_SIZE_SP: Int = 20
    }
}
