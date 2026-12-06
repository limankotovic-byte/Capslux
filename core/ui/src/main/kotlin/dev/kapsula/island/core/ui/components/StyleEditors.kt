package dev.kapsula.island.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.kapsula.island.core.model.FillStyle
import dev.kapsula.island.core.model.OutlineStyle
import dev.kapsula.island.core.model.PillStyle
import dev.kapsula.island.core.ui.R

/** Палитра контура и акцента: наши цвета, подобранные под тёмную поверхность. */
val KapsulaAccentColors: List<Long> =
    listOf(
        0xFFD8BDF8,
        0xFF8AD5A6,
        0xFFFFB4A6,
        0xFFB4C4FF,
        0xFFE2C49B,
        0xFFC9E88F,
        0xFFF3E8FA,
    )

/**
 * Редактор оформления капсулы (02 §4.2 и §8): фон, скругление, тень, контур.
 * Общий для экрана «Форма» и редактора оповещения — значения одинаковые.
 */
@Composable
fun PillStyleEditor(
    style: PillStyle,
    onStyleChange: (PillStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.core_section_background))
        val fillOpacity = style.fill.opacityPercent ?: FillStyle.DEFAULT_OPACITY_PERCENT
        SliderRow(
            label = stringResource(R.string.core_bg_opacity),
            value = fillOpacity.toFloat(),
            valueText = stringResource(R.string.core_percent_value, fillOpacity),
            valueRange = 0f..100f,
            onValueChange = { value ->
                onStyleChange(style.copy(fill = style.fill.copy(opacityPercent = value.toInt())))
            },
        )
        val cornerRadius = style.cornerRadius ?: PillStyle.DEFAULT_CORNER_PERCENT
        SliderRow(
            label = stringResource(R.string.core_corner_radius),
            value = cornerRadius.toFloat(),
            valueText = stringResource(R.string.core_percent_value, cornerRadius),
            valueRange = 0f..100f,
            onValueChange = { value -> onStyleChange(style.copy(cornerRadius = value.toInt())) },
        )
        val shadowIntensity = style.shadowIntensity ?: PillStyle.DEFAULT_SHADOW_PERCENT
        SliderRow(
            label = stringResource(R.string.core_shadow_intensity),
            value = shadowIntensity.toFloat(),
            valueText = stringResource(R.string.core_percent_value, shadowIntensity),
            valueRange = 0f..100f,
            onValueChange = { value -> onStyleChange(style.copy(shadowIntensity = value.toInt())) },
        )

        SectionLabel(stringResource(R.string.core_section_outline))
        AccentColorRow(
            colors = KapsulaAccentColors,
            selected = style.outline.colorArgb ?: KapsulaAccentColors.first(),
            onSelect = { color -> onStyleChange(style.copy(outline = style.outline.copy(colorArgb = color))) },
        )
        val outlineWidth = style.outline.widthDp ?: OutlineStyle.DEFAULT_WIDTH_DP
        SliderRow(
            label = stringResource(R.string.core_outline_width),
            value = outlineWidth,
            valueText = formatDp(outlineWidth),
            valueRange = 0f..2f,
            steps = 19,
            onValueChange = { value ->
                onStyleChange(style.copy(outline = style.outline.copy(widthDp = value)))
            },
        )
        val outlineOpacity = style.outline.opacityPercent ?: OutlineStyle.DEFAULT_OPACITY_PERCENT
        SliderRow(
            label = stringResource(R.string.core_outline_opacity),
            value = outlineOpacity.toFloat(),
            valueText = stringResource(R.string.core_percent_value, outlineOpacity),
            valueRange = 0f..100f,
            onValueChange = { value ->
                onStyleChange(style.copy(outline = style.outline.copy(opacityPercent = value.toInt())))
            },
        )
    }
}

/** Плотность контура в dp с одним знаком: 0,3 dp. */
fun formatDp(value: Float): String {
    val tenths = (value * TENTHS_PER_DP).toInt()
    return "${tenths / TENTHS_PER_DP},${tenths % TENTHS_PER_DP} dp"
}

private const val TENTHS_PER_DP = 10
