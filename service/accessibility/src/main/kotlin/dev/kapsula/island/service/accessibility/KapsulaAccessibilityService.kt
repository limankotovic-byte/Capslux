package dev.kapsula.island.service.accessibility

import dev.kapsula.island.core.model.PowerProfile
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.AlertResolver
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.PowerManager
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.view.WindowInsets
import android.view.accessibility.AccessibilityEvent
import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.common.event.SymphonyNoticeStore
import android.os.SystemClock
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.data.di.settingsRepository
import dev.kapsula.island.core.render.resolveThemeColors
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.HaloEventKind
import dev.kapsula.island.core.model.HaloTask
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.NotificationCard
import dev.kapsula.island.core.model.IslandSettings
import dev.kapsula.island.core.model.IslandState
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.TransferDirection
import dev.kapsula.island.core.render.IslandRenderStyle
import dev.kapsula.island.core.render.IslandContent
import dev.kapsula.island.core.render.IslandDetail
import dev.kapsula.island.core.render.IslandChip
import dev.kapsula.island.core.render.IslandGlyph
import dev.kapsula.island.service.actions.ActionExecutor
import dev.kapsula.island.service.media.MediaControls
import dev.kapsula.island.service.overlay.IslandCanvasView
import dev.kapsula.island.service.overlay.CutoutBounds
import dev.kapsula.island.service.overlay.CenteredCutoutRefiner
import dev.kapsula.island.service.overlay.GeometryCalibrator
import dev.kapsula.island.service.overlay.OverlayEngine
import dev.kapsula.island.service.overlay.OverlayHost
import dev.kapsula.island.service.reliability.HeartbeatRecorder
import dev.kapsula.island.service.reliability.ReliabilityCenter
import dev.kapsula.island.service.sources.SourceRegistry
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Служба доступности — точка входа оверлея (04 §4.1, 09 Этап 1):
 * слушает изменения окон и события прокрутки/тапов только для
 * пассивного сворачивания карточки, ведёт LRU-трекер окон
 * (только пакеты, без чтения содержимого) и хостит три окна 2032.
 */
// Сервис доступности объективно большой: он объединяет хостинг трёх окон,
// и жизненный цикл оверлея, которые делят общий engine/host.
@Suppress("TooManyFunctions", "LargeClass")
class KapsulaAccessibilityService : AccessibilityService() {

    private var sessionScope: CoroutineScope? = null

    private var tracker: WindowTracker? = null
    private var host: OverlayHost? = null
    private var engine: OverlayEngine? = null
    private var settings: IslandSettings = IslandSettings(enabled = false)
    private var appSettings: KapsulaSettings = KapsulaSettings()
    private var sourceRegistry: SourceRegistry? = null
    private var eventController: IslandEventController? = null
    private var launcherPackages: Set<String> = emptySet()
    private var loaded = false
    private var visibilityAllowed = false
    private var debugControls: IslandDebugControls? = null
    private var searchController: IslandSearchController? = null

