package dev.kapsula.island.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AlertConfig
import dev.kapsula.island.core.model.AlertDescriptor
import dev.kapsula.island.core.model.AlertGroup
import dev.kapsula.island.core.model.AlertPermission
import dev.kapsula.island.core.model.AlertResolver
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.OngoingEventsConfig
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.model.ThemePreset
import dev.kapsula.island.core.model.resolvedPreset
import dev.kapsula.island.core.ui.components.SakuraThemeHero
import dev.kapsula.island.core.ui.components.WinterThemeHero
import dev.kapsula.island.core.ui.components.RainThemeHero
import dev.kapsula.island.core.ui.components.MoltenThemeHero
import dev.kapsula.island.core.ui.components.AbyssThemeHero
import dev.kapsula.island.core.ui.components.GemstoneHero
import dev.kapsula.island.core.ui.components.AquarelleHero
import dev.kapsula.island.core.ui.components.ArtPrintHero
import dev.kapsula.island.core.ui.components.PurrHero
import dev.kapsula.island.core.ui.components.purrButterflyBackground
import androidx.compose.foundation.layout.heightIn
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.platform.AlertPermissions
import dev.kapsula.island.core.platform.PermissionIntents
import dev.kapsula.island.core.platform.PermissionStatus
import dev.kapsula.island.core.render.IslandContent
import dev.kapsula.island.core.ui.components.AlertGroupCard
import dev.kapsula.island.core.ui.components.AlertIcons
import dev.kapsula.island.core.ui.components.AlertRow
import dev.kapsula.island.core.ui.components.BannerRow
import dev.kapsula.island.core.ui.components.ChoiceChips
import dev.kapsula.island.core.ui.components.IslandPreview
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.KapsulaSwitch
import dev.kapsula.island.core.ui.components.NeonBrandHeader
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SegmentedPair
import dev.kapsula.island.core.ui.components.SwitchRow
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.CoralColors
import dev.kapsula.island.core.ui.theme.QuantumColors

private val AlertGroupTitleRes: Map<AlertGroup, Int> =
    mapOf(
        AlertGroup.BATTERY to R.string.home_group_battery,
        AlertGroup.NETWORK to R.string.home_group_network,
        AlertGroup.BLUETOOTH_USB to R.string.home_group_bluetooth_usb,
        AlertGroup.SOUND_SCREEN to R.string.home_group_sound_screen,
        AlertGroup.PRIVACY to R.string.home_group_privacy,
        AlertGroup.APPS to R.string.home_group_apps,
        AlertGroup.MEDIA to R.string.home_group_media,
    )

@Composable
fun alertGroupTitle(group: AlertGroup): String = stringResource(AlertGroupTitleRes.getValue(group))

val AlertGroupOrder: List<AlertGroup> =
    listOf(
        AlertGroup.BATTERY,
        AlertGroup.NETWORK,
        AlertGroup.BLUETOOTH_USB,
        AlertGroup.SOUND_SCREEN,
        AlertGroup.PRIVACY,
        AlertGroup.APPS,
    )

fun alertConfigFor(
    settings: KapsulaSettings,
    descriptor: AlertDescriptor,
): AlertConfig = settings.alerts.firstOrNull { it.kind == descriptor.kind } ?: AlertResolver.defaultConfig(descriptor)

fun KapsulaSettings.withAlertEnabled(
    descriptor: AlertDescriptor,
    enabled: Boolean,
): KapsulaSettings {
    val current = alertConfigFor(this, descriptor)
    return copy(alerts = alerts.filterNot { it.kind == descriptor.kind } + current.copy(enabled = enabled))
}

/**
 * Вкладка «Главная» (02 §2): состояние острова, счётчик оповещений и шесть групп.
 * Лимита оповещений нет — это наше отличие от оригинала (F-11, 01 §5).
 */
