package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/**
 * Тип события острова. Каталог из 32 оповещений заполняется на этапе 2 (S2, 09),
 * поэтому идентичность задаётся строкой, а не enum — каталог расширяется без миграций схемы.
 */
@Serializable
@JvmInline
value class IslandKind(
    val id: String,
) {
    companion object {
        /** Пустая капсула без события. */
        val NONE = IslandKind("none")
    }
}

/** Сторона экрана, у которой прижата капсула. */
@Serializable
enum class IslandSide { LEFT, RIGHT }

/** Направление раскрытия капсулы (уточняется на S1 вместе с GeometryCalibrator). */
@Serializable
enum class ExpandDirection { AUTO, LEFT, RIGHT }
