package dev.kapsula.island.feature.island

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.components.GlassChoiceTile

/** The same themed material and elastic touch as the font gallery. */
@Composable
internal fun HaloChoices(
    options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier, columns: Int = 2, swatches: List<List<Long>> = emptyList(),
) {
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.indices.chunked(columns.coerceAtLeast(1)).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { index ->
                    GlassChoiceTile(index == selectedIndex, { onSelect(index) }, Modifier.weight(1f)) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            swatches.getOrNull(index)?.takeIf { it.size >= 2 }?.let { colors ->
                                Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(7.dp))
                                    .background(Brush.horizontalGradient(colors.map { Color(it) })))
                                Spacer(Modifier.height(5.dp))
                            }
                            Text(options[index], textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (index == selectedIndex) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                repeat((columns - row.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
