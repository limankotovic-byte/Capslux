package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Анимация показа алерта (перечень анимаций уточняется на S3 по 08-design-system.md). */
@Serializable
enum class AlertAnimation { AUTO, NONE, FADE, SCALE }

/**
 * Конфигурация одного оповещения (06 §4: AlertConfig).
 * Настройки: вкл/выкл, длительность, сторона, значок, акцент, анимация — без лимитов (11 §2.1).
 */
@Serializable
data class AlertConfig(
    val kind: IslandKind = IslandKind.NONE,
    val enabled: Boolean = true,
    val durationMs: Long = 3000,
    val side: IslandSide? = null,
    val icon: String? = null,
    val accentColorArgb: Long? = null,
    val animation: AlertAnimation = AlertAnimation.AUTO,
)
