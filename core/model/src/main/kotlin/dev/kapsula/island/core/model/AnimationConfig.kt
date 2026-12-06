package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Стиль движения острова (02 §4.3: «Пружина» и «Акцент» из 04). */
@Serializable
enum class MotionStyle {
    SPRING,
    ACCENT,

    // Keep the serialized names of retired styles so old preferences and backups load.
    LIQUID_FLOW,
    SILK_UNFOLD,
    PULSE_MORPH,
    CASCADE,
    CRT,
    APERTURE,
    EVENT_HORIZON,
    MAGIC_LAMP,
    HEXAGON,
    PHOENIX,
    ;

    val effective: MotionStyle
        get() =
            when (this) {
                LIQUID_FLOW, SILK_UNFOLD, PULSE_MORPH, CASCADE -> SPRING
                else -> this
            }

    companion object {
        val selectable = listOf(SPRING, ACCENT, CRT, APERTURE, EVENT_HORIZON, MAGIC_LAMP, HEXAGON, PHOENIX)
    }
}

/**
 * Настройки анимации (02 §4.3). «Скорость» делит длительности (04 §3),
 * «Вибрация» даёт короткий отклик
 * при раскрытии и сворачивании.
 */
@Serializable
data class AnimationConfig(
    val style: MotionStyle = MotionStyle.SPRING,
    val speedPercent: Int = 100,
    /** Legacy backup field. System blur is controlled only by GlassMaterialConfig. */
    val blur: Boolean = false,
    val vibration: Boolean = false,
    val randomMotion: Boolean = false,
) {
    /** Длительность раскрытия с учётом «Скорости» (F-04). */
    val expandDurationMs: Long
        get() = CardMotionProfile.scaledDuration(style, true, speedPercent)

    /** Длительность сворачивания с учётом «Скорости» (F-04). */
    val collapseDurationMs: Long
        get() = CardMotionProfile.scaledDuration(style, false, speedPercent)
}

/** Select only real, currently supported effects, never the deprecated aliases. */
fun AnimationConfig.nextMotion(
    previous: MotionStyle? = null,
    random: kotlin.random.Random = kotlin.random.Random.Default,
): MotionStyle = if (randomMotion) MotionStyle.selectable.filter { it != previous }.random(random) else style.effective

/** Reset capsule motion without changing the system blur preference. */
fun AnimationConfig.resetIslandMotion(): AnimationConfig = AnimationConfig(blur = blur)
