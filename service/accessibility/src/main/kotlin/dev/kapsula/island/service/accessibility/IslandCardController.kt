package dev.kapsula.island.service.accessibility

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.common.event.VpnCardStore
import dev.kapsula.island.core.common.event.VpnNotificationHint
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.NotificationCommand
import dev.kapsula.island.core.model.NotificationCommandRequest
import dev.kapsula.island.core.model.OngoingClockMode
import dev.kapsula.island.core.model.VpnCardConfig
import dev.kapsula.island.core.render.IslandChip
import dev.kapsula.island.core.render.IslandChipIds
import dev.kapsula.island.core.render.IslandContent
import dev.kapsula.island.core.render.IslandDetail
import dev.kapsula.island.core.render.IslandGlyph
import dev.kapsula.island.core.render.IslandSlider
import dev.kapsula.island.core.render.IslandSliderIds
import dev.kapsula.island.service.media.MediaControls
import dev.kapsula.island.service.media.MediaSource
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Содержимое и действия раскрытой карточки (04 §2):
 *  - **громкость** — медиа и чипы режимов; шеврон добавляет звонок и будильник;
 *  - **медиа** — чипы «предыдущий / пауза-играть / следующий».
 *
 * Карточка живёт в движке оверлея, звуком управляет [AudioCardActions],
 * медиа — [MediaControls]: только публичные API без системных привилегий.
 */
