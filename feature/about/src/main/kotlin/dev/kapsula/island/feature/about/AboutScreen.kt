package dev.kapsula.island.feature.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.platform.update.ApkInstaller
import dev.kapsula.island.core.platform.update.InstallResult
import dev.kapsula.island.core.platform.update.UpdateCheck
import dev.kapsula.island.core.platform.update.UpdateClient
import dev.kapsula.island.core.platform.update.UpdateChannel
import dev.kapsula.island.core.platform.update.UpdateConfig
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.SwitchRow
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import kotlinx.coroutines.launch
import java.io.File

private const val CONTACT = "limankotovic@gmail.com"

@Suppress("UnusedParameter")
@Composable
fun AboutScreen(settings: KapsulaSettings, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val repository = UpdateConfig.repositoryPage
    val version = remember(context) { installedVersion(context) }
    val icon = remember(context) {
        context.packageManager.getApplicationIcon(context.applicationInfo).toBitmap(192, 192).asImageBitmap()
    }
    var privacy by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    val report = stringResource(
        R.string.about_report_template, "${Build.MANUFACTURER} ${Build.MODEL}", Build.VERSION.RELEASE, version,
    )
    val subject = stringResource(R.string.about_report_subject)
    val failure = stringResource(R.string.about_link_failed)
    val copied = stringResource(R.string.about_copied)
    val close = stringResource(android.R.string.ok)

    SubScreenScaffold(title = stringResource(R.string.about_title), onBack = onBack, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KapsulaCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(88.dp))
                    Text("Capslux", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        stringResource(R.string.about_version_name, version),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(stringResource(R.string.about_what_body), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (repository != null) {
                KapsulaCard {
                    NavRow(title = stringResource(R.string.about_star), subtitle = "") {
                        openExternal(context, repository, failure)
                    }
                }
            }
            KapsulaCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painterResource(R.drawable.developer_cat),
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                        )
                        Column {
                            Text(stringResource(R.string.about_developer), style = MaterialTheme.typography.labelMedium)
                            Text("Liman Kot", style = MaterialTheme.typography.titleMedium)
                            Text(CONTACT, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    NavRow(
                        title = stringResource(R.string.about_report),
                        subtitle = stringResource(R.string.about_report_hint),
                    ) {
                        reporting = true
                    }
                }
            }
            KapsulaCard {
                NavRow(
                    title = stringResource(R.string.about_privacy),
                    subtitle = stringResource(R.string.about_privacy_hint),
                ) {
                    privacy = true
                }
            }
        }
    }
    if (privacy) {
        AlertDialog(
            onDismissRequest = { privacy = false },
            title = { Text(stringResource(R.string.about_privacy)) },
            text = {
                Text(
                    stringResource(R.string.about_policy),
                    Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { privacy = false }) { Text(close) } },
        )
    }
    if (reporting) {
        AlertDialog(
            onDismissRequest = { reporting = false },
            title = { Text(stringResource(R.string.about_report)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(report, style = MaterialTheme.typography.bodySmall)
                    NavRow(title = stringResource(R.string.about_email), subtitle = CONTACT) {
                        val uri = "mailto:$CONTACT?subject=${Uri.encode(subject)}&body=${Uri.encode(report)}"
                        openExternal(context, uri, failure)
                    }
                    NavRow(
                        title = stringResource(R.string.about_copy_report),
                        subtitle = stringResource(R.string.about_report_hint),
                    ) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Capslux", report))
                        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                    }
                    if (repository != null) {
                        NavRow(title = stringResource(R.string.about_github_issue), subtitle = "GitHub") {
                            val url = "$repository/issues/new?title=${Uri.encode(subject)}&body=${Uri.encode(report)}"
                            openExternal(context, url, failure)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { reporting = false }) { Text(close) } },
        )
    }
}

@Composable
fun UpdatesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val version = remember(context) { installedVersion(context) }
    SubScreenScaffold(
        title = stringResource(R.string.about_updates),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KapsulaCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.about_version_name, version),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    UpdatesPanel(version)
                }
            }
        }
    }
}

