package dev.kapsula.island.core.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.platform.PermissionIntents
import dev.kapsula.island.core.ui.R
import java.util.Locale

/** Explain the sensitive access before the user opens the system settings. */
@Composable
fun rememberAccessibilityConsent(): () -> Unit {
    val context = LocalContext.current
    var showing by remember { mutableStateOf(false) }
    if (showing) {
        AlertDialog(
            onDismissRequest = { showing = false },
            title = { Text(stringResource(R.string.setup_access_title)) },
            text = { Text(stringResource(R.string.setup_access_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showing = false
                    openSetupSettings(context, PermissionIntents.accessibilitySettings())
                }) {
                    Text(stringResource(R.string.setup_access_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { showing = false }) {
                    Text(stringResource(R.string.setup_access_decline))
                }
            },
        )
    }
    return { showing = true }
}

/** Do not infer that Android has blocked an app merely because access is absent. */
@Composable
fun RestrictedSettingsHelp(
    needsAccessibility: Boolean,
    needsListener: Boolean,
    showInitialAction: Boolean = false,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    if (!needsAccessibility && !needsListener) return
    val context = LocalContext.current
    val isSamsung = remember {
        Build.MANUFACTURER.equals("samsung", ignoreCase = true) ||
            Build.BRAND.equals("samsung", ignoreCase = true)
    }
    val requestAccessibility = rememberAccessibilityConsent()
    Spacer(Modifier.height(12.dp))
    KapsulaCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(
                    if (isSamsung) R.string.setup_restricted_samsung_title else R.string.setup_restricted_title,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.setup_restricted_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (showInitialAction) {
                RestrictedAccessActions(needsAccessibility, needsListener, requestAccessibility)
            }
            SetupInstruction(R.string.setup_restricted_step_open)
            SetupInstruction(
                if (isSamsung) R.string.setup_restricted_step_samsung else R.string.setup_restricted_step_generic,
                showMoreMenu = true,
            )
            Button(
                onClick = { openSetupSettings(context, PermissionIntents.appDetails(context)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.setup_app_info))
            }
            SetupInstruction(R.string.setup_restricted_step_return)
            RestrictedAccessActions(needsAccessibility, needsListener, requestAccessibility)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.setup_restricted_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RestrictedAccessActions(
    needsAccessibility: Boolean,
    needsListener: Boolean,
    requestAccessibility: () -> Unit,
) {
    val context = LocalContext.current
    if (needsAccessibility) {
        TextButton(onClick = requestAccessibility, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.setup_retry_accessibility))
        }
    }
    if (needsListener) {
        TextButton(
            onClick = { openSetupSettings(context, PermissionIntents.notificationListenerSettings()) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.setup_retry_listener))
        }
    }
}

@Composable
private fun SetupInstruction(
    @StringRes label: Int,
    showMoreMenu: Boolean = false,
) {
    Spacer(Modifier.height(10.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (showMoreMenu) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
fun OemBackgroundHelp() {
    val context = LocalContext.current
    val hint = remember { backgroundHint(Build.MANUFACTURER, Build.BRAND) }
    SetupHelpCard(
        title = stringResource(R.string.setup_background_title),
        body = stringResource(hint),
        onOpen = { openSetupSettings(context, PermissionIntents.appDetails(context)) },
    )
}

@Composable
private fun SetupHelpCard(
    title: String,
    body: String,
    onOpen: () -> Unit,
) {
    Spacer(Modifier.height(12.dp))
    KapsulaCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onOpen) {
                Text(stringResource(R.string.setup_app_info))
            }
        }
    }
}

/** OEM paths are hints, not claims that private switches can be queried or changed. */
@StringRes
internal fun backgroundHint(
    manufacturer: String,
    brand: String,
): Int {
    val names = setOf(manufacturer.lowercase(Locale.ROOT), brand.lowercase(Locale.ROOT))
    return when {
        names.any { it in setOf("xiaomi", "redmi", "poco", "blackshark") } -> R.string.setup_oem_xiaomi
        names.any { it in setOf("oppo", "realme", "oneplus") } -> R.string.setup_oem_coloros
        names.any { it in setOf("vivo", "iqoo") } -> R.string.setup_oem_vivo
        "samsung" in names -> R.string.setup_oem_samsung
        names.any { it in setOf("huawei", "honor") } -> R.string.setup_oem_huawei
        names.any { it in setOf("tecno", "infinix", "itel") } -> R.string.setup_oem_transsion
        else -> R.string.setup_oem_generic
    }
}

private fun openSetupSettings(
    context: Context,
    intent: Intent,
) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.setup_open_manually, Toast.LENGTH_LONG).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, R.string.setup_open_manually, Toast.LENGTH_LONG).show()
    }
}
