package dev.kapsula.island.feature.settings

import dev.kapsula.island.core.common.event.IslandEventBus
import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.kapsula.island.core.platform.PermissionIntents
import dev.kapsula.island.core.platform.PermissionStatus
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.OemBackgroundHelp
import dev.kapsula.island.core.ui.components.RestrictedSettingsHelp
import dev.kapsula.island.core.ui.components.rememberAccessibilityConsent
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/**
 * Экран «Разрешения» (07 §4–5): что уже выдано и что нужно — по одному пункту,
 * с объяснением «зачем». Системные экраны возвращают пользователя в приложение,
 * поэтому статусы перечитывает кнопка «Обновить статусы».
 */
@Composable
fun PermissionsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    var refresh by remember { mutableStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            IslandEventBus.permissionChanges.value++
            refresh++
        }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            IslandEventBus.permissionChanges.value++
            refresh++
        }
    val locationLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            IslandEventBus.permissionChanges.value++
            refresh++
        }
    val snapshot = remember(refresh) { PermissionSnapshot.read(context) }
    val requestPermission: (String) -> Unit = { permission -> permissionLauncher.launch(permission) }

    SubScreenScaffold(
        title = stringResource(R.string.settings_permissions_title),
        subtitle = stringResource(R.string.settings_permissions_screen_subtitle),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin)) {
            StatusRefreshRow(onClick = { refresh++ })
            SectionHint(text = stringResource(R.string.settings_permissions_reject_hint))
            PermissionGroup(
                title = stringResource(R.string.settings_permission_group_core),
                hint = stringResource(R.string.settings_permission_group_core_hint),
                level = PermissionLevel.CORE,
            ) {
                EssentialPermissionRows(context, snapshot)
            }
            RestrictedSettingsHelp(
                needsAccessibility = !snapshot.accessibility,
                needsListener = !snapshot.notificationListener,
            )
            PermissionGroup(
                title = stringResource(R.string.settings_permission_group_recommended),
                hint = stringResource(R.string.settings_permission_group_recommended_hint),
                level = PermissionLevel.RECOMMENDED,
            ) {
                RecommendedPermissionRows(context, snapshot, requestPermission)
            }
            OemBackgroundHelp()
            PermissionGroup(
                title = stringResource(R.string.settings_permission_group_optional),
                hint = stringResource(R.string.settings_permission_group_optional_hint),
                level = PermissionLevel.OPTIONAL,
            ) {
                OptionalPermissionRows(
                    context = context,
                    snapshot = snapshot,
                    requestPermission = requestPermission,
                    requestLocation = {
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            ),
                        )
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private enum class PermissionLevel { CORE, RECOMMENDED, OPTIONAL }

@Composable
private fun permissionColor(level: PermissionLevel, granted: Boolean): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when {
        granted -> if (dark) Color(0xFF76DFA9) else Color(0xFF176A43)
        level == PermissionLevel.CORE -> MaterialTheme.colorScheme.error
        level == PermissionLevel.RECOMMENDED -> if (dark) Color(0xFFFFC477) else Color(0xFF805000)
        else -> if (dark) Color(0xFF9DC8FF) else Color(0xFF285F9B)
    }
}

@Composable
private fun PermissionGroup(
    title: String,
    hint: String,
    level: PermissionLevel,
    content: @Composable () -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    KapsulaCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = permissionColor(level, false),
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

/** Only accessibility is required for displaying the overlay itself. */
@Composable
private fun EssentialPermissionRows(
    context: Context,
    snapshot: PermissionSnapshot,
) {
    val requestAccessibility = rememberAccessibilityConsent()
    PermissionStatusRow(
        title = stringResource(R.string.settings_permission_accessibility_title),
        subtitle = stringResource(R.string.settings_permission_accessibility_subtitle),
        granted = snapshot.accessibility,
        level = PermissionLevel.CORE,
        actionLabel = stringResource(R.string.settings_permission_action_open),
        onAction = {
            if (snapshot.accessibility) context.startActivity(PermissionIntents.accessibilitySettings())
            else requestAccessibility()
        },
    )
}

@Composable
private fun RecommendedPermissionRows(
    context: Context,
    snapshot: PermissionSnapshot,
    requestPermission: (String) -> Unit,
) {
    PermissionStatusRow(
        title = stringResource(R.string.settings_permission_listener_title),
        subtitle = stringResource(R.string.settings_permission_listener_subtitle),
        granted = snapshot.notificationListener,
        level = PermissionLevel.RECOMMENDED,
        actionLabel = stringResource(R.string.settings_permission_action_open),
        onAction = { context.startActivity(PermissionIntents.notificationListenerSettings()) },
    )
    if (PermissionStatus.notificationsRuntimeRequired()) PermissionStatusRow(
        title = stringResource(R.string.settings_permission_notifications_title),
        subtitle = stringResource(R.string.settings_permission_notifications_subtitle),
        granted = snapshot.notifications,
        level = PermissionLevel.RECOMMENDED,
        actionLabel = stringResource(R.string.settings_permission_action_allow),
        onAction = { requestPermission(Manifest.permission.POST_NOTIFICATIONS) },
    )
    PermissionStatusRow(
        title = stringResource(R.string.settings_permission_battery_title),
        subtitle = stringResource(R.string.settings_permission_battery_subtitle),
        granted = snapshot.batteryOptimization,
        level = PermissionLevel.RECOMMENDED,
        actionLabel = stringResource(R.string.settings_permission_action_open),
        onAction = { context.startActivity(PermissionIntents.batteryOptimizationSettings()) },
    )
}

/** Доступы отдельных оповещений (07 §5, шаг 6): их можно отклонить (07 §4). */
@Composable
private fun OptionalPermissionRows(
    context: Context,
    snapshot: PermissionSnapshot,
    requestPermission: (String) -> Unit,
    requestLocation: () -> Unit,
) {
    PermissionStatusRow(
        title = stringResource(R.string.settings_permission_dnd_title),
        subtitle = stringResource(R.string.settings_permission_dnd_subtitle),
        granted = snapshot.notificationPolicy,
        actionLabel = stringResource(R.string.settings_permission_action_open),
        onAction = { context.startActivity(PermissionIntents.notificationPolicySettings()) },
    )
    PermissionStatusRow(
        title = stringResource(R.string.settings_permission_location_title),
        subtitle = stringResource(R.string.settings_permission_location_subtitle),
        granted = snapshot.location,
        actionLabel = stringResource(R.string.settings_permission_action_allow),
        onAction = requestLocation,
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) PermissionStatusRow(
        title = stringResource(R.string.settings_permission_images_title),
        subtitle = stringResource(R.string.settings_permission_images_subtitle),
        granted = snapshot.mediaImages,
        actionLabel = stringResource(R.string.settings_permission_action_allow),
        onAction = { requestPermission(Manifest.permission.READ_MEDIA_IMAGES) },
    )
}

/** Строка одного доступа: заголовок, пояснение, статус и кнопка действия (07 §4–5). */
@Composable
private fun PermissionStatusRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    level: PermissionLevel = PermissionLevel.OPTIONAL,
) {
    val color = permissionColor(level, granted)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val status = when {
                granted -> R.string.settings_permission_granted
                level == PermissionLevel.CORE -> R.string.settings_permission_required
                level == PermissionLevel.RECOMMENDED -> R.string.settings_permission_recommended_status
                else -> R.string.settings_permission_optional_status
            }
            Surface(
                modifier = Modifier.padding(top = 4.dp),
                shape = MaterialTheme.shapes.small,
                color = color.copy(alpha = 0.12f),
                contentColor = color,
            ) {
                Text(
                    text = stringResource(status),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = onAction) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Кнопка «Обновить статусы»: перечитывает доступы после возврата из системных экранов (07 §5). */
@Composable
private fun StatusRefreshRow(onClick: () -> Unit) {
    KapsulaCard(onClick = onClick, modifier = Modifier.padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text(
                text = stringResource(R.string.settings_permissions_refresh),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Снимок выданных доступов; перечитывается по кнопке «Обновить статусы» (07 §4–5). */
private data class PermissionSnapshot(
    val accessibility: Boolean,
    val notificationListener: Boolean,
    val notifications: Boolean,
    val batteryOptimization: Boolean,
    val notificationPolicy: Boolean,
    val location: Boolean,
    val mediaImages: Boolean,
) {
    companion object {
        fun read(context: Context): PermissionSnapshot =
            PermissionSnapshot(
                accessibility = PermissionStatus.accessibilityEnabled(context),
                notificationListener = PermissionStatus.notificationListenerEnabled(context),
                notifications = PermissionStatus.notificationsGranted(context),
                batteryOptimization = PermissionStatus.batteryOptimizationIgnored(context),
                notificationPolicy = PermissionStatus.notificationPolicyGranted(context),
                location = PermissionStatus.runtimeGranted(context, Manifest.permission.ACCESS_FINE_LOCATION),
                mediaImages = PermissionStatus.runtimeGranted(context, Manifest.permission.READ_MEDIA_IMAGES),
            )
    }
}
