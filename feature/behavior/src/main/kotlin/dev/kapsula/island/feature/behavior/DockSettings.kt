package dev.kapsula.island.feature.behavior

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.ui.components.KapsulaCard

@Composable
internal fun DockSettings(
    slots: List<ActionSpec?>,
    onSlot: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.behavior_dock_capacity, slots.count { it != null }, slots.size),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                slots.forEach { action ->
                    Box(
                        Modifier.size(8.dp).background(
                            if (action != null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(4.dp),
                        ),
                    )
                }
            }
        }
        slots.chunked(3).forEachIndexed { row, group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEachIndexed { col, action ->
                    DockTile(action, Modifier.weight(1f)) { onSlot(row * 3 + col) }
                }
            }
        }
    }
}

@Composable
@Suppress("MagicNumber")
private fun DockTile(action: ActionSpec?, modifier: Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val packageName = action?.params?.get("package")
    val bitmap = remember(context, packageName) {
        packageName?.let {
            runCatching { context.packageManager.getApplicationIcon(it).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    val label = if (action == null) stringResource(R.string.behavior_dock_add) else flowActionLabel(context, action)
    KapsulaCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
        ) {
            Box(
                modifier = Modifier.size(42.dp).background(
                    Brush.linearGradient(listOf(scheme.primary.copy(alpha = 0.19f), scheme.surfaceContainerHigh)),
                    shape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) {
                    Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(30.dp))
                } else {
                    Icon(
                        imageVector = dockIcon(action?.id),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = if (action == null) scheme.onSurfaceVariant else scheme.primary,
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (action == null) scheme.onSurfaceVariant else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun dockIcon(id: String?): ImageVector = when (id) {
    null -> Icons.Filled.Add
    "torch" -> Icons.Filled.FlashlightOn
    "lock_screen" -> Icons.Filled.Lock
    "screenshot" -> Icons.Filled.CameraAlt
    "settings" -> Icons.Filled.Settings
    "volume_up", "volume_down", "volume_mute" -> Icons.Filled.VolumeUp
    "media_toggle", "media_next", "media_previous" -> Icons.Filled.MusicNote
    else -> Icons.Filled.Apps
}