@Composable
private fun UpdatesPanel(version: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storeManaged = UpdateChannel.isStoreManaged(context)
    val configured = UpdateConfig.isConfigured && !storeManaged
    var auto by remember { mutableStateOf(UpdateMonitoring.enabled(context)) }
    var interval by remember { mutableStateOf(UpdateMonitoring.intervalHours(context)) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateCheck?>(null) }
    val installer = remember(context) { ApkInstaller(context) }
    var downloaded by remember { mutableStateOf<File?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    val downloadFailed = stringResource(R.string.about_update_apk_failed)
    val installPermission = stringResource(R.string.about_update_install_permission)
    val failed = stringResource(R.string.about_link_failed)

    if (storeManaged) {
        Text(
            stringResource(R.string.about_update_store_managed),
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }

    SwitchRow(
        title = stringResource(R.string.about_auto),
        subtitle = stringResource(if (configured) R.string.about_auto_hint else R.string.about_update_auto_disabled),
        checked = configured && auto,
        enabled = configured,
        onCheckedChange = {
            UpdateMonitoring.setEnabled(context, it)
            auto = it
        },
    )
    if (configured && auto) {
        val intervals = listOf(
            12L to R.string.about_interval_12,
            24L to R.string.about_interval_24,
            72L to R.string.about_interval_72,
            168L to R.string.about_interval_168,
        )
        intervals.chunked(2).forEach { options ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (hours, label) ->
                    FilterChip(
                        modifier = Modifier.weight(1f),
                        selected = interval == hours,
                        onClick = {
                            UpdateMonitoring.setInterval(context, hours)
                            interval = hours
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        }
    }
    val status = when {
        busy -> stringResource(R.string.about_update_busy)
        result is UpdateCheck.UpToDate -> stringResource(R.string.about_update_latest)
        result is UpdateCheck.Available -> {
            val available = result as UpdateCheck.Available
            stringResource(R.string.about_update_available, available.info.version)
        }
        result is UpdateCheck.Failed -> stringResource(R.string.about_update_failed)
        !configured -> stringResource(R.string.about_update_disabled)
        else -> stringResource(R.string.about_update_idle)
    }
    Text(status, style = MaterialTheme.typography.bodySmall)
    val updateActionBusy = busy || downloading || installing
    if (configured && !updateActionBusy) {
        NavRow(title = stringResource(R.string.about_check), subtitle = "GitHub Releases") {
            busy = true
            downloaded = null
            scope.launch {
                try { result = UpdateClient(version).check() } finally { busy = false }
            }
        }
    }
    val info = (result as? UpdateCheck.Available)?.info
    if (info != null && !busy) {
        NavRow(title = stringResource(R.string.about_update_open), subtitle = info.version) {
            openExternal(context, info.pageUrl, failed)
        }
    }
    if (downloading) {
        Text(
            stringResource(R.string.about_download) + " " + (progress.coerceIn(0f, 1f) * 100).toInt() + "%",
            style = MaterialTheme.typography.bodySmall,
        )
    } else if (!busy && info != null && info.apkUrl?.let(UpdateConfig::isOfficialApkUrl) == true) {
        val file = downloaded
        if (file == null) {
            NavRow(title = stringResource(R.string.about_download), subtitle = "GitHub") {
                downloading = true
                progress = 0f
                scope.launch {
                    try {
                        installer.download(info) { progress = it }.fold(
                            onSuccess = { downloaded = it },
                            onFailure = { Toast.makeText(context, downloadFailed, Toast.LENGTH_LONG).show() },
                        )
                    } finally {
                        downloading = false
                    }
                }
            }
        } else if (!installing) {
            NavRow(title = stringResource(R.string.about_update_install), subtitle = info.version) {
                installing = true
                scope.launch {
                    try {
                        when (val install = installer.install(file)) {
                            InstallResult.Started -> Unit
                            is InstallResult.NeedsPermission -> {
                                Toast.makeText(context, installPermission, Toast.LENGTH_LONG).show()
                                runCatching { context.startActivity(install.intent) }
                                    .onFailure { Toast.makeText(context, failed, Toast.LENGTH_SHORT).show() }
                            }
                            is InstallResult.Failed -> {
                                Toast.makeText(context, downloadFailed, Toast.LENGTH_LONG).show()
                            }
                        }
                    } finally {
                        installing = false
                    }
                }
            }
        }
    }

}

@Suppress("DEPRECATION")
internal fun installedVersion(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

private fun openExternal(context: Context, url: String, failure: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, failure, Toast.LENGTH_SHORT).show() }
}
