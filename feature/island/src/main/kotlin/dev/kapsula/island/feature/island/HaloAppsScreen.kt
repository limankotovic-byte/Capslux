package dev.kapsula.island.feature.island

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.HaloAppSettings
import dev.kapsula.island.core.model.HaloFlowConfig
import dev.kapsula.island.core.model.HaloNoticeMotion
import dev.kapsula.island.core.model.HaloNoticePalette
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.MusicHaloApps
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.ui.components.AccentColorRow
import dev.kapsula.island.core.ui.components.KapsulaAccentColors
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SliderRow
import dev.kapsula.island.core.ui.components.StepperRow
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.components.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun HaloAppsScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val installed by produceState<List<AppEntry>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            loadLaunchableApps(context).filterNot { it.packageName == context.packageName }
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var onlyConfigured by rememberSaveable { mutableStateOf(false) }
    var expandedPackage by rememberSaveable { mutableStateOf<String?>(null) }
    val rules = settings.halo.apps
    val apps = remember(installed, rules.keys) {
        val visible = installed.orEmpty()
        val known = visible.mapTo(hashSetOf()) { it.packageName }
        visible + (rules.keys - known).sorted().map { AppEntry(label = it, packageName = it) }
    }
    val filtered = remember(apps, rules.keys, query, onlyConfigured) {
        val needle = query.trim()
        apps.filter { app ->
            (!onlyConfigured || app.packageName in rules) &&
                (app.label.contains(needle, ignoreCase = true) || app.packageName.contains(needle, ignoreCase = true))
        }
    }

    SubScreenScaffold(
        title = stringResource(R.string.island_halo_apps_open),
        subtitle = stringResource(R.string.island_halo_apps_caption),
        onBack = onBack,
        onReset = if (rules.isNotEmpty()) {
            { updater.update { it.copy(halo = it.halo.copy(apps = emptyMap())) } }
        } else {
            null
        },
        insetContent = true,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "search") {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        label = { Text(stringResource(R.string.island_halo_apps_search)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilterChip(
                        selected = onlyConfigured,
                        onClick = { onlyConfigured = !onlyConfigured },
                        label = { Text(stringResource(R.string.island_halo_apps_filter, rules.size)) },
                    )
                }
            }
            if (filtered.isEmpty()) {
                item(key = "empty") {
                    val message = when {
                        installed == null -> R.string.island_halo_apps_loading
                        onlyConfigured && rules.isEmpty() -> R.string.island_halo_apps_no_rules
                        else -> R.string.island_halo_apps_empty
                    }
                    SectionHint(stringResource(message))
                }
            }
            items(filtered, key = { "app:${it.packageName}" }) { app ->
                val pkg = app.packageName
                val rule = rules[pkg]
                val expanded = expandedPackage == pkg
                HaloAppRule(
                    app = app,
                    rule = rule,
                    flow = settings.halo.flow,
                    expanded = expanded,
                    onToggle = { expandedPackage = if (expanded) null else pkg },
                    update = { transform ->
                        updater.update { current ->
                            val defaults = HaloAppSettings(pkg)
                            val existing = current.halo.apps
                            val edited = transform(existing[pkg] ?: defaults)
                            val next = if (edited == defaults) existing - pkg else existing + (pkg to edited)
                            current.copy(halo = current.halo.copy(apps = next))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun HaloAppRule(
    app: AppEntry,
    rule: HaloAppSettings?,
    flow: HaloFlowConfig,
    expanded: Boolean,
    onToggle: () -> Unit,
    update: ((HaloAppSettings) -> HaloAppSettings) -> Unit,
) {
    val style = MaterialTheme.colorScheme
    Surface(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        color = if (expanded) style.secondaryContainer else style.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
    ) {
        ListItem(
            headlineContent = { Text(app.label) },
            supportingContent = {
                Text(
                    stringResource(
                        when {
                            rule == null -> R.string.island_halo_rule_default
                            !rule.enabled -> R.string.island_halo_rule_disabled
                            else -> R.string.island_halo_rule_custom
                        },
                    ),
                )
            },
            trailingContent = {
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
    if (expanded) {
        HaloPanel {
            if (app.label != app.packageName) SectionHint(app.packageName)
            val value = rule ?: HaloAppSettings(app.packageName)
            SwitchRow(
                title = stringResource(R.string.island_halo_app_enabled),
                checked = value.enabled,
                onCheckedChange = { enabled -> update { it.copy(enabled = enabled) } },
            )
            if (value.enabled) {
                SwitchRow(
                    title = stringResource(R.string.island_halo_app_downloads),
                    checked = value.showDownloads,
                    onCheckedChange = { shown -> update { it.copy(showDownloads = shown) } },
                )
                SwitchRow(
                    title = stringResource(R.string.island_halo_app_music_spectrum),
                    subtitle = stringResource(R.string.island_halo_app_music_spectrum_hint),
                    checked = MusicHaloApps.shouldDance(app.packageName, value.musicSpectrum),
                    enabled = !MusicHaloApps.isBlocked(app.packageName),
                    onCheckedChange = { enabled -> update { it.copy(musicSpectrum = enabled) } },
                )
                StepperRow(
                    label = stringResource(R.string.island_halo_app_priority),
                    valueText = value.priority.toString(),
                    onDecrement = { update { it.copy(priority = (it.priority - 1).coerceIn(PRIORITIES)) } },
                    onIncrement = { update { it.copy(priority = (it.priority + 1).coerceIn(PRIORITIES)) } },
                )
                SectionHint(stringResource(R.string.island_halo_app_priority_hint))

                AppNoticeAccordion(value = value, flow = flow, update = update)
                Spacer(Modifier.height(12.dp))
                AppColorsAccordion(app = app, value = value, update = update)
            }
            if (rule != null) {
                TextButton(onClick = { update { HaloAppSettings(app.packageName) } }) {
                    Text(stringResource(R.string.island_halo_app_reset))
                }
            }
        }
    }
}

/** Напоминания этого приложения: своя длительность, ритм импульса и анимация. */
@Composable
private fun AppNoticeAccordion(
    value: HaloAppSettings,
    flow: HaloFlowConfig,
    update: ((HaloAppSettings) -> HaloAppSettings) -> Unit,
) {
    HaloAccordion(title = stringResource(R.string.halo_app_notice_title)) {
        SwitchRow(
            title = stringResource(R.string.halo_app_notice_custom),
            subtitle = stringResource(R.string.halo_app_notice_custom_hint),
            checked = value.notificationMinutes != null,
            onCheckedChange = { enabled ->
                update {
                    if (enabled) {
                        it.copy(
                            notificationMinutes = flow.notificationMinutes,
                            notificationIntervalSeconds = flow.notificationIntervalSeconds,
                            notificationMotion = flow.notificationMotion,
                        )
                    } else {
                        it.copy(
                            notificationMinutes = null,
                            notificationIntervalSeconds = null,
                            notificationMotion = null,
                        )
                    }
                }
            },
        )
        val minutes = value.notificationMinutes
        if (minutes != null) {
            SliderRow(
                label = stringResource(R.string.halo_notice_duration),
                value = minutes.toFloat(),
                valueText = stringResource(R.string.halo_notice_minutes, minutes),
                valueRange = 5f..60f,
                onValueChange = { v ->
                    update { it.copy(notificationMinutes = v.roundToInt()) }
                },
            )
            val seconds = value.notificationIntervalSeconds ?: flow.notificationIntervalSeconds
            SliderRow(
                label = stringResource(R.string.halo_notice_interval),
                value = seconds.toFloat(),
                valueText = stringResource(R.string.halo_notice_seconds, seconds),
                valueRange = 5f..30f,
                onValueChange = { v ->
                    update { it.copy(notificationIntervalSeconds = v.roundToInt()) }
                },
            )
            HaloChoices(
                options = listOf(
                    stringResource(R.string.halo_notice_breathe),
                    stringResource(R.string.halo_notice_blink),
                    stringResource(R.string.halo_notice_steady),
                ),
                selectedIndex = (value.notificationMotion ?: flow.notificationMotion).ordinal,
                onSelect = { index ->
                    update { it.copy(notificationMotion = HaloNoticeMotion.entries[index]) }
                },
            )
        }
    }
}

/** Цвета Halo этого приложения: по умолчанию берётся палитра типа события. */
@Composable
private fun AppColorsAccordion(
    app: AppEntry,
    value: HaloAppSettings,
    update: ((HaloAppSettings) -> HaloAppSettings) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val theme = dev.kapsula.island.core.ui.theme.LocalDualToneTheme.current
    val fallback = theme?.rimColors ?: listOf(
        accent.toArgb().toLong() and 0xFFFFFFFFL,
        accent.toArgb().toLong() and 0xFFFFFFFFL,
    )
    HaloAccordion(title = stringResource(R.string.halo_app_colors_title)) {
        val customized = value.primaryColor != HaloAppSettings.NO_COLOR
        SwitchRow(
            title = stringResource(R.string.halo_app_colors_custom),
            checked = customized,
            onCheckedChange = { enabled ->
                update {
                    if (enabled) {
                        val palette = HaloNoticePalette.colors(app.packageName, fallback = fallback)
                        it.copy(primaryColor = palette.first, secondaryColor = palette.second)
                    } else {
                        it.copy(
                            primaryColor = HaloAppSettings.NO_COLOR,
                            secondaryColor = HaloAppSettings.NO_COLOR,
                        )
                    }
                }
            },
        )
        if (customized) {
            SectionLabel(stringResource(R.string.island_halo_primary))
            AccentColorRow(
                colors = KapsulaAccentColors,
                selected = value.primaryColor,
                onSelect = { color -> update { it.copy(primaryColor = color) } },
            )
            SectionLabel(stringResource(R.string.island_halo_secondary))
            AccentColorRow(
                colors = KapsulaAccentColors,
                selected = value.secondaryColor,
                onSelect = { color -> update { it.copy(secondaryColor = color) } },
            )
        }
    }
}

private val PRIORITIES = -5..5
