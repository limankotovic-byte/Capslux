package dev.kapsula.island.feature.behavior

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import dev.kapsula.island.core.model.ActionCatalog
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.platform.AppDirectory
import dev.kapsula.island.core.platform.InstalledApp
import dev.kapsula.island.core.ui.components.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Query labels away from the UI thread; decode only currently visible app icons. */
@Composable
private fun rememberBehaviorApps(): List<InstalledApp>? {
    val context = LocalContext.current.applicationContext
    val apps by produceState<List<InstalledApp>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            runCatching { AppDirectory.launchable(context, withIcons = false) }.getOrDefault(emptyList())
        }
    }
    return apps
}

private val pickerIds = listOf(
    "torch", "open_app", "quick_dock", "media_toggle", "media_previous", "media_next",
    "volume_up", "volume_down", "volume_mute", "screenshot", "lock_screen", "settings", "none",
)

@Composable
internal fun InlineActionPicker(
    current: ActionSpec?,
    dockSlot: Boolean,
    onSelect: (ActionSpec) -> Unit,
) {
    val context = LocalContext.current
    var choosingApp by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        val allowed = if (dockSlot) ActionCatalog.dockIds + "none" else ActionCatalog.flowIds
        pickerIds.filter { it in allowed }.forEach { id ->
            val selected = (current?.id ?: "none") == id
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            if (id == "open_app" && selected) {
                SwitchRow(
                    title = flowActionLabel(context, ActionSpec(id)),
                    subtitle = flowActionLabel(context, current),
                    checked = true,
                    onCheckedChange = { choosingApp = true },
                )
            } else {
                SwitchRow(
                    title = flowActionLabel(context, ActionSpec(id)),
                    checked = selected,
                    onCheckedChange = {
                        if (id == "open_app") choosingApp = true
                        else if (!selected) onSelect(ActionSpec(id))
                    },
                )
            }
        }
    }
    if (choosingApp) {
        val apps = rememberBehaviorApps()
        BehaviorAppWindow(apps, current?.params?.get("package"), onDismiss = { choosingApp = false }) { packageName ->
            choosingApp = false
            onSelect(ActionSpec("open_app", mapOf("package" to packageName)))
        }
    }
}

@Composable
private fun BehaviorAppWindow(
    apps: List<InstalledApp>?,
    selectedPackage: String?,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.behavior_back),
                        )
                    }
                    Text(
                        stringResource(R.string.behavior_app_window_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                BehaviorAppList(apps, selectedPackage, onPick)
            }
        }
    }
}

@Composable
private fun BehaviorAppList(
    apps: List<InstalledApp>?,
    selectedPackage: String?,
    onPick: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        apps.orEmpty().filter {
            it.label.contains(query.trim(), ignoreCase = true) ||
                it.packageName.contains(query.trim(), ignoreCase = true)
        }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.behavior_app_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (apps == null || filtered.isEmpty()) {
            Text(
                text = stringResource(
                    if (apps == null) R.string.behavior_apps_loading else R.string.behavior_apps_empty,
                ),
                modifier = Modifier.padding(vertical = 16.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    BehaviorAppRow(app, selectedPackage == app.packageName, onPick)
                }
            }
        }
    }
}

@Composable
private fun BehaviorAppRow(app: InstalledApp, selected: Boolean, onPick: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    val icon by produceState<ImageBitmap?>(null, context, app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(app.packageName).toBitmap(72, 72).asImageBitmap()
            }.getOrNull()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        val bitmap = icon
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(36.dp))
        } else {
            Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(36.dp))
        }
        SwitchRow(
            title = app.label,
            checked = selected,
            onCheckedChange = { onPick(app.packageName) },
            modifier = Modifier.weight(1f).padding(start = 10.dp),
        )
    }
}
