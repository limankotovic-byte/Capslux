package dev.kapsula.island.core.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.AlertConfig
import dev.kapsula.island.core.model.AlertDescriptor
import dev.kapsula.island.core.model.AlertGroup
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.platform.AlertTitles
import dev.kapsula.island.core.ui.R
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/**
 * Строка оповещения (02 §3): плитка значка, заголовок, подпись,
 * бейдж «нужно разрешение» и свитч.
 *
 * Тап по содержимому открывает настройку оповещения, свитч переключает его отдельно:
 * два разных действия не должны сливаться в один узел дерева доступности (02 §10).
 */
@Composable
fun AlertRow(
    descriptor: AlertDescriptor,
    config: AlertConfig,
    modifier: Modifier = Modifier,
    permissionGranted: Boolean = true,
    onClick: (() -> Unit)?,
    onToggle: (Boolean) -> Unit,
) {
    val title = AlertTitles.title(LocalContext.current, descriptor.kind)
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .then(
                        if (onClick != null) {
                            Modifier.quantumClickable(
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.alerts_open_settings),
                                onClick = onClick,
                            )
                        } else Modifier,
                    ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(icon = AlertIcons.forKind(descriptor.kind), accent = config.enabled)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    // Две строки вместо одной: при крупном системном шрифте заголовок не режется.
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text =
                            if (config.enabled) {
                                stringResource(R.string.alerts_duration_seconds, config.durationMs / 1000)
                            } else {
                                stringResource(R.string.alerts_disabled)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!permissionGranted) {
                        Spacer(Modifier.width(8.dp))
                        PermissionBadge()
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        KapsulaSwitch(
            checked = config.enabled,
            onCheckedChange = onToggle,
            // Без подписи свитч читается как «Вкл., переключатель» вне контекста строки.
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

/** Бейдж «нужно разрешение» (02 §3): виден, пока доступ не выдан. */
@Composable
fun PermissionBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Text(
            text = stringResource(R.string.alerts_permission_needed),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** Аккордеон группы оповещений (08 §5: `AlertGroupCard`). */
@Composable
fun AlertGroupCard(
    title: String,
    enabledCount: Int,
    total: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector,
    purrIndex: Int = 0,
    content: @Composable () -> Unit,
) {
    val dimens = LocalKapsulaDimens.current
    val expandedState = expandedStateLabel(expanded)
    val showPurrCat = isPurrTheme()
    val perch = if (showPurrCat) Modifier.purrPerch(title.hashCode(), purrIndex) else Modifier
    KapsulaCard(modifier = modifier.then(perch).animateContentSize()) {
        Column {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .quantumClickable(
                            role = Role.Button,
                            onClickLabel =
                                stringResource(
                                    if (expanded) R.string.alerts_collapse_group else R.string.alerts_expand_group,
                                ),
                            onClick = onToggleExpand,
                        )
                        .semantics { stateDescription = expandedState }
                        .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(icon = icon, accent = enabledCount > 0)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.alerts_group_enabled_count, enabledCount, total),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (showPurrCat) Spacer(Modifier.width(12.dp))
                androidx.compose.material3.Icon(
                    imageVector =
                        if (expanded) {
                            Icons.Filled.KeyboardArrowUp
                        } else {
                            Icons.Filled.KeyboardArrowDown
                        },
                    // Состояние «Развёрнуто/Свернуто» объявлено на самой строке.
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (expanded) {
                Column(modifier = Modifier.padding(top = dimens.itemSpacing)) {
                    if (isPurrTheme() && icon == Icons.Filled.Shield) {
                        PurrButterflyScene(Modifier.padding(bottom = dimens.itemSpacing))
                    }
                    content()
                }
            }
        }
    }
}

/** Значки каталога оповещений. Своя карта, чтобы каталог оставался данными. */
object AlertIcons {

    fun forGroup(group: AlertGroup): ImageVector =
        when (group) {
            AlertGroup.BATTERY -> Icons.Filled.Bolt
            AlertGroup.NETWORK -> Icons.Filled.Wifi
            AlertGroup.BLUETOOTH_USB -> Icons.Filled.Bluetooth
            AlertGroup.SOUND_SCREEN -> Icons.Filled.VolumeUp
            AlertGroup.PRIVACY -> Icons.Filled.Shield
            AlertGroup.APPS -> Icons.Filled.Apps
            AlertGroup.MEDIA -> Icons.Filled.MusicNote
        }

    fun forKind(kind: IslandKind): ImageVector = KindIcons[kind.id] ?: Icons.Filled.Apps

    /** Значок по идентификатору оповещения; неизвестное — нейтральная плитка. */
    private val KindIcons: Map<String, ImageVector> =
        mapOf(
            "charging_started" to Icons.Filled.Bolt,
            "charging_stopped" to Icons.Filled.BatteryChargingFull,
            "battery_full" to Icons.Filled.BatteryFull,
            "battery_low" to Icons.Filled.BatteryAlert,
            "power_save_changed" to Icons.Filled.BatterySaver,
            "wifi_connected" to Icons.Filled.Wifi,
            "wifi_disconnected" to Icons.Filled.WifiOff,
            "airplane_enabled" to Icons.Filled.AirplanemodeActive,
            "airplane_disabled" to Icons.Filled.AirplanemodeActive,
            "hotspot_enabled" to Icons.Filled.WifiTethering,
            "hotspot_disabled" to Icons.Filled.WifiTethering,
            "vpn_connected" to Icons.Filled.VpnKey,
            "vpn_disconnected" to Icons.Filled.VpnKey,
            "no_signal" to Icons.Filled.SignalCellularAlt,
            "nfc_enabled" to Icons.Filled.Nfc,
            "nfc_disabled" to Icons.Filled.Nfc,
            "location_enabled" to Icons.Filled.LocationOn,
            "location_disabled" to Icons.Filled.LocationOn,
            "mobile_data_enabled" to Icons.Filled.SignalCellularAlt,
            "mobile_data_disabled" to Icons.Filled.SignalCellularAlt,
            "bluetooth_connected" to Icons.Filled.Bluetooth,
            "bluetooth_disconnected" to Icons.Filled.Bluetooth,
            "usb_connected" to Icons.Filled.Usb,
            "usb_disconnected" to Icons.Filled.Usb,
            "usb_mode_changed" to Icons.Filled.Usb,
            "volume_changed" to Icons.Filled.VolumeUp,
            "ringer_changed" to Icons.Filled.VolumeUp,
            "dnd_changed" to Icons.Filled.DoNotDisturbOn,
            "alarm_ringing" to Icons.Filled.Alarm,
            "flashlight_on" to Icons.Filled.FlashlightOn,
            "brightness_changed" to Icons.Filled.Brightness6,
            "rotation_locked" to Icons.Filled.ScreenRotation,
            "screenshot_taken" to Icons.Filled.Screenshot,
            "screen_recording" to Icons.Filled.Videocam,
            "privacy_sensors" to Icons.Filled.Shield,
            "camera_active" to Icons.Filled.Shield,
            "camera_inactive" to Icons.Filled.Shield,
            "location_active" to Icons.Filled.LocationOn,
            "app_installed" to Icons.Filled.InstallMobile,
            "app_removed" to Icons.Filled.Delete,
            "media" to Icons.Filled.MusicNote,
        )
}
