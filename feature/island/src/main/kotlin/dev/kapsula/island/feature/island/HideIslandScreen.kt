package dev.kapsula.island.feature.island

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.components.SwitchRow
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HideIslandScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val dimens = LocalKapsulaDimens.current
    val apps by produceState(emptyList<AppEntry>(), context) {
        value = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    val hidden = settings.island.hiddenPackages
    val filtered = remember(query, apps) {
        val needle = query.trim()
        apps.filter {
            it.label.contains(needle, ignoreCase = true) ||
                it.packageName.contains(needle, ignoreCase = true)
        }
    }

    SubScreenScaffold(
        title = stringResource(R.string.island_hide_section),
        subtitle = stringResource(R.string.island_hide_caption),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "hide-rules") {
                KapsulaCard(
                    modifier = Modifier.padding(horizontal = dimens.pageMargin),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Column {
                        SwitchRow(
                            title = stringResource(R.string.island_hide_when_empty),
                            subtitle = stringResource(R.string.island_hide_when_empty_subtitle),
                            checked = settings.island.hideOnLauncher,
                            onCheckedChange = { value ->
                                updater.update { it.copy(island = it.island.copy(hideOnLauncher = value)) }
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        SwitchRow(
                            title = stringResource(R.string.island_hide_fullscreen),
                            subtitle = stringResource(R.string.island_hide_fullscreen_subtitle),
                            checked = settings.island.hideOnFullscreen,
                            onCheckedChange = { value ->
                                updater.update { it.copy(island = it.island.copy(hideOnFullscreen = value)) }
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        SwitchRow(
                            title = stringResource(R.string.island_hide_lock_screen),
                            subtitle = stringResource(R.string.island_hide_lock_screen_subtitle),
                            checked = settings.island.hideOnLockScreen,
                            onCheckedChange = { value ->
                                updater.update { it.copy(island = it.island.copy(hideOnLockScreen = value)) }
                            },
                        )
                    }
                }
            }
            item(key = "selected-apps-heading") {
                SectionLabel(stringResource(R.string.island_hide_selected_apps))
            }
            item(key = "selected-apps-search") {
                KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.island_hide_selected_count, hidden.size, apps.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            label = { Text(stringResource(R.string.island_hide_search)) },
                            shape = RoundedCornerShape(dimens.cardRadius),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            items(filtered, key = { "app:${it.packageName}" }) { app ->
                KapsulaCard(
                    modifier = Modifier.padding(horizontal = dimens.pageMargin),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                ) {
                    SwitchRow(
                        title = app.label,
                        subtitle = app.packageName,
                        checked = app.packageName in hidden,
                        onCheckedChange = { value ->
                            updater.update { current ->
                                val packages =
                                    if (value) {
                                        current.island.hiddenPackages + app.packageName
                                    } else {
                                        current.island.hiddenPackages - app.packageName
                                    }
                                current.copy(island = current.island.copy(hiddenPackages = packages.distinct()))
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Установленные приложения с иконкой в лаунчере (07 §3: без QUERY_ALL_PACKAGES). */
internal fun loadLaunchableApps(context: android.content.Context): List<AppEntry> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val manager = context.packageManager
    return manager
        .queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        .mapNotNull { info ->
            val activity = info.activityInfo ?: return@mapNotNull null
            AppEntry(
                label = activity.loadLabel(manager).toString(),
                packageName = activity.packageName,
            )
        }.distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}
