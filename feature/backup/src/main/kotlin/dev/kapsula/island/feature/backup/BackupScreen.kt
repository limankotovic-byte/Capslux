package dev.kapsula.island.feature.backup

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AlertResolver
import dev.kapsula.island.core.model.BackupCodec
import dev.kapsula.island.core.model.DarkMode
import dev.kapsula.island.core.model.KapsulaPalettes
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.components.ValueRow
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.kapsula.island.core.model.BackupSections
import dev.kapsula.island.core.model.WidgetSettings
import android.appwidget.AppWidgetManager

/**
 * Подэкран «Резервное копирование» (02 §6.3): экспорт и импорт документа настроек
 * файлом JSON через системный выбор файла (SAF). В оригинале это была Pro-функция,
 * у нас она доступна всем (01 §5, 11 §2.1).
 */
@Composable
fun BackupScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }

    val exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(SETTINGS_MIME),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val result = runCatching { writeSettings(context, uri, settings) }
                failed = result.isFailure
                status =
                    result.fold(
                        { context.getString(R.string.backup_exported) },
                        { context.getString(R.string.backup_failed_message, it.message.orEmpty()) },
                    )
            }
        }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                status = null
                val result = runCatching { importSettings(context, uri, updater) }
                result.fold(
                    onSuccess = { rebind ->
                        failed = false
                        status = context.getString(if (rebind) R.string.backup_rebind else R.string.backup_imported)
                    },
                    onFailure = { cause ->
                        failed = true
                        status = context.getString(R.string.backup_failed_message, cause.message.orEmpty())
                    },
                )
            }
        }

    BackupLayout(
        settings = settings,
        status = status,
        failed = failed,
        onExport = { exportLauncher.launch(EXPORT_FILE_NAME) },
        onImport = { importLauncher.launch(arrayOf(SETTINGS_MIME)) },
        onBack = onBack,
        modifier = modifier,
    )
}

/** Содержимое подэкрана: сводка настроек, кнопки файла и статус операции (02 §6.3). */
@Composable
private fun BackupLayout(
    settings: KapsulaSettings,
    status: String?,
    failed: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = LocalKapsulaDimens.current
    SubScreenScaffold(
        title = stringResource(R.string.backup_title),
        subtitle = stringResource(R.string.backup_subtitle),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(4.dp))
            BackupSummary(settings)
            SectionLabel(stringResource(R.string.backup_file_section))
            KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
                Column {
                    Text(
                        text = stringResource(R.string.backup_file_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row {
                        TextButton(onClick = onExport) {
                            Text(
                                text = stringResource(R.string.backup_export),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        TextButton(onClick = onImport) {
                            Text(
                                text = stringResource(R.string.backup_import),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    status?.let { message -> StatusLine(message = message, failed = failed) }
                }
            }
            SectionHint(stringResource(R.string.backup_privacy_hint))
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Сводка текущего состояния настроек перед экспортом (02 §6.3). */
@Composable
private fun BackupSummary(settings: KapsulaSettings) {
    val dimens = LocalKapsulaDimens.current
    val alerts = AlertCatalog.NOTIFICATION_ALERTS
    val enabled = alerts.count { AlertResolver.resolve(it.kind, settings)?.enabled == true }
    SectionLabel(stringResource(R.string.backup_current_section))
    KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
        Column {
            ValueRow(
                label = stringResource(R.string.backup_alerts_row),
                value = stringResource(R.string.backup_alerts_count, enabled, alerts.size),
            )
            ValueRow(label = stringResource(R.string.backup_theme_row), value = themeLabel(settings))
            ValueRow(
                label = stringResource(R.string.backup_hidden_apps_row),
                value = settings.island.hiddenPackages.size.toString(),
            )
            ValueRow(
                label = stringResource(R.string.backup_gestures_row),
                value = settings.gestures.size.toString(),
            )
        }
    }
}

/** Статус последней операции: успех — акцентом темы, ошибка — цветом ошибки. */
@Composable
private fun StatusLine(message: String, failed: Boolean) {
    val color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = color,
    )
}

/** Название активной темы: палитра и режим светлый/тёмный (02 §6.2). */
@Composable
private fun themeLabel(settings: KapsulaSettings): String {
    val theme = settings.theme
    val custom = theme.customAccentArgb
    val paletteName =
        if (theme.paletteId == KapsulaPalettes.CUSTOM_ID && custom != null) {
            KapsulaPalettes.customPalette(custom).displayName
        } else {
            KapsulaPalettes.byId(theme.paletteId).displayName
        }
    val mode =
        stringResource(
            when (theme.darkMode) {
                DarkMode.LIGHT -> R.string.backup_mode_light
                DarkMode.DARK -> R.string.backup_mode_dark
                DarkMode.SYSTEM -> R.string.backup_mode_system
            },
        )
    return stringResource(R.string.backup_theme_value, paletteName, mode)
}

/** Записывает документ настроек в выбранный файл (02 §6.3). */
private suspend fun writeSettings(
    context: Context,
    uri: Uri,
    settings: KapsulaSettings,
) {
    withContext(Dispatchers.IO) {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        val text = ImportCodec.encode(settings, BackupSections.ALL, System.currentTimeMillis(), version)
        val bytes = text.toByteArray()
        require(bytes.size <= MAX_BACKUP_BYTES) { context.getString(R.string.backup_too_large) }
        val stream =
            context.contentResolver.openOutputStream(uri)
                ?: error(context.getString(R.string.backup_missing_file))
        stream.use { it.write(bytes) }
    }
}

private suspend fun importSettings(context: Context, uri: Uri, updater: SettingsUpdater): Boolean =
    withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri)
            ?: error(context.getString(R.string.backup_unreadable_file))
        val bytes = stream.use { it.readNBytes(MAX_BACKUP_BYTES + 1) }
        require(bytes.size <= MAX_BACKUP_BYTES) { context.getString(R.string.backup_too_large) }
        val transform = ImportCodec.prepareImport(bytes.decodeToString(throwOnInvalidSequence = true))
        var rebind = false
        updater.commit { current ->
            val restored = transform(current)
            val id = restored.widget.appWidgetId
            // Widget IDs are local to the host; even a numeric match on another host is unsafe.
            rebind = id != WidgetSettings.NO_WIDGET &&
                (id != current.widget.appWidgetId || AppWidgetManager.getInstance(context).getAppWidgetInfo(id) == null)
            if (rebind) restored.copy(widget = WidgetSettings()) else restored
        }
        rebind
    }

private val ImportCodec = BackupCodec()
private const val MAX_BACKUP_BYTES = 2 * 1024 * 1024

/** Имя файла, которое подставляем в системный диалог сохранения (02 §6.3). */
private const val EXPORT_FILE_NAME = "kapsula-settings.json"

/** MIME-тип документа настроек для SAF. */
private const val SETTINGS_MIME = "application/json"
