package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Жесты на острове (09 Этап 4: 6 жестов). */
@Serializable
enum class GestureType { TAP, DOUBLE_TAP, LONG_PRESS, SWIPE_LEFT, SWIPE_RIGHT, SWIPE_DOWN, TRIPLE_TAP }

/**
 * Действие, назначенное жесту или правилу (06 §4: ActionSpec).
 * Идентификатор — строковый, чтобы редактор действия (S4) расширял каталог без миграций.
 */
@Serializable
data class ActionSpec(
    val id: String,
    val params: Map<String, String> = emptyMap(),
)

/** Привязка «жест → действие» (06 §4: GestureBinding). */
@Serializable
data class GestureBinding(
    val gesture: GestureType,
    val action: ActionSpec,
)
