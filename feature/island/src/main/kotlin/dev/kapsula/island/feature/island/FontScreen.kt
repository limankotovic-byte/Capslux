package dev.kapsula.island.feature.island

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.FontConfig
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.render.IslandFonts
import dev.kapsula.island.core.ui.components.IslandPreview
import dev.kapsula.island.core.ui.components.GlassChoiceTile
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SliderRow
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.components.SwitchRow

/**
 * Подэкран «Шрифт» (02 §4). В оригинале 0.5.1 это была заглушка «появится
 * в следующем обновлении» (`12` п.1) — у нас подэкран реализован полностью.
 */
@Composable
fun FontScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val font = settings.font
    var expanded by rememberSaveable { mutableStateOf(false) }
    val update: ((FontConfig) -> FontConfig) -> Unit = { transform ->
        updater.update { it.copy(font = transform(it.font)) }
    }

    SubScreenScaffold(
        title = stringResource(R.string.island_nav_font),
        subtitle = stringResource(R.string.island_font_caption),
        onBack = onBack,
        onReset = { updater.update { it.copy(font = FontConfig()) } },
        modifier = modifier,
        insetContent = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            IslandPreview(
                settings = settings,
                expanded = expanded,
                modifier = Modifier.clickable { expanded = !expanded },
            )
            SectionHint(stringResource(R.string.appearance_preview_expand))
            Spacer(Modifier.height(12.dp))

            SectionLabel(stringResource(R.string.island_font_family_section))
            SectionHint(stringResource(R.string.island_font_family_hint))
            FontGallery(font.family) { family -> update { it.copy(family = family) } }

            SectionLabel(stringResource(R.string.island_font_size_section))
            SliderRow(
                label = stringResource(R.string.island_font_size_label),
                value = font.sizeSp.toFloat(),
                valueText = stringResource(R.string.island_font_size_value, font.sizeSp),
                valueRange = FontConfig.MIN_SIZE_SP.toFloat()..FontConfig.MAX_SIZE_SP.toFloat(),
                steps = FontConfig.MAX_SIZE_SP - FontConfig.MIN_SIZE_SP - 1,
                onValueChange = { value -> update { it.copy(sizeSp = value.toInt()) } },
            )

            SectionLabel(stringResource(R.string.island_font_text_behavior))
            SwitchRow(
                title = stringResource(R.string.island_font_marquee),
                subtitle = stringResource(R.string.island_font_marquee_subtitle),
                checked = font.marquee,
                onCheckedChange = { value -> update { it.copy(marquee = value) } },
            )
            SwitchRow(
                title = stringResource(R.string.island_font_two_lines),
                subtitle = stringResource(R.string.island_font_two_lines_subtitle),
                checked = font.twoLines,
                onCheckedChange = { value -> update { it.copy(twoLines = value) } },
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Font tiles render real text using the same Android typeface as the overlay. */
@Composable
private fun FontGallery(selected: String, onSelect: (String) -> Unit) {
    val names = listOf(
        stringResource(R.string.island_font_family_system),
        stringResource(R.string.island_font_family_medium),
        stringResource(R.string.island_font_family_narrow),
        stringResource(R.string.island_font_family_serif),
        stringResource(R.string.island_font_family_mono),
        "Exo 2",
        "Comfortaa",
        "Unbounded",
        "JetBrains Mono",
    )
    val options = FontConfig.FAMILIES.zip(names)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (id, name) ->
                    FontTile(id, name, selected == id, { onSelect(id) }, Modifier.weight(1f))
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FontTile(
    id: String,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val typeface = remember(context.assets, id) {
        FontFamily(IslandFonts.resolve(context.assets, id, true))
    }
    val scheme = MaterialTheme.colorScheme
    GlassChoiceTile(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 108.dp).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "62%",
                    fontFamily = typeface,
                    fontSize = 30.sp,
                    color = scheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    if (selected) Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.island_font_gallery_sample),
                fontFamily = typeface,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