@Composable
fun HomeScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    modifier: Modifier = Modifier,
) {
    val dimens = LocalKapsulaDimens.current
    val context = LocalContext.current
    var previewExpanded by remember { mutableStateOf(false) }
    var expandedGroup by remember { mutableStateOf<AlertGroup?>(null) }
    var permissionRefresh by remember { mutableStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permissionRefresh++ }

    val serviceEnabled by remember(context) { PermissionStatus.observeAccessibility(context) }
        .collectAsStateWithLifecycle(initialValue = PermissionStatus.accessibilityEnabled(context))
    val alerts = AlertCatalog.NOTIFICATION_ALERTS
    val enabledCount = alerts.count { alertConfigFor(settings, it).enabled }

    Column(modifier = modifier.fillMaxWidth()) {
        NeonBrandHeader(title = stringResource(R.string.home_app_name))

        val gemTheme = DualToneTheme.forPreset(settings.resolvedPreset())?.takeIf { it.studio?.gemstone == true }
        val printTheme = DualToneTheme.forPreset(settings.resolvedPreset())?.takeIf { it.studio?.artPrint == true }
        if (printTheme != null) {
            ArtPrintHero(printTheme, Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        } else if (settings.resolvedPreset() == ThemePreset.MIDNIGHT_PURR) {
            PurrHero(Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        } else if (settings.resolvedPreset() == ThemePreset.AQUARELLE_ATELIER) {
            AquarelleHero(Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        } else if (gemTheme != null) {
            GemstoneHero(gemTheme, Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        } else if (settings.resolvedPreset() == ThemePreset.SAKURA_REVERIE) {
            SakuraThemeHero(Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        } else if (settings.resolvedPreset() == ThemePreset.MIDNIGHT_SNOWFALL) {
            WinterThemeHero(Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        } else if (settings.resolvedPreset() == ThemePreset.RAIN_VEIL) {
            RainThemeHero(Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        } else if (settings.resolvedPreset() == ThemePreset.MOLTEN_RIFT) {
            MoltenThemeHero(Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        } else if (settings.resolvedPreset() == ThemePreset.ABYSSAL_BLOOM) {
            AbyssThemeHero(Modifier.padding(horizontal = dimens.pageMargin))
            Spacer(Modifier.height(12.dp))
        }
        KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
            Column {
                IslandPreview(
                    settings = settings,
                    expanded = previewExpanded,
                    visualActive = settings.island.enabled,
                    modifier = Modifier.clickable { previewExpanded = !previewExpanded },
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text =
                                stringResource(
                                    when {
                                        !settings.island.enabled -> R.string.home_status_disabled
                                        !serviceEnabled -> R.string.home_status_permission_needed
                                        else -> R.string.home_status_active
                                    },
                                ),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text =
                                stringResource(
                                    if (previewExpanded) {
                                        R.string.home_preview_expanded
                                    } else {
                                        R.string.home_preview_collapsed_hint
                                    },
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    KapsulaSwitch(
                        checked = settings.island.enabled,
                        onCheckedChange = { value ->
                            updater.update { it.copy(island = it.island.copy(enabled = value)) }
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        WarningBanner(
            serviceEnabled = serviceEnabled,
            modifier = Modifier.padding(horizontal = dimens.pageMargin),
        )

        SectionLabel(stringResource(R.string.home_alerts_section))
        SectionHint(stringResource(R.string.home_alerts_hint))

        KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
            val purr = settings.resolvedPreset() == ThemePreset.MIDNIGHT_PURR
            val summary = if(purr) Modifier.fillMaxWidth().heightIn(min=122.dp)
                .purrButterflyBackground().padding(end=100.dp) else Modifier
            Column(modifier=summary) {
                Text(
                    text = stringResource(R.string.home_alerts_enabled_count, enabledCount, alerts.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val coral = LocalKapsulaCoral.current
                if (LocalKapsulaNeon.current || coral) {
                    Spacer(Modifier.height(10.dp))
                    val progress = animateFloatAsState(
                        targetValue = enabledCount.toFloat() / alerts.size.coerceAtLeast(1),
                        animationSpec = tween(300),
                        label = "quantum-alert-meter",
                    )
                    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                        val radius = CornerRadius(size.height / 2f)
                        drawRoundRect(if (coral) CoralColors.Border else QuantumColors.Border, cornerRadius = radius)
                        val width = size.width * progress.value.coerceIn(0f, 1f)
                        if (width > 0f) drawRoundRect(
                            Brush.horizontalGradient(
                                if (coral) {
                                    listOf(CoralColors.Tide, CoralColors.Coral)
                                } else {
                                    listOf(QuantumColors.Cyan, QuantumColors.Violet)
                                },
                            ),
                            size = Size(width, size.height), cornerRadius = radius,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.padding(horizontal = dimens.pageMargin),
        ) {
            AlertGroupOrder.forEachIndexed { index, group ->
                val groupAlerts = AlertCatalog.byGroup(group)
                AlertGroupCard(
                    purrIndex = index,
                    title = alertGroupTitle(group),
                    icon = AlertIcons.forGroup(group),
                    enabledCount = groupAlerts.count { alertConfigFor(settings, it).enabled },
                    total = groupAlerts.size,
                    expanded = expandedGroup == group,
                    onToggleExpand = { expandedGroup = if (expandedGroup == group) null else group },
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    groupAlerts.forEach { descriptor ->
                        PublicAlertRow(settings, updater, descriptor, permissionRefresh)
                    }
                }
            }
            MediaRow(settings = settings, updater = updater, permissionRefresh = permissionRefresh)
        }
        OngoingEventsPanel(settings, updater)
    }
}

/** Live event categories have real notification-listener filtering behind the toggles. */
@Composable
private fun OngoingEventsPanel(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
) {
    val config = settings.ongoing
    val dimens = LocalKapsulaDimens.current
    var expanded by remember { mutableStateOf(false) }
    var demoExpanded by remember { mutableStateOf(false) }
    val live by IslandEventBus.ongoing.collectAsStateWithLifecycle()
    val update: ((OngoingEventsConfig) -> OngoingEventsConfig) -> Unit = { transform ->
        updater.update { it.copy(ongoing = transform(it.ongoing)) }
    }
    SectionLabel(stringResource(R.string.home_ongoing_title))
    SectionHint(stringResource(R.string.home_ongoing_description))
    KapsulaCard(
        modifier = Modifier.padding(horizontal = dimens.pageMargin).animateContentSize(),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_ongoing_enabled),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                KapsulaSwitch(
                    checked = config.enabled,
                    onCheckedChange = { enabled -> update { it.copy(enabled = enabled) } },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = live?.let { stringResource(R.string.home_ongoing_running, it.title) }
                    ?: stringResource(R.string.home_ongoing_idle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            SegmentedPair(
                options = listOf(
                    stringResource(R.string.home_ongoing_collapsed),
                    stringResource(R.string.home_ongoing_expanded),
                ),
                selectedIndex = if (demoExpanded) 1 else 0,
                onSelect = { index -> demoExpanded = index == 1 },
            )
            Spacer(Modifier.height(8.dp))
            IslandPreview(
                settings = settings.copy(companion = settings.companion.copy(enabled = false)),
                content = IslandContent(
                    title = live?.title ?: stringResource(R.string.home_ongoing_sample_title),
                    subtitle = live?.subtitle ?: stringResource(R.string.home_ongoing_sample_detail),
                    accentColorArgb = config.accentColorArgb,
                ),
                expanded = demoExpanded,
                height = 168.dp,
                visualActive = config.enabled,
                modifier = Modifier.clickable { demoExpanded = !demoExpanded },
            )
            OutlinedButton(onClick = { expanded = !expanded }) {
                Text(
                    stringResource(
                        if (expanded) R.string.home_ongoing_close else R.string.home_ongoing_customize,
                    ),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    SwitchRow(
                        title = stringResource(R.string.home_ongoing_navigation),
                        checked = config.navigation,
                        onCheckedChange = { value -> update { it.copy(navigation = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.home_ongoing_calls),
                        checked = config.calls,
                        onCheckedChange = { value -> update { it.copy(calls = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.home_ongoing_timers),
                        checked = config.timers,
                        onCheckedChange = { value -> update { it.copy(timers = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.home_ongoing_other),
                        subtitle = stringResource(R.string.home_ongoing_other_hint),
                        checked = config.other,
                        onCheckedChange = { value -> update { it.copy(other = value) } },
                    )
                    Text(
                        stringResource(R.string.home_ongoing_accent),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    val accentOptions = listOf<Long?>(null, LIVE_BLUE, LIVE_VIOLET, LIVE_MINT)
                    ChoiceChips(
                        options = listOf(
                            stringResource(R.string.home_ongoing_accent_theme),
                            stringResource(R.string.home_ongoing_accent_blue),
                            stringResource(R.string.home_ongoing_accent_violet),
                            stringResource(R.string.home_ongoing_accent_mint),
                        ),
                        selectedIndex = accentOptions.indexOf(config.accentColorArgb).coerceAtLeast(0),
                        onSelect = { index ->
                            update { it.copy(accentColorArgb = accentOptions[index]) }
                        },
                        columns = 2,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.home_ongoing_transfer_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun WarningBanner(
    serviceEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (serviceEnabled) return
    val context = LocalContext.current
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.home_service_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        BannerRow(
            text = stringResource(R.string.home_accessibility_banner),
            actionLabel = stringResource(R.string.home_enable_service),
            onAction = { context.startActivity(PermissionIntents.accessibilitySettings()) },
        )
    }
}

@Composable
private fun MediaRow(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    permissionRefresh: Int,
) {
    val context = LocalContext.current
    val descriptor = AlertCatalog.MEDIA
    KapsulaCard {
        Column {
            SwitchRow(
                title = alertGroupTitle(AlertGroup.MEDIA),
                subtitle = stringResource(R.string.home_media_subtitle),
                checked = alertConfigFor(settings, descriptor).enabled,
                onCheckedChange = { value ->
                    updater.update { it.withAlertEnabled(descriptor, value) }
                    if (value && !PermissionStatus.notificationListenerEnabled(context)) {
                        openAlertPermission(context, descriptor)
                    }
                },
            )
            PublicAlertRow(settings, updater, descriptor, permissionRefresh)
        }
    }
}

/** A public alert opens Android settings only when access is missing. */
@Composable
private fun PublicAlertRow(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    descriptor: AlertDescriptor,
    permissionRefresh: Int,
) {
    val context = LocalContext.current
    val granted = remember(context, descriptor, permissionRefresh) {
        if (descriptor.kind == AlertCatalog.MEDIA.kind) PermissionStatus.notificationListenerEnabled(context)
        else AlertPermissions.granted(context, descriptor.permission)
    }
    AlertRow(
        descriptor = descriptor,
        config = alertConfigFor(settings, descriptor),
        permissionGranted = granted,
        onClick = if (granted) null else ({ openAlertPermission(context, descriptor) }),
        onToggle = { value ->
            updater.update { it.withAlertEnabled(descriptor, value) }
            if (value && !granted) openAlertPermission(context, descriptor)
        },
    )
}

private fun openAlertPermission(context: android.content.Context, descriptor: AlertDescriptor) {
    val intent = when {
        descriptor.kind == AlertCatalog.MEDIA.kind -> PermissionIntents.notificationListenerSettings()
        descriptor.permission == AlertPermission.NOTIFICATION_POLICY -> PermissionIntents.notificationPolicySettings()
        else -> PermissionIntents.appDetails(context)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching { context.startActivity(PermissionIntents.appDetails(context)) }
    }
}

private const val LIVE_BLUE: Long = 0xFF74C8FF
private const val LIVE_VIOLET: Long = 0xFFBD92FF
private const val LIVE_MINT: Long = 0xFF71EAC2
