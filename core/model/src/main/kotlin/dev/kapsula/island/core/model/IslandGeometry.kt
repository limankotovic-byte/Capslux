package dev.kapsula.island.core.model

/**
 * Геометрия острова в пикселях экрана — результат работы калибратора (04 §4.5).
 * Всё в пикселях: оверлей работает вне dp, чтобы точно прижаться к вырезу камеры.
 */
data class IslandGeometry(
    /** Прямоугольник свернутой капсулы (вокруг выреза камеры). */
    val capsuleLeft: Int,
    val capsuleTop: Int,
    val capsuleWidth: Int,
    val capsuleHeight: Int,
    /** Направление раскрытия карточки. */
    val expandDirection: ExpandDirection,
    /** Отступ значков внутри капсулы (настройка «отступ значков»). */
    val iconInsetPx: Int,
    /** Размер экрана и плотность — для вёрстки карточки и ограничения краёв. */
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val densityPxPerDp: Float,
    /** Камера занимает базовую капсулу: иконка и текст живут только рядом с ней. */
    val hasCameraAnchor: Boolean = false,
    val expandedAsCard: Boolean = false,
    /** Центр объектива камеры: вокруг него рисуется кольцо Halo (ТЗ §3). */
    val cameraCenterX: Int = capsuleLeft + capsuleWidth / 2,
    val cameraCenterY: Int = capsuleTop + capsuleHeight / 2,
    /** Диаметр отверстия камеры в пикселях; 0 — размер от источника неизвестен. */
    val cameraDiameterPx: Int = 0,
    val notch: WaterdropGeometry? = null,
) {
    val waterdrop: Boolean get() = notch != null
    val capsuleRight: Int get() = capsuleLeft + capsuleWidth
    val capsuleBottom: Int get() = capsuleTop + capsuleHeight
    val capsuleCenterX: Int get() = capsuleLeft + capsuleWidth / 2
    val capsuleCenterY: Int get() = capsuleTop + capsuleHeight / 2

    /** AUTO is resolved by the calibrator: only a centered camera retains AUTO. */
    val splitsCompactContent: Boolean get() = hasCameraAnchor && expandDirection == ExpandDirection.AUTO

    /** Альбомная ориентация: объектив сбоку, портретные поправки кольца неприменимы. */
    val isLandscape: Boolean get() = screenWidthPx > screenHeightPx

    /** An upside-down or rotated camera near the lower edge must expand upward. */
    val isCameraBelowMiddle: Boolean get() = hasCameraAnchor && cameraCenterY > screenHeightPx / 2
}
