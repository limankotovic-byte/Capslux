package dev.kapsula.island.core.model

/** A shared, aspect-correct artboard for both Canvas and Compose theme motifs. */
data class StudioMotifFrame(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val fullDetail: Boolean,
    val visible: Boolean = true,
) {
    fun x(normalized: Float): Float = left + width * normalized

    fun y(normalized: Float): Float = top + height * normalized

    fun radius(normalized: Float): Float = minOf(width, height) * normalized
}

/**
 * The original motifs were authored on a landscape card, not a square.
 * Keep one scale for their two axes; the surface fill and clip remain responsive.
 */
@Suppress("MagicNumber")
object StudioMotifLayout {
    const val REFERENCE_ASPECT = 2.65f

    fun resolve(
        material: StudioMaterial,
        width: Float,
        height: Float,
        density: Float,
    ): StudioMotifFrame {
        if (!isUsableSurface(width, height, density)) {
            return StudioMotifFrame(0f, 0f, 0f, 0f, false, false)
        }
        val detail = width >= 40f * density && height >= 24f * density
        return when {
            material == StudioMaterial.BLOOM -> bloom(width, height, density)
            material.isEdgeStroke() -> StudioMotifFrame(0f, 0f, width, height, detail)
            else -> fitted(material, width, height, detail)
        }
    }

    /** Пригодна ли поверхность для отрисовки: положительные конечные размеры и плотность. */
    private fun isUsableSurface(
        width: Float,
        height: Float,
        density: Float,
    ): Boolean =
        width > 0f && height > 0f && density > 0f &&
            width.isFinite() && height.isFinite() && density.isFinite()

    // These horizontal edge/brush strokes have no rigid shape: follow the
    // actual surface, so they keep reaching both edges at every aspect.
    private fun StudioMaterial.isEdgeStroke(): Boolean =
        this == StudioMaterial.CERAMIC || this == StudioMaterial.PAPER ||
            this == StudioMaterial.ALLOY || this == StudioMaterial.PATINA

    /** Материалы с full-bleed текстурой, которую можно выпустить за край карточки. */
    private fun StudioMaterial.isFullBleed(): Boolean =
        when (this) {
            StudioMaterial.PRISM, StudioMaterial.VITRAIL, StudioMaterial.CHROME,
            StudioMaterial.TERMINAL, StudioMaterial.COMIC, StudioMaterial.TIDE,
            StudioMaterial.THERMAL,
            -> true

            else -> false
        }

    /** Вписанная пропорциональная композиция для остальных материалов. */
    private fun fitted(
        material: StudioMaterial,
        width: Float,
        height: Float,
        detail: Boolean,
    ): StudioMotifFrame {
        val fit = minOf(width / REFERENCE_ASPECT, height)
        val cover = maxOf(width / REFERENCE_ASPECT, height)
        // A clipped full-bleed texture may grow slightly beyond the card, but
        // extreme shapes must not zoom so far that every motif disappears.
        val artHeight = if (material.isFullBleed()) minOf(cover, fit * 2f) else fit
        val artWidth = artHeight * REFERENCE_ASPECT
        return StudioMotifFrame(
            (width - artWidth) / 2f,
            (height - artHeight) / 2f,
            artWidth,
            artHeight,
            detail,
        )
    }

    /** The flower and its leaves are one right-aligned composition, never individual stretched petals. */
    private fun bloom(
        width: Float,
        height: Float,
        density: Float,
    ): StudioMotifFrame {
        if (width < 28f * density || height < 16f * density) {
            // Tiny glyph badges have no room for a coherent flower.
            return StudioMotifFrame(0f, 0f, 0f, 0f, false, false)
        }
        val inset = minOf(12f * density, height * .10f, width * .08f)
        val roomWidth = minOf(width - inset * 2f, width * .64f)
        val roomHeight = height - inset * 2f
        // All petals, stems and leaves occupy x=.60..1.10 of the original artboard.
        val artHeight = minOf(roomHeight, roomWidth / (REFERENCE_ASPECT * .50f), 144f * density)
        val artWidth = artHeight * REFERENCE_ASPECT
        return StudioMotifFrame(
            width - inset - artWidth * 1.10f,
            (height - artHeight) / 2f,
            artWidth,
            artHeight,
            fullDetail = true,
        )
    }
}
