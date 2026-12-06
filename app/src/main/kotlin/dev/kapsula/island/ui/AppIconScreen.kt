package dev.kapsula.island.ui

import android.graphics.Outline
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.kapsula.island.R
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SubScreenScaffold

@Composable
internal fun AppIconScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(LauncherIcons.current(context)) }
    var failed by remember { mutableStateOf(false) }
    SubScreenScaffold(
        title = stringResource(R.string.app_icon_title),
        subtitle = stringResource(R.string.app_icon_subtitle),
        onBack = onBack,
        insetContent = true,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KapsulaCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LauncherIconImage(selected, Modifier.size(96.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_icon_current), style = MaterialTheme.typography.labelMedium)
                        Text(selected.title, style = MaterialTheme.typography.titleMedium)
                        if (selected == LauncherIcon.BIOLUMINESCENCE) {
                            Text(
                                stringResource(R.string.app_icon_default),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            SectionLabel(stringResource(R.string.app_icon_gallery))
            IconGallery(selected) { icon ->
                if (icon != selected) {
                    failed = !LauncherIcons.select(context, icon)
                    selected = LauncherIcons.current(context)
                }
            }
            Text(
                stringResource(if (failed) R.string.app_icon_error else R.string.app_icon_launcher_hint),
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun IconGallery(selected: LauncherIcon, onSelect: (LauncherIcon) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LauncherIcon.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { icon ->
                    IconChoice(icon, icon == selected, { onSelect(icon) }, Modifier.weight(1f))
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun IconChoice(icon: LauncherIcon, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    KapsulaCard(modifier = modifier) {
        Column(
            modifier =
                Modifier.fillMaxWidth().selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = onSelect,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LauncherIconImage(icon, Modifier.size(80.dp))
            Text(
                icon.title,
                minLines = 2,
                maxLines = 2,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                stringResource(if (selected) R.string.app_icon_selected else R.string.app_icon_choose),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

private object AquarellePreviewOutline : ViewOutlineProvider() {
    /** Inset keeps the artwork inside the mask; the radius matches the launcher squircle. */
    private const val INSET_RATIO = .01f
    private const val CORNER_RATIO = .26f

    override fun getOutline(view: View, outline: Outline) {
        val side = minOf(view.width, view.height)
        if (side <= 0) {
            outline.setEmpty()
            return
        }
        val inset = (side * INSET_RATIO).toInt()
        val left = (view.width - side) / 2 + inset
        val top = (view.height - side) / 2 + inset
        val corner = side * CORNER_RATIO
        outline.setRoundRect(left, top, left + side - 2 * inset, top + side - 2 * inset, corner)
    }
}

/** The gallery preserves the artwork while masking Aquarelle's opaque raster corners. */
@Composable
private fun LauncherIconImage(icon: LauncherIcon, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                outlineProvider = AquarellePreviewOutline
            }
        },
        update = { view ->
            view.setImageResource(icon.preview)
            view.clipToOutline = icon == LauncherIcon.AQUARELLE_ATELIER
        },
    )
}
