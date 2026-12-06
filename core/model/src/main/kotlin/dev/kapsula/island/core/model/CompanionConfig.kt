package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Форма второй капсулы (09 Этап 4.5: 4 формы; 02 §4.4 — «СТИЛЬ ПРОГРЕССА»). */
@Serializable
enum class CompanionShape {
    PILL,
    ROUNDED_SQUARE,
    SHARP,

    // Kept only to decode old settings/backups; rendered as SHARP.
    SHARP_BEARD,

    ;

    val visibleShape: CompanionShape get() = if (this == SHARP_BEARD) SHARP else this
}

/** Как новая капсула отделяется от основной. */
@Serializable
enum class CompanionSeparation { DROP, POP, SLIDE }

/** Конфигурация второй капсулы (06 §4: CompanionConfig). */
@Serializable
data class CompanionConfig(
    val enabled: Boolean = false,
    val side: IslandSide = IslandSide.LEFT,
    val gapDp: Int = 8,
    val shape: CompanionShape = CompanionShape.PILL,
    val separation: CompanionSeparation = CompanionSeparation.DROP,
    /** Прогресс-кольцо вокруг второй капсулы (02 §4.4: раздел «ПРОГРЕСС»). */
    val progressRing: Boolean = false,
    val kind: IslandKind = IslandKind.NONE,
    val verticalOffsetDp: Int = 0,
)
