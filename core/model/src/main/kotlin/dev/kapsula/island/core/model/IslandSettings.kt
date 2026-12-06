package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/**
 * Позиция, размер, направление раскрытия и скрытие острова (06 §4: IslandSettings).
 * Поля-«скрытия» соответствуют четырём пунктам «Скрывать остров» из 09 Этап 3.
 */
@Serializable
data class IslandSettings(
    /** Главный переключатель острова (hero-карточка «Активен» / «Выключен»). */
    val enabled: Boolean = true,
    val side: IslandSide = IslandSide.RIGHT,
    val expandDirection: ExpandDirection = ExpandDirection.AUTO,
    /** Ширина капсулы в dp; 0 — подгонять по вырезу камеры. */
    val widthDp: Int = 0,
    /** Высота капсулы в dp; 0 — подгонять по вырезу камеры. */
    val heightDp: Int = 0,
    val horizontalOffsetPx: Int = 0,
    val verticalOffsetPx: Int = 0,
    val iconInsetDp: Int = 8,
    /** «Развернутый остров» — отдельная карточка под камерой вместо общей капсулы. */
    val expandedAsCard: Boolean = false,
    val hideOnLauncher: Boolean = false,
    val hideOnLockScreen: Boolean = false,
    val hideOnFullscreen: Boolean = false,
    val hideOnKeyboard: Boolean = false,
    /** «Скрывать в выбранных приложениях» — пакеты, в которых остров не показывается. */
    val hiddenPackages: List<String> = emptyList(),
    val cameraPlacement: CameraPlacement = CameraPlacement.AUTO,
    val requireUnlockForGestures: Boolean = false,
    /** Centered edge-attached notch, compatible with the earlier waterdrop setting. */
    val waterdrop: Boolean = false,
    val calibrationPreset: IslandCalibrationPreset? = null,
)

/** A saved geometry snapshot, independent of other island preferences. */
@Serializable
data class IslandCalibrationPreset(
    val cameraPlacement: CameraPlacement = CameraPlacement.AUTO,
    val side: IslandSide = IslandSide.RIGHT,
    val expandDirection: ExpandDirection = ExpandDirection.AUTO,
    val widthDp: Int = 0,
    val heightDp: Int = 0,
    val horizontalOffsetPx: Int = 0,
    val verticalOffsetPx: Int = 0,
    val iconInsetDp: Int = 8,
    val waterdrop: Boolean = false,
    val expandedAsCard: Boolean = false,
) {
    fun applyTo(settings: IslandSettings): IslandSettings =
        settings.copy(
            cameraPlacement = cameraPlacement,
            side = side,
            expandDirection = expandDirection,
            widthDp = widthDp,
            heightDp = heightDp,
            horizontalOffsetPx = horizontalOffsetPx,
            verticalOffsetPx = verticalOffsetPx,
            iconInsetDp = iconInsetDp,
            waterdrop = waterdrop,
            expandedAsCard = expandedAsCard,
        )

    companion object {
        fun capture(settings: IslandSettings): IslandCalibrationPreset =
            IslandCalibrationPreset(
                cameraPlacement = settings.cameraPlacement,
                side = settings.side,
                expandDirection = settings.expandDirection,
                widthDp = settings.widthDp,
                heightDp = settings.heightDp,
                horizontalOffsetPx = settings.horizontalOffsetPx,
                verticalOffsetPx = settings.verticalOffsetPx,
                iconInsetDp = settings.iconInsetDp,
                waterdrop = settings.waterdrop,
                expandedAsCard = settings.expandedAsCard,
            )
    }
}

/** Ручной ориентир на прошивках, которые неверно сообщают координаты объектива. */
@Serializable
enum class CameraPlacement {
    AUTO,
    LEFT,
    CENTER,
    RIGHT,
    ;

    fun anchorX(
        width: Int,
        edgeInset: Int,
    ): Int? {
        val inset = edgeInset.coerceIn(0, width / 2)
        return when (this) {
            AUTO -> null
            LEFT -> inset
            CENTER -> width / 2
            RIGHT -> width - inset
        }
    }
}