@Suppress("TooManyFunctions") // Подготовка карточек и маршрутизация их контролов.
class IslandCardController(
    private val context: Context,
    private val media: MediaControls,
    private val vpnConfig: () -> VpnCardConfig = { VpnCardConfig() },
    private val onRefresh: (IslandContent) -> Unit = {},
) : dev.kapsula.island.service.overlay.OverlayEngine.CardListener {

    private var lastKind: IslandKind? = null
    private var lastBase: IslandContent? = null
    private var volumeDetails = false
    private val probeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var vpnLatency: String? = null
    private var vpnMeasuring = false

    private val audio = AudioCardActions(context, onChanged = ::refreshCard)
    private val wifi = WifiCardReader(context)

    init {
        audio.start()
    }

    private val screenshots = ScreenshotActions(context)

    /** Подпись «вкл/выкл» для карточек-тумблеров: активное состояние читается словами, а не цветом. */
    private fun toggleTitle(active: Boolean): String =
        context.getString(if (active) R.string.accessibility_toggle_on else R.string.accessibility_toggle_off)

    @Suppress("CyclomaticComplexMethod") // Диспетчер по видам событий: одна ветка — одна карточка.
    fun decorate(
        kind: IslandKind,
        content: IslandContent,
        fresh: Boolean = false,
    ): IslandContent {
        if (fresh || lastKind != kind) volumeDetails = false
        lastKind = kind
        lastBase = content
        return when (kind) {
            AlertCatalog.VOLUME_CHANGED.kind -> volumeContent(volumeBase(content), syncValue = true)
            AlertCatalog.RINGER_CHANGED.kind -> volumeContent(content)
            MediaSource.MEDIA_KIND -> mediaContent(content)
            AlertCatalog.WIFI_CONNECTED.kind -> wifiContent(content)
            AlertCatalog.VPN_CONNECTED.kind -> vpnContent(content)
            IslandKind("message_telegram") -> telegramContent(content)
            FileTransfer.KIND -> transferContent(content)
            FileTransfer.STORE_INSTALLED_KIND -> installedContent(context, content)
            FileTransfer.DOWNLOADED_KIND -> transferContent(content)
            AlertCatalog.SCREENSHOT_TAKEN.kind -> screenshotContent(content)
            AlertCatalog.FLASHLIGHT_ON.kind -> torchContent(content)
            AlertCatalog.CAMERA_ACTIVE.kind, AlertCatalog.CAMERA_INACTIVE.kind ->
                content.copy(value = toggleTitle(content.active == true))
            AlertCatalog.NFC_ENABLED.kind, AlertCatalog.NFC_DISABLED.kind,
            AlertCatalog.LOCATION_ENABLED.kind, AlertCatalog.LOCATION_DISABLED.kind,
            AlertCatalog.MOBILE_DATA_ENABLED.kind, AlertCatalog.MOBILE_DATA_DISABLED.kind -> toggleContent(content)
            else -> if (kind.id.startsWith("ongoing_")) ongoingContent(content) else content
        }
    }

    private fun toggleContent(content: IslandContent): IslandContent =
        content.copy(
            value = context.getString(if (content.active == true)
                R.string.accessibility_toggle_on else R.string.accessibility_toggle_off),
            chips = listOf(IslandChip(
                IslandChipIds.SYSTEM_TOGGLE_SETTINGS,
                context.getString(R.string.accessibility_toggle_settings),
            )),
        )

    private fun volumeBase(content: IslandContent): IslandContent =
        content.copy(
            title = context.getString(R.string.accessibility_card_volume_title),
            subtitle = "",
        )

    /** Пересобрать карточку из текущего состояния системы: чипы не должны врать. */
    private fun refreshCard() {
        val kind = lastKind
        val base = lastBase
        val volumeKind =
            kind == AlertCatalog.VOLUME_CHANGED.kind || kind == AlertCatalog.RINGER_CHANGED.kind
        if (kind != null && base != null && volumeKind) onRefresh(decorate(kind, base))
    }

    private fun volumeContent(
        content: IslandContent,
        syncValue: Boolean = false,
    ): IslandContent {
        if (!audio.isAvailable) return content
        val mediaValue = audio.fraction(AudioManager.STREAM_MUSIC)
        val value = if (syncValue) "${(mediaValue * PERCENT_MAX).roundToInt()} $PERCENT_SIGN" else content.value
        return content.copy(
            value = value,
            sliders = volumeSliders(mediaValue),
            chips =
                listOf(
                    IslandChip(
                        IslandChipIds.MUTE,
                        context.getString(R.string.accessibility_card_mute),
                        selected = audio.ringerMode == AudioManager.RINGER_MODE_SILENT,
                    ),
                    IslandChip(
                        IslandChipIds.VIBRATE,
                        context.getString(R.string.accessibility_card_vibrate),
                        selected = audio.ringerMode == AudioManager.RINGER_MODE_VIBRATE,
                    ),
                ),
            expandable = true,
            controlsExpanded = volumeDetails,
        )
    }

    private fun volumeSliders(mediaValue: Float): List<IslandSlider> =
        buildList {
            add(IslandSlider(
                IslandSliderIds.VOLUME, mediaValue, context.getString(R.string.accessibility_card_media_volume),
            ))
            if (volumeDetails) {
                add(streamSlider(
                    IslandSliderIds.RINGER, AudioManager.STREAM_RING, R.string.accessibility_card_ring_volume,
                ))
                add(
                    streamSlider(
                        IslandSliderIds.NOTIFICATIONS,
                        AudioManager.STREAM_NOTIFICATION,
                        R.string.accessibility_card_notification_volume,
                    ),
                )
                add(streamSlider(
                    IslandSliderIds.ALARM, AudioManager.STREAM_ALARM, R.string.accessibility_card_alarm_volume,
                ))
            }
        }

    private fun streamSlider(id: String, stream: Int, label: Int): IslandSlider =
        IslandSlider(id, audio.fraction(stream), context.getString(label))

    override fun onExpandMore() {
        if (lastKind != AlertCatalog.VOLUME_CHANGED.kind && lastKind != AlertCatalog.RINGER_CHANGED.kind) return
        volumeDetails = !volumeDetails
        refreshCard()
    }

    /** Управление музыкой — три круглые кнопки: подписи остаются для озвучки и нажатий. */
    private fun mediaContent(content: IslandContent): IslandContent {
        val playing = media.isPlaying()
        return content.copy(
            chips =
                listOf(
                    IslandChip(
                        IslandChipIds.PREVIOUS,
                        context.getString(R.string.accessibility_card_previous),
                        icon = IslandGlyph.PREVIOUS,
                    ),
                    IslandChip(
                        IslandChipIds.PLAY_PAUSE,
                        context.getString(
                            if (playing) R.string.accessibility_card_pause else R.string.accessibility_card_play,
                        ),
                        selected = playing,
                        icon = if (playing) IslandGlyph.PAUSE else IslandGlyph.PLAY,
                    ),
                    IslandChip(
                        IslandChipIds.NEXT,
                        context.getString(R.string.accessibility_card_next),
                        icon = IslandGlyph.NEXT,
                    ),
                ),
        )
    }

    /** Connected network: only facts provided by the chipset and allowed by the OS. */
    private fun wifiContent(content: IslandContent): IslandContent {
        val current = wifi.snapshot()
        val unavailable = context.getString(R.string.accessibility_card_unavailable)
        return content.copy(
            title = context.getString(R.string.accessibility_card_wifi_title),
            subtitle = wifiName(current, content),
            value = "",
            details = listOf(
                IslandDetail(
                    context.getString(R.string.accessibility_card_wifi_signal),
                    wifiSignal(current, unavailable),
                ),
                IslandDetail(context.getString(R.string.accessibility_card_wifi_band), wifiBand(current, unavailable)),
                IslandDetail(
                    context.getString(R.string.accessibility_card_wifi_channel),
                    current.channel?.toString() ?: unavailable,
                ),
                IslandDetail(
                    context.getString(R.string.accessibility_card_wifi_link_speed),
                    wifiSpeed(current, unavailable),
                ),
            ),
            chips = listOf(
                IslandChip(IslandChipIds.WIFI_PANEL, context.getString(R.string.accessibility_card_wifi_internet)),
                IslandChip(IslandChipIds.WIFI_SETTINGS, context.getString(R.string.accessibility_card_wifi_settings)),
            ),
        )
    }

    private fun wifiName(current: WifiCardSnapshot, content: IslandContent): String {
        val raw = content.value.trim().trim('"')
        val usable = raw.takeUnless { it.isBlank() || it == "<unknown ssid>" || it == "0x" }
        return current.ssid ?: usable ?: context.getString(R.string.accessibility_card_wifi_hidden)
    }

    private fun wifiSignal(current: WifiCardSnapshot, unavailable: String): String {
        val rssi = current.rssiDbm ?: return unavailable
        val label = when (WifiChannel.quality(rssi)) {
            WIFI_EXCELLENT -> R.string.accessibility_card_wifi_excellent
            WIFI_GOOD -> R.string.accessibility_card_wifi_good
            WIFI_FAIR -> R.string.accessibility_card_wifi_fair
            else -> R.string.accessibility_card_wifi_weak
        }
        return "$rssi dBm · ${context.getString(label)}"
    }

    private fun wifiBand(current: WifiCardSnapshot, unavailable: String): String {
        val band = current.frequencyMhz?.let(WifiChannel::band) ?: return unavailable
        return "$band ${context.getString(R.string.accessibility_card_ghz)}"
    }

    private fun wifiSpeed(current: WifiCardSnapshot, unavailable: String): String {
        val speed = current.rxLinkSpeedMbps ?: current.linkSpeedMbps ?: return unavailable
        return "$speed ${context.getString(R.string.accessibility_card_mbps)}"
    }

    private fun openWifiSettings(fullSettings: Boolean) {
        val primary = if (fullSettings) Settings.ACTION_WIFI_SETTINGS
            else Settings.Panel.ACTION_INTERNET_CONNECTIVITY
        val intent = Intent(primary).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            // Some OEM ROMs omit the Internet panel; the full Wi-Fi page is standard.
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    /** VPN app notifications supply only hints; do not claim to know their private server. */
    private fun vpnContent(content: IslandContent): IslandContent {
        val snapshot = VpnCardStore.snapshot()
        val hint = snapshot.notification
        val probe = vpnConfig()
        val provider = hint?.provider ?: context.getString(R.string.accessibility_card_vpn_generic)
        val locked = context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true
        val description = if (locked) null else vpnDescription(hint, provider)
        val status = context.getString(
            if (snapshot.transportConnected) {
                R.string.accessibility_card_vpn_connected
            } else {
                R.string.accessibility_card_vpn_unknown
            },
        )
        return content.copy(
            title = provider,
            subtitle = description ?: status,
            value = "",
            details = vpnDetails(hint, description, status, probe),
            chips = vpnChips(hint, probe),
        )
    }

    private fun vpnDescription(hint: VpnNotificationHint?, provider: String): String? =
        hint?.description?.takeIf(String::isNotBlank)
            ?: hint?.title?.takeIf { it.isNotBlank() && it != provider }

    private fun canProbeVpn(hint: VpnNotificationHint?, probe: VpnCardConfig): Boolean =
        probe.canProbe && hint?.packageName != VpnCardStore.DNSNET

    private fun vpnDetails(
        hint: VpnNotificationHint?,
        description: String?,
        status: String,
        probe: VpnCardConfig,
    ): List<IslandDetail> = buildList {
        add(IslandDetail(context.getString(R.string.accessibility_card_vpn_status), status))
        if (hint?.packageName == VpnCardStore.INCY) {
            add(IslandDetail(
                context.getString(R.string.accessibility_card_vpn_profile),
                description ?: context.getString(R.string.accessibility_card_unavailable),
            ))
        }
        if (canProbeVpn(hint, probe)) {
            add(IslandDetail(
                context.getString(R.string.accessibility_card_vpn_host),
                "${probe.probeHost}:${probe.probePort}",
            ))
            add(IslandDetail(
                context.getString(R.string.accessibility_card_vpn_tcp),
                if (vpnMeasuring) context.getString(R.string.accessibility_card_vpn_measuring)
                else vpnLatency ?: context.getString(R.string.accessibility_card_vpn_not_measured),
            ))
        }
    }

    private fun vpnChips(hint: VpnNotificationHint?, probe: VpnCardConfig): List<IslandChip> = buildList {
        if (hint != null) {
            add(IslandChip(
                IslandChipIds.VPN_OPEN,
                context.getString(R.string.accessibility_card_vpn_open, hint.provider),
            ))
        }
        if (canProbeVpn(hint, probe)) {
            add(IslandChip(
                IslandChipIds.VPN_PROBE,
                context.getString(R.string.accessibility_card_vpn_probe),
            ))
        }
    }

    private fun openVpnProvider() {
        val pkg = VpnCardStore.snapshot().notification?.packageName ?: return
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun probeVpnLatency() {
        val config = vpnConfig().takeIf { it.canProbe } ?: return
        if (vpnMeasuring) return
        vpnMeasuring = true
        vpnLatency = null
        refreshVpnCard()
        probeScope.launch {
            val result = VpnTcpProbe.measure(config)
            vpnMeasuring = false
            vpnLatency = result.fold(
                onSuccess = { "$it ms (TCP)" },
                onFailure = { context.getString(R.string.accessibility_card_vpn_probe_failed) },
            )
            refreshVpnCard()
        }
    }

    private fun refreshVpnCard() {
        val base = lastBase ?: return
        val kind = lastKind ?: return
        if (kind == AlertCatalog.VPN_CONNECTED.kind) onRefresh(decorate(kind, base))
    }

    /** Show the actual sender and message, with buttons backed by real notification PendingIntents. */
    private fun telegramContent(content: IslandContent): IslandContent {
        val note = content.notificationCard ?: return content
        return content.copy(
            subtitle = note.conversationTitle?.takeIf { it != content.title }
                ?: context.getString(R.string.accessibility_card_telegram_source),
            messageBody = note.messageText?.takeIf { it.isNotBlank() },
            chips = buildList {
                if (note.canOpen) add(IslandChip(
                    IslandChipIds.NOTIFICATION_OPEN,
                    context.getString(R.string.accessibility_card_open_chat),
                ))
                if (note.canMarkRead) add(IslandChip(
                    IslandChipIds.NOTIFICATION_READ,
                    context.getString(R.string.accessibility_card_mark_read),
                ))
            },
        )
    }

    private fun handleStoreChip(id: String): Boolean = when {
        id != STORE_CHIP_OPEN && id != STORE_CHIP_INFO -> false
        context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true -> true
        else -> {
            openInstalledApp(context, id, lastBase?.transfer?.installedPackage)
            true
        }
    }

    /** Downloads only offer provider-owned actions; no fake universal pause button. */
    private fun transferContent(content: IslandContent): IslandContent {
        val transfer = content.transfer ?: return content
        val segments = transfer.detail.split(" · ").filter { it.isNotBlank() }.take(TRANSFER_DETAIL_SEGMENTS)
        val labels = listOf(
            R.string.accessibility_card_transfer_source,
            R.string.accessibility_card_transfer_amount,
            R.string.accessibility_card_transfer_speed,
        )
        return content.copy(
            details = segments.mapIndexed { index, value ->
                IslandDetail(context.getString(labels[index]), value)
            },
            chips = buildList {
                val actions = transfer.actions
                if (NotificationCommand.PAUSE in actions) add(IslandChip(
                    IslandChipIds.TRANSFER_PAUSE,
                    context.getString(R.string.accessibility_card_transfer_pause),
                ))
                if (NotificationCommand.RESUME in actions) add(IslandChip(
                    IslandChipIds.TRANSFER_RESUME,
                    context.getString(R.string.accessibility_card_transfer_resume),
                ))
                if (NotificationCommand.CANCEL in actions) add(IslandChip(
                    IslandChipIds.TRANSFER_CANCEL,
                    context.getString(R.string.accessibility_card_transfer_cancel),
                ))
                if (NotificationCommand.OPEN in actions) add(IslandChip(
                    IslandChipIds.TRANSFER_OPEN,
                    context.getString(R.string.accessibility_card_transfer_open),
                ))
            },
        )
    }

    private fun sendNotificationAction(command: NotificationCommand, notificationKey: String?) {
        val ref = notificationKey ?: return
        if (!IslandEventBus.requestNotificationAction(NotificationCommandRequest(ref, command))) {
            Toast.makeText(context, R.string.command_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    /** Ongoing call/navigation/timer controls are drawn only when the provider offers them. */
    private fun ongoingContent(content: IslandContent): IslandContent {
        val actions = content.notificationCard?.availableActions.orEmpty()
        return content.copy(
            // The clock dial owns the large time label; the compact pill keeps
            // the value from the source and derives live text on rendering.
            value = if (content.clock != null) "" else content.value,
            chips =
                ongoingCommands(content)
                    .filter { it in actions }
                    .filter { command ->
                        val clock = content.clock
                        val bothActions = NotificationCommand.PAUSE in actions &&
                            NotificationCommand.RESUME in actions
                        if (clock == null || !bothActions) true
                        else if (clock.running) command != NotificationCommand.RESUME
                        else command != NotificationCommand.PAUSE
                    }
                    .take(if (content.clock != null) MAX_CLOCK_ACTIONS else MAX_ONGOING_ACTIONS)
                    .map { command -> ongoingChip(command).copy(selected = command == NotificationCommand.RESUME) },
        )
    }

    /** Provider-owned commands for the current live kind, in display order. */
    private fun ongoingCommands(content: IslandContent): List<NotificationCommand> =
        when (content.kind?.id) {
            "ongoing_call" ->
                listOf(
                    NotificationCommand.ANSWER, NotificationCommand.DECLINE,
                    NotificationCommand.END_CALL, NotificationCommand.MUTE, NotificationCommand.UNMUTE,
                    NotificationCommand.OPEN,
                )
            "ongoing_timer" ->
                if (content.clock?.mode == OngoingClockMode.STOPWATCH) {
                    listOf(
                        NotificationCommand.PAUSE, NotificationCommand.RESUME,
                        NotificationCommand.LAP, NotificationCommand.RESET,
                        NotificationCommand.STOP, NotificationCommand.CANCEL, NotificationCommand.OPEN,
                    )
                } else {
                    listOf(
                        NotificationCommand.PAUSE, NotificationCommand.RESUME,
                        NotificationCommand.ADD_MINUTE, NotificationCommand.STOP,
                        NotificationCommand.RESET, NotificationCommand.CANCEL, NotificationCommand.OPEN,
                    )
                }
            "ongoing_navigation" ->
                listOf(
                    NotificationCommand.MUTE, NotificationCommand.UNMUTE, NotificationCommand.OPEN,
                )
            else -> listOf(NotificationCommand.OPEN)
        }

    private fun ongoingChip(command: NotificationCommand): IslandChip =
        when (command) {
            NotificationCommand.ANSWER -> IslandChip(
                IslandChipIds.ONGOING_ANSWER, context.getString(R.string.accessibility_card_answer),
            )
            NotificationCommand.DECLINE -> IslandChip(
                IslandChipIds.ONGOING_DECLINE, context.getString(R.string.accessibility_card_decline),
            )
            NotificationCommand.END_CALL -> IslandChip(
                IslandChipIds.ONGOING_END, context.getString(R.string.accessibility_card_end_call),
            )
            NotificationCommand.PAUSE -> IslandChip(
                IslandChipIds.TRANSFER_PAUSE, context.getString(R.string.accessibility_card_transfer_pause),
                icon = IslandGlyph.PAUSE,
            )
            NotificationCommand.RESUME -> IslandChip(
                IslandChipIds.TRANSFER_RESUME, context.getString(R.string.accessibility_card_transfer_resume),
                icon = IslandGlyph.PLAY,
            )
            NotificationCommand.CANCEL -> IslandChip(
                IslandChipIds.TRANSFER_CANCEL, context.getString(R.string.accessibility_card_transfer_cancel),
                icon = IslandGlyph.CANCEL,
            )
            NotificationCommand.STOP -> IslandChip(
                IslandChipIds.ONGOING_STOP, context.getString(R.string.accessibility_card_stop_timer),
                icon = IslandGlyph.STOP,
            )
            NotificationCommand.ADD_MINUTE -> IslandChip(
                IslandChipIds.ONGOING_ADD_MINUTE, context.getString(R.string.accessibility_card_add_minute),
            )
            NotificationCommand.LAP -> IslandChip(
                IslandChipIds.ONGOING_LAP, context.getString(R.string.accessibility_card_lap),
                icon = IslandGlyph.LAP,
            )
            NotificationCommand.RESET -> IslandChip(
                IslandChipIds.ONGOING_RESET, context.getString(R.string.accessibility_card_reset),
                icon = IslandGlyph.RESET,
            )
            NotificationCommand.MUTE -> IslandChip(
                IslandChipIds.ONGOING_MUTE, context.getString(R.string.accessibility_card_mute),
            )
            NotificationCommand.UNMUTE -> IslandChip(
                IslandChipIds.ONGOING_UNMUTE, context.getString(R.string.accessibility_card_unmute),
            )
            else -> IslandChip(
                IslandChipIds.NOTIFICATION_OPEN, context.getString(R.string.accessibility_card_open_app),
            )
        }

    private fun screenshotContent(content: IslandContent): IslandContent =
        content.copy(
            chips =
                listOf(
                    IslandChip(IslandChipIds.SHARE, context.getString(R.string.accessibility_card_share)),
                    IslandChip(IslandChipIds.COPY, context.getString(R.string.accessibility_card_copy)),
                    IslandChip(IslandChipIds.EDIT, context.getString(R.string.accessibility_card_edit)),
                    IslandChip(IslandChipIds.DELETE, context.getString(R.string.accessibility_card_delete)),
                ),
        )

    private fun torchContent(content: IslandContent): IslandContent =
        if (content.active == true) {
            val label = context.getString(R.string.accessibility_card_torch_off)
            content.copy(chips = listOf(IslandChip(IslandChipIds.TORCH, label)))
        } else {
            content
        }

    private fun turnTorchOff() {
        val switchedOff = runCatching {
            val camera = context.getSystemService(CameraManager::class.java) ?: return@runCatching false
            val id = camera.cameraIdList.firstOrNull {
                camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return@runCatching false
            camera.setTorchMode(id, false)
            true
        }.getOrDefault(false)
        if (!switchedOff) {
            Toast.makeText(context, R.string.accessibility_card_torch_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSliderChanged(
        id: String,
        value: Float,
    ) {
        runCatching {
            when (id) {
                IslandSliderIds.VOLUME -> audio.setFraction(AudioManager.STREAM_MUSIC, value)
                IslandSliderIds.RINGER -> audio.setFraction(AudioManager.STREAM_RING, value)
                IslandSliderIds.ALARM -> audio.setFraction(AudioManager.STREAM_ALARM, value)
                IslandSliderIds.NOTIFICATIONS -> audio.setFraction(AudioManager.STREAM_NOTIFICATION, value)
                // Preview on drag; only the committed finger release seeks the player.
                IslandSliderIds.MEDIA_PROGRESS -> Unit
            }
        }.onFailure {
            KapsulaLog.w(TAG, "громкость не изменилась: ${it.javaClass.simpleName}")
        }
    }

    override fun onSliderCommitted(
        id: String,
        value: Float,
    ) {
        if (id == IslandSliderIds.MEDIA_PROGRESS) {
            media.seekToFraction(value)
        } else {
            onSliderChanged(id, value)
            refreshCard()
        }
    }

    override fun onChipTap(id: String, notificationKey: String?) {
        runCatching {
            when {
                handleStoreChip(id) -> Unit
                handleAudioChip(id) -> Unit
                handleScreenshotChip(id) -> Unit
                handleConnectionChip(id) -> Unit
                else -> notificationCommand(id)?.let { sendNotificationAction(it, notificationKey) }
            }
        }.onFailure {
            KapsulaLog.w(TAG, "действие чипа не выполнено: ${it.javaClass.simpleName}")
        }
        refreshCard()
    }

    private fun handleAudioChip(id: String): Boolean = when (id) {
        IslandChipIds.MUTE -> { audio.toggleRinger(AudioManager.RINGER_MODE_SILENT); true }
        IslandChipIds.VIBRATE -> { audio.toggleRinger(AudioManager.RINGER_MODE_VIBRATE); true }
        IslandChipIds.PLAY_PAUSE -> { media.control(MediaControls.Control.PLAY_PAUSE); true }
        IslandChipIds.NEXT -> { media.control(MediaControls.Control.NEXT); true }
        IslandChipIds.PREVIOUS -> { media.control(MediaControls.Control.PREVIOUS); true }
        else -> false
    }

    private fun handleScreenshotChip(id: String): Boolean = when (id) {
        IslandChipIds.SHARE -> { screenshots.share(); true }
        IslandChipIds.COPY -> { screenshots.copy(); true }
        IslandChipIds.EDIT -> { screenshots.edit(); true }
        IslandChipIds.DELETE -> { screenshots.delete(); true }
        IslandChipIds.TORCH -> { turnTorchOff(); true }
        else -> false
    }

    private fun handleConnectionChip(id: String): Boolean = when (id) {
        "battery_settings" -> {
            if (context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked != true) {
                val opened = runCatching {
                    val intent = Intent("android.intent.action.POWER_USAGE_SUMMARY")
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
                if (!opened) runCatching {
                    val intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            true
        }
        IslandChipIds.SYSTEM_TOGGLE_SETTINGS -> {
            val action = when (lastKind) {
                AlertCatalog.NFC_ENABLED.kind, AlertCatalog.NFC_DISABLED.kind -> Settings.ACTION_NFC_SETTINGS
                AlertCatalog.LOCATION_ENABLED.kind, AlertCatalog.LOCATION_DISABLED.kind ->
                    Settings.ACTION_LOCATION_SOURCE_SETTINGS
                else -> Settings.ACTION_DATA_ROAMING_SETTINGS
            }
            runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure {
                    val wireless = Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(wireless)
                }
            true
        }
        IslandChipIds.WIFI_PANEL -> { openWifiSettings(fullSettings = false); true }
        IslandChipIds.WIFI_SETTINGS -> { openWifiSettings(fullSettings = true); true }
        IslandChipIds.VPN_OPEN -> { openVpnProvider(); true }
        IslandChipIds.VPN_PROBE -> { probeVpnLatency(); true }
        else -> false
    }

    private fun notificationCommand(id: String): NotificationCommand? = COMMAND_BY_CHIP[id]

    fun release() {
        probeScope.cancel()
        audio.release()
    }

    private companion object {
        const val TAG = "IslandCard"
        const val MAX_ONGOING_ACTIONS = 3
        const val MAX_CLOCK_ACTIONS = 7
        const val WIFI_EXCELLENT = 4
        const val WIFI_GOOD = 3
        const val WIFI_FAIR = 2
        const val PERCENT_MAX = 100
        const val PERCENT_SIGN = "%"
        const val TRANSFER_DETAIL_SEGMENTS = 3

        /** Chip id -> provider command. A map keeps the routing table flat and exact. */
        val COMMAND_BY_CHIP =
            mapOf(
                IslandChipIds.NOTIFICATION_OPEN to NotificationCommand.OPEN,
                IslandChipIds.TRANSFER_OPEN to NotificationCommand.OPEN,
                IslandChipIds.NOTIFICATION_READ to NotificationCommand.MARK_READ,
                IslandChipIds.TRANSFER_PAUSE to NotificationCommand.PAUSE,
                IslandChipIds.TRANSFER_RESUME to NotificationCommand.RESUME,
                IslandChipIds.TRANSFER_CANCEL to NotificationCommand.CANCEL,
                IslandChipIds.ONGOING_STOP to NotificationCommand.STOP,
                IslandChipIds.ONGOING_ADD_MINUTE to NotificationCommand.ADD_MINUTE,
                IslandChipIds.ONGOING_LAP to NotificationCommand.LAP,
                IslandChipIds.ONGOING_RESET to NotificationCommand.RESET,
                IslandChipIds.ONGOING_ANSWER to NotificationCommand.ANSWER,
                IslandChipIds.ONGOING_DECLINE to NotificationCommand.DECLINE,
                IslandChipIds.ONGOING_END to NotificationCommand.END_CALL,
                IslandChipIds.ONGOING_MUTE to NotificationCommand.MUTE,
                IslandChipIds.ONGOING_UNMUTE to NotificationCommand.UNMUTE,
            )
    }
}

private const val STORE_CHIP_OPEN = "store_open_installed"
private const val STORE_CHIP_INFO = "store_app_info"

/** Карточка завершённой установки: иконка и действия по реальному пакету. */
private fun installedContent(context: Context, content: IslandContent): IslandContent {
    val transfer = content.transfer
    val pkg = transfer?.installedPackage
    val chips = pkg?.let { installedChips(context, it) }
    return if (transfer == null || pkg == null || chips == null) {
        content
    } else {
        content.copy(
            details = listOfNotNull(transfer.storeName?.let {
                IslandDetail(context.getString(R.string.accessibility_card_transfer_source), it)
            }),
            chips = chips,
        )
    }
}

private fun installedChips(context: Context, pkg: String): List<IslandChip> = buildList {
    if (context.packageManager.getLaunchIntentForPackage(pkg) != null) {
        add(IslandChip(STORE_CHIP_OPEN, context.getString(R.string.store_card_open_app)))
    }
    add(IslandChip(STORE_CHIP_INFO, context.getString(R.string.store_card_app_info)))
}

private fun openInstalledApp(context: Context, id: String, pkg: String?) {
    if (pkg == null) return
    val intent = if (id == STORE_CHIP_OPEN) {
        context.packageManager.getLaunchIntentForPackage(pkg)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
    }
    intent?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