    /** Карточка острова: держит приёмник режима звонка, снимаем вместе со службой. */
    private var cardController: IslandCardController? = null
    private var lastPortraitCutout: Triple<Int, Int, CutoutBounds>? = null
    private var lastPortraitCameraCutout: Triple<Int, Int, CutoutBounds>? = null
    private var haloPowerReceiver: BroadcastReceiver? = null
    private var statusBarReportedVisible = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        cleanup()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { sessionScope = it }
        // Типы событий дублируем в рантайме: некоторые ROM (в т.ч. ColorOS) не применяют
        // фильтр из XML при включении службы — без явной установки события не приходят.
        serviceInfo = (serviceInfo ?: AccessibilityServiceInfo()).apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED or
                AccessibilityEvent.TYPE_VIEW_CLICKED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = NOTIFICATION_TIMEOUT_MS
        }

        syncLock()
        val overlayHost = OverlayHost(this).also { host = it }
        overlayHost.attach()
        val overlayEngine = OverlayEngine(overlayHost).also { engine = it }
        overlayHost.canvasView.onViewportChanged = ::refreshGeometry
        tracker = WindowTracker()

        val controls = MediaControls(this)
        val cards = IslandCardController(
            this, controls, vpnConfig = { appSettings.vpnCard }, onRefresh = overlayEngine::refreshContent,
        ).also {
            overlayEngine.cardListener = it
        }
        cardController = cards
        val executor = createExecutor(overlayEngine, controls, scope)

        bindEvents(overlayEngine, scope, cards)
        SourceRegistry(this) { appSettings }.also { registry ->
            sourceRegistry = registry
        }

        refreshGeometry()
        observeSettings(scope)
        observePermissions(scope)
        observeHalo(scope, overlayEngine)
        observeHaloPower()
        collectLauncherPackages(scope)
        debugControls =
            IslandDebugControls(
                context = this,
                engine = overlayEngine,
                onSearch = { searchController?.open() == true },
                onSearchQuery = { query -> searchController?.onQueryChanged(query) },
                onWidgets = { executor.execute(ActionSpec("widgets")) },
            ).also { it.register() }
    }

    private fun bindEvents(
        engine: OverlayEngine,
        scope: CoroutineScope,
        cards: IslandCardController,
    ): IslandEventController =
        IslandEventController(
            engine = engine,
            scope = scope,
            cardController = cards,
            isEnabled = { settings.enabled && visibilityAllowed },
            mediaEnabled = { AlertResolver.resolve(AlertCatalog.MEDIA.kind, appSettings)?.enabled == true },
            haloConfig = { appSettings.halo },
            haloTransfer = ::haloTransferEvent,
            noticeContent = ::symphonyNoticeContent,
        ).also { controller ->
            engine.onHaloTap = { task -> openHalo(task, controller) }
            engine.onHaloHistory = { controller.openNoticeHistory() }
            engine.onSymphonyShade = { engine.collapse(); performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) }
            controller.bind()
            eventController = controller
        }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val windowTracker = tracker ?: return
        val received = event ?: return
        when (received.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
            -> {
                // Пакет читаем только из корневого узла активного окна —
                // содержимое экрана не обходим (04 §5.1).
                val packageName = rootInActiveWindow?.packageName?.toString()
                    ?: received.packageName?.toString()
                windowTracker.onWindowChanged(received.windowId, packageName)
                evaluateVisibility()
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            -> {
                // The underlying app already received its original DOWN and
                // scroll/click before this accessibility event. Collapse the
                // island passively: do not intercept or replay any touch input.
                // Embedded third-party widgets retain their own scroll state.
                val overlay = engine
                if (overlay?.state == IslandState.EXPANDED &&
                    !overlay.isShowingWidget && !overlay.isSearching
                ) {
                    overlay.collapse()
                }
            }
        }
    }

    override fun onInterrupt() {
        // Прерывание службы на поведение оверлея не влияет.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    /**
     * Исполнитель действий и всё, что он умеет сверх простых переключателей:
     * Quick Dock и поиск.
     */
    private fun createExecutor(
        overlayEngine: OverlayEngine,
        controls: MediaControls,
        scope: CoroutineScope,
    ): ActionExecutor {
        val executor =
            ActionExecutor(
                service = this,
                media = controls,
                island =
                    object : ActionExecutor.IslandActions {
                        override fun expand(): Boolean = overlayEngine.expand()

                        override fun collapse(): Boolean = overlayEngine.collapse()

                        override fun swapCompanion(): Boolean = overlayEngine.swapCompanion()
                    },
            )
        overlayEngine.actionHandler = { action ->
            if (action.id == "quick_dock") {
                val slots = appSettings.behavior.slots().filterNotNull()
                if (slots.isEmpty() || getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true) {
                    false
                } else {
                    val view = QuickDockPanel.create(this, slots, overlayEngine.quickDockStyle) { selected ->
                        overlayEngine.collapse()
                        if (getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true) {
                            executor.execute(selected)
                        }
                    }
                    overlayEngine.beginQuickDock(view)
                }
            } else executor.execute(action)
        }

        // Поиск на острове (05 §4.1, P-6, F-16): приложения и системные экраны.
        // Запуск идёт тем же исполнителем, поэтому поведение совпадает с жестом «Открыть приложение».
        val search =
            IslandSearchController(
                context = this,
                engine = overlayEngine,
                scope = scope,
                launchPackage = { packageName ->
                    executor.execute(ActionSpec("open_app", mapOf("package" to packageName)))
                },
            )
        executor.search = search::open
        searchController = search

        return executor
    }

    private fun observePermissions(scope: CoroutineScope) {
        scope.launch {
            IslandEventBus.permissionChanges.collect {
                if (!loaded) return@collect
                sourceRegistry?.sync(appSettings)
                evaluateVisibility()
            }
        }
    }

    private fun observeSettings(scope: CoroutineScope) {
        val repository = applicationContext.settingsRepository
        val reliability = ReliabilityCenter(applicationContext)
        scope.launch {
            var heartbeatJob: Job? = null
            repository.settings.collect { value ->
                loaded = true
                val previous = appSettings
                appSettings = value
                sourceRegistry?.sync(value)
                settings = value.island
                engine?.updateGestures(
                    value.gestures, value.island.requireUnlockForGestures, value.behavior.musicSwipes,
                )
                engine?.updateAnimation(value.animation)
                engine?.updateCompanion(value.companion)
                val styleChanged = previous.style != value.style || previous.font != value.font
                val sceneChanged = previous.theme != value.theme || previous.halo != value.halo
                if (previous.island != value.island || styleChanged || sceneChanged) refreshGeometry()
                evaluateVisibility()
                eventController?.refreshTransfers()
                if (!settings.enabled) {
                    heartbeatJob?.cancel()
                    heartbeatJob = null
                } else if (heartbeatJob?.isActive != true) {
                    heartbeatJob = launch { HeartbeatRecorder.recordUntilCancelled() }
                    reliability.islandConnected()
                }
            }
        }
    }

    /**
     * Хранилище задач Halo меняется вне острова (уведомления, классификатор): без этого
     * кадровый цикл не знал бы, что кольцо нужно начать или перерисовать (ТЗ §2.1).
     */
    private fun observeHalo(
        scope: CoroutineScope,
        overlayEngine: OverlayEngine,
    ) {
        scope.launch {
            HaloEventStore.snapshot.collect { overlayEngine.refreshHalo() }
        }
        scope.launch {
            HaloEventStore.completion.collect { overlayEngine.refreshHalo() }
        }
        scope.launch {
            HaloEventStore.flow.collect { overlayEngine.refreshHalo() }
        }
    }

    private fun symphonyNoticeContent(history: Boolean): IslandContent? {
        if (getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true) return null
        val now = SystemClock.elapsedRealtime()
        val snapshot = SymphonyNoticeStore.state.value
        val groups = SymphonyNoticeStore.groups(snapshot, now, history)
            .filter { appSettings.halo.allows(it.packageName, HaloEventKind.MESSAGE) }
        val total = groups.sumOf { it.count }
        val details = groups.take(MAX_NOTICE_APPS).map { group ->
            val label = runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(group.packageName, 0)).toString()
            }.getOrDefault(group.packageName)
            IslandDetail(label, group.count.toString())
        } + if (groups.size > MAX_NOTICE_APPS) {
            val more = groups.size - MAX_NOTICE_APPS
            listOf(IslandDetail(getString(R.string.symphony_more_apps), more.toString()))
        } else {
            emptyList()
        }
        val single = if (!history && total == 1) snapshot.active.singleOrNull { entry ->
            groups.any { it.packageName == entry.packageName }
        }?.takeIf { it.canOpen } else null
        return IslandContent(
            notificationCard = single?.let { NotificationCard(it.key, canOpen = true) },
            title = getString(if (history) R.string.symphony_history else R.string.symphony_notifications),
            value = getString(R.string.symphony_count, total),
            glyph = IslandGlyph.MESSAGE,
            kind = if (history) SymphonyNoticeStore.HISTORY_KIND else SymphonyNoticeStore.GROUP_KIND,
            details = details,
            messageBody = snapshot.active.lastOrNull { entry ->
                entry.preview != null && groups.any { it.packageName == entry.packageName } &&
                    (!history || now - entry.at < SymphonyNoticeStore.HISTORY_MS)
            }?.preview,
            chips = listOf(IslandChip("symphony_shade", getString(R.string.symphony_open_shade))),
        )
    }

    private fun openHalo(task: HaloTask, controller: IslandEventController) {
        when (task.kind) {
            HaloEventKind.MEDIA -> HaloEventStore.flow.value.music?.takeIf { it.key == task.id }
                ?.let { controller.openHaloEvent(it.islandEvent) }
            HaloEventKind.BATTERY -> HaloEventStore.flow.value.energy?.takeIf { it.plugged }?.let { battery ->
                val title = when {
                    battery.full -> R.string.halo_energy_full
                    battery.charging -> R.string.halo_energy_charging
                    else -> R.string.halo_energy_paused
                }
                controller.openHaloEvent(
                    IslandEvent(
                        AlertCatalog.CHARGING_STARTED.kind,
                        getString(title),
                        value = battery.progress?.let(::haloPercentLabel).orEmpty(),
                        progress = battery.progress,
                    ),
                )
            }
            HaloEventKind.MESSAGE -> controller.openNoticeHistory(history = false)
            else -> controller.openHaloTransfer(task)
        }
    }

    private fun collectLauncherPackages(scope: CoroutineScope) {
        scope.launch(Dispatchers.Default) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val packages = packageManager
                .queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
            withContext(Dispatchers.Main) { launcherPackages = packages }
        }
    }

    private fun visibilityReason(hide: Boolean, locked: Boolean): String = when {
        !settings.enabled -> "disabled"
        locked -> "locked"
        hide -> "policy"
        else -> "ready"
    }

    private fun syncLock(): Boolean {
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true ||
            getSystemService(PowerManager::class.java)?.isInteractive == false
        if (IslandEventBus.locked.value != locked) {
            IslandEventBus.locked.value = locked
            if (locked) {
                eventController?.hidePrivateNotices()
                SymphonyNoticeStore.clearPreviews()
            }
            sourceRegistry?.sync(appSettings)
        }
        return locked
    }

    private fun evaluateVisibility() {
        val overlayEngine = engine?.takeIf { loaded } ?: return
        val foreground = tracker?.foregroundPackage()
        val locked = syncLock()
        // Поиск не скрываем при появлении клавиатуры, но общий переключатель важнее.
        val hide = if (!settings.enabled) {
            true
        } else if (!overlayEngine.isSearching) {
            VisibilityPolicy.shouldHide(
                settings = settings,
                isLauncherForeground = foreground in launcherPackages,
                isKeyguardLocked = locked,
                foregroundPackage = foreground,
            )
        } else {
            false
        }
        if (hide && visibilityAllowed) {
            eventController?.reset()
        }
        IslandEventBus.visibility = visibilityReason(hide, locked)
        visibilityAllowed = !hide
        updateHaloVisibility()
        if (!hide) {
            eventController?.restoreActive()
        }
    }

    private fun updateHaloVisibility() {
        val overlayEngine = engine ?: return
        val power = getSystemService(PowerManager::class.java)
        val displayInsets = getSystemService(WindowManager::class.java)?.currentWindowMetrics?.windowInsets
        val statusBarVisible = displayInsets?.isVisible(WindowInsets.Type.statusBars())
        if (statusBarVisible == true) statusBarReportedVisible = true
        // Insets окна ACCESSIBILITY_OVERLAY на ColorOS показывают скрытый статусбар даже на рабочем столе.
        // Не объявляем полноэкранный режим по источнику, который никогда не видел сам статусбар.
        val fullscreen = statusBarReportedVisible && statusBarVisible == false
        overlayEngine.setPowerSave(
            power?.isPowerSaveMode == true || appSettings.halo.profile == PowerProfile.SAVER,
        )
        val allowed = settings.enabled && visibilityAllowed && !IslandEventBus.locked.value
        overlayEngine.setHaloVisibility(allowed = allowed, fullscreen = fullscreen)
        overlayEngine.setCameraTouchAllowed(
            allowed && !fullscreen && appSettings.behavior.cameraTouch &&
                getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true,
        )
    }

    private fun observeHaloPower() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    IslandEventBus.locked.value = true
                    sourceRegistry?.sync(appSettings)
                    eventController?.hidePrivateNotices()
                    SymphonyNoticeStore.clearPreviews()
                }
                evaluateVisibility()
            }
        }
        registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            },
            Context.RECEIVER_NOT_EXPORTED,
        )
        haloPowerReceiver = receiver
    }

    private fun haloTransferEvent(task: HaloTask): IslandEvent {
        val defaultDirection = if (task.kind == HaloEventKind.DOWNLOAD) TransferDirection.DOWN else TransferDirection.UP
        val direction = task.direction ?: defaultDirection
        val title = when (direction) {
            TransferDirection.DOWN -> R.string.halo_card_download
            TransferDirection.UP, TransferDirection.BLUETOOTH -> R.string.halo_card_transfer
        }
        return IslandEvent(
            kind = FileTransfer.KIND,
            title = getString(title),
            subtitle = task.title,
            value = task.progress?.let(::haloPercentLabel).orEmpty(),
            progress = task.progress,
            transfer = FileTransfer(direction, task.sourcePackage, task.id),
        )
    }

    private fun haloPercentLabel(progress: Float): String {
        val percent = if (progress >= 1f) {
            PERCENT_MAX
        } else {
            (progress * PERCENT_MAX).roundToInt().coerceAtMost(PERCENT_MAX - 1)
        }
        return getString(R.string.halo_card_percent, percent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // A 180° rotation keeps the same width and height, so onSizeChanged alone
        // is not sufficient to relocate the physical cutout.
        val canvas = host?.canvasView ?: return
        canvas.post { refreshGeometry() }
        canvas.requestApplyInsets()
    }

    // 
    @Suppress("ReturnCount")
    private fun refreshGeometry() {
        val overlayEngine = engine
        val canvasView = host?.canvasView ?: return
        val windowManager = getSystemService(WindowManager::class.java)
        if (overlayEngine == null || windowManager == null) return
        val preset = appSettings.theme.resolvedPreset()
        val colors = resolveThemeColors(this, preset)
        val (collapsed, expanded) = IslandRenderStyle.pairFromSettings(
            appSettings.style, appSettings.font, colors, appSettings.theme.sceneMotion,
        )
        overlayEngine.updateRenderStyle(collapsed, expanded)
        overlayEngine.updateHalo(
            appSettings.halo, colors?.primary?.toInt() ?: appSettings.theme.resolvedPalette().accent.toInt(),
            coralTide = preset == dev.kapsula.island.core.model.ThemePreset.CORAL_TIDE,
            themeSecondary = colors?.secondary?.toInt(),
            themeSpectrum = colors?.rimColors.orEmpty().map { it.toInt() },
        )
        val metrics = windowManager.maximumWindowMetrics
        val bounds = metrics.bounds
        // При повороте размеры из контекста AccessibilityService могут быть от старой ориентации.
        val width = canvasView.width.takeIf { it > 0 } ?: bounds.width()
        val height = canvasView.height.takeIf { it > 0 } ?: bounds.height()
        val rotation = canvasView.display?.rotation ?: windowManager.defaultDisplay.rotation
        val landscapeRotation = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
        if ((width > height) != landscapeRotation && width != height) return
        val cutout = resolveCutout(canvasView, metrics, width, height, rotation)

        val geometry = GeometryCalibrator.calibrate(
            screenWidthPx = width,
            screenHeightPx = height,
            densityPxPerDp = canvasView.resources.displayMetrics.density,
            cutout = cutout,
            settings = settings,
            rotation = rotation,
        )
        overlayEngine.updateGeometry(geometry)
        updateHaloVisibility()
        eventController?.restoreActive()
    }

    /**
     * Вырез камеры: живые insets сверяются с кэшем портрета. Совпавший результат
     * запоминаем — он пригодится после следующего поворота.
     */
    private fun resolveCutout(
        canvasView: IslandCanvasView,
        metrics: android.view.WindowMetrics,
        width: Int,
        height: Int,
        rotation: Int,
    ): CutoutBounds? {
        val bounds = metrics.bounds
        val metricsInsets = metrics.windowInsets.takeIf { width == bounds.width() && height == bounds.height() }
        val sources = listOf(metricsInsets, canvasView.rootWindowInsets, canvasView.appliedInsets)
        val observed = observeCutouts(sources, width, height)
        val cached = rotatedCachedCutout(width, height, rotation)
        val direct = preferredCutout(observed, width, height, rotation)
        val consistent = direct?.takeIf { matchesCache(it, cached) }
        val raw = consistent ?: cached ?: return null
        val remember = rotation == Surface.ROTATION_0 && height > width && consistent != null
        if (remember) {
            lastPortraitCutout = Triple(width, height, raw)
        }
        return if (settings.waterdrop) raw else refineCameraCutout(
            raw, observed, sources, width, height, rotation, consistent != null, remember,
        )
    }

    private fun refineCameraCutout(
        raw: CutoutBounds,
        observed: List<CutoutBounds>,
        sources: List<WindowInsets?>,
        width: Int,
        height: Int,
        rotation: Int,
        hasLiveCutout: Boolean,
        remember: Boolean,
    ): CutoutBounds {
        val refined = CenteredCutoutRefiner.refine(
            raw, width, height, rotation,
            candidates = observed.filter { matchesCache(it, raw) },
            contours = if (hasLiveCutout) cutoutContours(sources, raw) else emptyList(),
        )
        val prior = rotatedCachedCutout(width, height, rotation, lastPortraitCameraCutout)
        // A missing live contour after rotation must not lose a more accurate portrait estimate.
        val result = if (!hasLiveCutout && prior != null && matchesCache(raw, prior)) prior else refined
        if (remember) {
            lastPortraitCameraCutout = Triple(width, height, result)
        }
        return result
    }

    /** A path can contain multiple screen edges. Intersect it with the selected cutout only. */
    private fun cutoutContours(sources: List<WindowInsets?>, raw: CutoutBounds): List<CutoutBounds> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return emptyList()
        val clip = Path().apply {
            addRect(raw.left.toFloat(), raw.top.toFloat(), raw.right.toFloat(), raw.bottom.toFloat(), Path.Direction.CW)
        }
        return sources.mapNotNull { insets ->
            val path = insets?.displayCutout?.cutoutPath ?: return@mapNotNull null
            val clipped = Path()
            if (!clipped.op(path, clip, Path.Op.INTERSECT) || clipped.isEmpty) return@mapNotNull null
            val bounds = RectF()
            clipped.computeBounds(bounds, true)
            if (bounds.isEmpty) return@mapNotNull null
            CutoutBounds(
                bounds.left.roundToInt(), bounds.top.roundToInt(),
                bounds.right.roundToInt(), bounds.bottom.roundToInt(),
            )
        }
    }

    /**
     * Устаревшие insets могут описывать противоположный угол даже при совпадении
     * размеров. Перед принятием сверяем физический вырез с кэшем портрета.
     */
    private fun matchesCache(rect: CutoutBounds, cached: CutoutBounds?): Boolean {
        if (cached == null) return true
        val dx = kotlin.math.abs(rect.centerX - cached.centerX)
        val dy = kotlin.math.abs(rect.centerY - cached.centerY)
        return dx <= maxOf(rect.width, cached.width) && dy <= maxOf(rect.height, cached.height)
    }

    /**
     * Only use cutouts inside the actual overlay viewport. Insets from the
     * previous orientation may briefly coexist with a newly rotated canvas.
     */
    private fun observeCutouts(insets: List<WindowInsets?>, width: Int, height: Int): List<CutoutBounds> =
        insets.asSequence()
            .flatMap { it?.displayCutout?.boundingRects.orEmpty().asSequence() }
            .filter { rect ->
                !rect.isEmpty && rect.left >= 0 && rect.top >= 0 &&
                    rect.right <= width && rect.bottom <= height &&
                    rect.width() <= width / 2 && rect.height() <= height / 2
            }
            .map { CutoutBounds(it.left, it.top, it.right, it.bottom) }
            .toList()

    private fun preferredCutout(
        cutouts: List<CutoutBounds>,
        width: Int,
        height: Int,
        rotation: Int,
    ): CutoutBounds? = cutouts.firstOrNull { rect ->
        when {
            rotation == Surface.ROTATION_90 -> rect.left == 0 || rect.centerX < width / EDGE_FRACTION
            rotation == Surface.ROTATION_270 ->
                rect.right == width || rect.centerX > width * (EDGE_FRACTION - 1) / EDGE_FRACTION
            rotation == Surface.ROTATION_180 ->
                rect.bottom == height || rect.centerY > height * (EDGE_FRACTION - 1) / EDGE_FRACTION
            else -> rect.top == 0 || rect.centerY < height / EDGE_FRACTION
        }
    }

    private fun rotatedCachedCutout(
        width: Int,
        height: Int,
        rotation: Int,
        cache: Triple<Int, Int, CutoutBounds>? = lastPortraitCutout,
    ): CutoutBounds? {
        val portrait = cache ?: return null
        val (portraitWidth, portraitHeight, cutout) = portrait
        val matches = if (width > height) {
            portraitWidth == height && portraitHeight == width
        } else {
            portraitWidth == width && portraitHeight == height
        }
        return if (matches) {
            GeometryCalibrator.rotatePortraitCutout(cutout, portraitWidth, portraitHeight, rotation)
        } else {
            null
        }
    }

    private fun cleanup() {
        haloPowerReceiver?.let(::unregisterReceiver)
        haloPowerReceiver = null
        statusBarReportedVisible = false
        lastPortraitCutout = null
        lastPortraitCameraCutout = null
        sessionScope?.cancel()
        sessionScope = null
        settings = IslandSettings(enabled = false)
        visibilityAllowed = false
        loaded = false
        appSettings = KapsulaSettings()
        IslandEventBus.locked.value = false
        IslandEventBus.visibility = "offline"
        sourceRegistry?.stop()
        sourceRegistry = null
        eventController = null
        engine?.cardListener = null
        engine?.searchListener = null
        cardController?.release()
        cardController = null
        searchController = null
        debugControls?.unregister()
        debugControls = null
        engine?.hide()
        engine = null
        host?.detach()
        host = null
        tracker = null
    }

    private companion object {
        const val PERCENT_MAX = 100
        const val NOTIFICATION_TIMEOUT_MS = 100L
        const val MAX_NOTICE_APPS = 5
        const val TAG = "KapsulaIsland"
    }
}

private const val EDGE_FRACTION = 5
