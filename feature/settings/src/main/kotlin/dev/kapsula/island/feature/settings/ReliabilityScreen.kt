package dev.kapsula.island.feature.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.kapsula.island.core.common.log.KapsulaLogger
import dev.kapsula.island.core.platform.PermissionIntents
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.ReliabilityCard
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.service.reliability.GoldDiagnostics
import dev.kapsula.island.service.reliability.GoldDiagnosticSnapshot
import dev.kapsula.island.service.reliability.DiagnosticCheck
import dev.kapsula.island.service.reliability.CheckState
import dev.kapsula.island.service.reliability.IslandServiceStatus
import dev.kapsula.island.service.reliability.KeepAliveService
import dev.kapsula.island.service.reliability.ProcessExit
import dev.kapsula.island.service.reliability.ReliabilityCenter
import dev.kapsula.island.service.reliability.ReliabilitySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Состояние острова, история закрытий от Android и локальный журнал процесса (R-05).
 */
@Composable
fun ReliabilityScreen(
    logger: KapsulaLogger,
    islandEnabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val timeFormat = remember { SimpleDateFormat(TIME_PATTERN, Locale.getDefault()) }
    val center = remember(context) { ReliabilityCenter(context) }
    var refresh by remember { mutableIntStateOf(0) }
    var fixResult by remember { mutableStateOf<String?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val snapshot by produceState<ReliabilitySnapshot?>(null, center, islandEnabled, refresh) {
        value = withContext(Dispatchers.IO) { center.snapshot(islandEnabled) }
    }
    val diagnostics by produceState<GoldDiagnosticSnapshot?>(null, context, refresh) {
        value = withContext(Dispatchers.IO) { GoldDiagnostics.inspect(context) }
    }
    var report by remember { mutableStateOf<String?>(null) }
    var exportFailed by remember { mutableStateOf(false) }
    report?.let { content ->
        AlertDialog(
            onDismissRequest = { report = null },
            title = { Text(stringResource(R.string.gold_report_title)) },
            text = { SelectionContainer { Text(content, Modifier.height(260.dp).verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodySmall) } },
            confirmButton = { TextButton(onClick = {
                exportFailed = !runCatching {
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, content)
                    }, null))
                }.isSuccess
                report = null
            }) { Text(stringResource(R.string.gold_share)) } },
            dismissButton = {
                TextButton(onClick = { report = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    SubScreenScaffold(
        title = stringResource(R.string.settings_reliability_title),
        subtitle = stringResource(R.string.settings_reliability_subtitle),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin)) {
            JournalRefreshRow(onClick = { refresh++ })
            ReliabilityCard(
                statusTitle = stringResource(statusText(snapshot?.status)),
                statusSubtitle = reliabilitySummary(snapshot),
                journal = emptyList(),
                incidents = snapshot?.unexpectedExits24h ?: 0,
                onFix = {
                    fixResult = center.fix(islandEnabled)
                    if (snapshot?.status == IslandServiceStatus.NEEDS_PERMISSION) {
                        context.startActivity(PermissionIntents.accessibilitySettings())
                    }
                    refresh++
                },
            )
            fixResult?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            RunningNotificationCard()
            SectionLabel(stringResource(R.string.gold_diagnostics))
            GoldChecksCard(diagnostics)
            RuntimeCounters(refresh)
            TextButton(
                enabled = diagnostics != null && snapshot != null,
                onClick = {
                    diagnostics?.let { report = GoldDiagnostics.report(it, snapshot, logger.entries()) }
                },
            ) { Text(stringResource(R.string.gold_report_title)) }
            Text(stringResource(R.string.gold_report_privacy), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (exportFailed) Text(stringResource(R.string.gold_share_failed), color = MaterialTheme.colorScheme.error)
            SectionLabel(stringResource(R.string.settings_process_history))
            ProcessHistoryCard(snapshot?.exits, timeFormat)
        }
    }
}

private fun statusText(status: IslandServiceStatus?): Int =
    when (status) {
        null -> R.string.settings_reliability_loading
        IslandServiceStatus.DISABLED -> R.string.settings_island_disabled
        IslandServiceStatus.NEEDS_PERMISSION -> R.string.settings_service_disabled
        IslandServiceStatus.CONNECTING -> R.string.settings_service_connecting
        IslandServiceStatus.RUNNING -> R.string.settings_island_responding
        IslandServiceStatus.NOT_RESPONDING -> R.string.settings_service_not_responding
    }

@Composable
private fun reliabilitySummary(snapshot: ReliabilitySnapshot?): String {
    if (snapshot == null) return stringResource(R.string.settings_reliability_status_subtitle)
    val keepAlive = if (snapshot.keepAliveRunning) R.string.settings_keep_alive_on else R.string.settings_keep_alive_off
    return stringResource(R.string.settings_reliability_summary, stringResource(keepAlive), snapshot.starts24h)
}

@Composable
private fun ProcessHistoryCard(
    exits: List<ProcessExit>?,
    formatter: SimpleDateFormat,
) {
    KapsulaCard {
        Column {
            when {
                exits == null -> Text(stringResource(R.string.settings_reliability_loading))
                exits.isEmpty() -> Text(stringResource(R.string.settings_process_history_empty))
                else -> exits.forEach { exit ->
                    val date = formatter.format(Date(exit.atMs))
                    Text(
                        text = stringResource(R.string.settings_process_exit_entry, date, exit.label),
                        style = MaterialTheme.typography.bodySmall,
                        color =
                            if (exit.unexpected) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/** Кнопка «Обновить»: перечитывает кольцевой буфер логгера (02 §6). */
@Composable
private fun JournalRefreshRow(onClick: () -> Unit) {
    KapsulaCard(onClick = onClick, modifier = Modifier.padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text(text = stringResource(R.string.settings_refresh), style = MaterialTheme.typography.labelLarge)
        }
    }
}

private const val TIME_PATTERN = "HH:mm:ss"

@Composable
private fun GoldChecksCard(snapshot: GoldDiagnosticSnapshot?) {
    val context = LocalContext.current
    KapsulaCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (snapshot == null) {
                Text(stringResource(R.string.settings_reliability_loading))
            } else {
                snapshot.checks.forEach { (check, state) ->
                    val label = when (check) {
                        DiagnosticCheck.NOTIFICATION_ACCESS -> R.string.gold_notification_access
                        DiagnosticCheck.NOTIFICATIONS -> R.string.gold_notifications
                        DiagnosticCheck.BATTERY_EXEMPTION -> R.string.gold_battery
                        DiagnosticCheck.SCREENSHOTS -> R.string.gold_screenshots
                        DiagnosticCheck.WIFI_LOCATION -> R.string.gold_wifi
                        DiagnosticCheck.POWER_SAVER -> R.string.gold_power
                        DiagnosticCheck.ANIMATIONS -> R.string.gold_animations
                        DiagnosticCheck.SYSTEM_GLASS -> R.string.gold_glass
                        DiagnosticCheck.LOW_RAM -> R.string.gold_ram
                    }
                    val status = when (state) {
                        CheckState.OK -> R.string.gold_ok
                        CheckState.ACTION_NEEDED -> R.string.gold_action
                        CheckState.LIMITED -> R.string.gold_limited
                        CheckState.UNKNOWN -> R.string.gold_unknown
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                stringResource(label),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(stringResource(status), color = if (state == CheckState.OK)
                                MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium)
                        }
                        if (state == CheckState.ACTION_NEEDED) {
                            TextButton(onClick = {
                                val intent = when (check) {
                                    DiagnosticCheck.NOTIFICATION_ACCESS ->
                                        PermissionIntents.notificationListenerSettings()
                                    DiagnosticCheck.NOTIFICATIONS -> PermissionIntents.notificationSettings(context)
                                    DiagnosticCheck.BATTERY_EXEMPTION -> PermissionIntents.batteryOptimizationSettings()
                                    else -> PermissionIntents.appDetails(context)
                                }
                                runCatching { context.startActivity(intent) }.onFailure {
                                    runCatching { context.startActivity(PermissionIntents.appDetails(context)) }
                                }
                            }) { Text(stringResource(R.string.gold_open_settings)) }
                        }
                        if (check == DiagnosticCheck.SYSTEM_GLASS && state == CheckState.LIMITED) {
                            Text(
                                stringResource(R.string.gold_glass_fallback),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (check == DiagnosticCheck.POWER_SAVER && state == CheckState.LIMITED) {
                            Text(
                                stringResource(R.string.gold_power_fallback),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Android owns channel visibility, so open its actual switch instead of simulating one. */
@Composable
private fun RunningNotificationCard() {
    val context = LocalContext.current
    Spacer(Modifier.height(8.dp))
    KapsulaCard {
        Column {
            Text(
                stringResource(R.string.settings_running_notification_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.settings_running_notification_hint),
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = {
                runCatching { context.startActivity(KeepAliveService.notificationSettings(context)) }
                    .onFailure {
                        runCatching { context.startActivity(PermissionIntents.notificationSettings(context)) }
                    }
            }) {
                Text(stringResource(R.string.gold_open_settings))
            }
        }
    }
}
