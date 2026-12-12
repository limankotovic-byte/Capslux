package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.HaloNoticeCache
import dev.kapsula.island.core.model.PowerProfile
import android.animation.ValueAnimator
import dev.kapsula.island.core.common.log.DiagnosticEvent
import dev.kapsula.island.core.common.log.CameraDiagnosticGeometry
import dev.kapsula.island.core.common.log.SafeCameraDiagnostics
import dev.kapsula.island.core.common.log.SafeDiagnostics
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import dev.kapsula.island.core.common.event.HaloCompletion
import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AnimationConfig
import dev.kapsula.island.core.model.CardMotionProfile
import dev.kapsula.island.core.model.CompanionConfig
import dev.kapsula.island.core.model.CompanionMotion
import dev.kapsula.island.core.model.CompanionSeparation
import dev.kapsula.island.core.model.ExpandDirection
import dev.kapsula.island.core.model.GestureBinding
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.configuredGestureAction
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloColorMotion
import dev.kapsula.island.core.model.HaloEffect
import dev.kapsula.island.core.model.HaloEffectKind
import dev.kapsula.island.core.model.HaloEventKind
import dev.kapsula.island.core.model.HaloFlowFocus
import dev.kapsula.island.core.model.HaloFlowPolicy
import dev.kapsula.island.core.model.HaloFusionEffect
import dev.kapsula.island.core.model.HaloFusionMath
import dev.kapsula.island.core.model.HaloFusionTransition
import dev.kapsula.island.core.model.HaloMorphStyle
import dev.kapsula.island.core.model.HaloMusicMode
import dev.kapsula.island.core.model.HaloOrbitHandoff
import dev.kapsula.island.core.model.HaloCoordinatedTransition
import dev.kapsula.island.core.model.HaloLiquidMorph
import dev.kapsula.island.core.model.HaloOwnerPriority
import dev.kapsula.island.core.model.HaloSecondaryNotices
import dev.kapsula.island.core.model.HaloSecondaryReminder
import dev.kapsula.island.core.model.HaloSceneOwner
import dev.kapsula.island.core.model.HaloScenePolicy
import dev.kapsula.island.core.model.HaloPresentationPhase
import dev.kapsula.island.core.model.HaloRingState
import dev.kapsula.island.core.model.HaloStatus
import dev.kapsula.island.core.model.HaloTask
import dev.kapsula.island.core.model.HaloTimeline
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.model.IslandState
import dev.kapsula.island.core.model.MotionStyle
import dev.kapsula.island.core.model.MotionTokens
import dev.kapsula.island.core.model.MusicHaloApps
import dev.kapsula.island.core.model.OngoingClock
import dev.kapsula.island.core.model.OngoingClockMode
import dev.kapsula.island.core.model.fadeMillis
import dev.kapsula.island.core.render.CompanionTransition
import dev.kapsula.island.core.render.HaloMorphPainter
import dev.kapsula.island.core.render.HaloPainter
import dev.kapsula.island.core.render.HaloOrbitClip
import dev.kapsula.island.core.render.HaloLiquidMorphPainter
import dev.kapsula.island.core.render.HaloTransitionPainter
import dev.kapsula.island.core.render.HaloRing
import dev.kapsula.island.core.render.withShellPalette
import dev.kapsula.island.core.render.WaterdropHaloPainter
import dev.kapsula.island.core.render.HaloRingStyle
import dev.kapsula.island.core.render.HaloSpectrumPainter
import dev.kapsula.island.core.render.HaloVisual
import dev.kapsula.island.core.render.IslandCardLayout
import dev.kapsula.island.core.render.IslandChipIds
import dev.kapsula.island.core.render.IslandContent
import dev.kapsula.island.core.render.IslandRenderStyle
import dev.kapsula.island.core.render.IslandRenderer
import dev.kapsula.island.core.render.IslandSliderIds
import dev.kapsula.island.core.render.IslandTokens
import dev.kapsula.island.core.render.MediaProgressClock
import dev.kapsula.island.core.render.SearchContent
import dev.kapsula.island.core.render.SearchHit
import dev.kapsula.island.core.render.SliderZone
import kotlin.math.roundToInt

/** Coordinates overlay windows and transitions on the main thread after [OverlayHost.attach]. */
@Suppress("TooManyFunctions", "LargeClass") // Единая точка координации окон и владения оверлеем.
class OverlayEngine(
    private val host: OverlayHost,
) : OverlayHost.Listener {

    interface CardListener {
        fun onSliderChanged(
            id: String,
            value: Float,
        ) = Unit

        fun onSliderCommitted(
            id: String,
            value: Float,
        ) = Unit

        fun onChipTap(id: String) = Unit
        fun onChipTap(id: String, notificationKey: String?) = onChipTap(id)

        fun onExpandMore() = Unit
    }

    /**
     * Поиск на раскрытой карточке (05 §4.1, P-6, F-16): служба подставляет совпадения
     * и запускает выбранное. Сам движок ничего не знает о пакетах и настройках.
     */
    interface SearchListener {
        fun onQueryChanged(query: String)

        fun onSubmit()

        fun onPick(id: String)
    }

    private val renderer = IslandRenderer(host.canvasView.context.assets)
    private val haloPainter = HaloPainter()
    private val haloMorphPainter = HaloMorphPainter()
    private val haloSpectrumPainter = HaloSpectrumPainter()
    private val haloOrbitClip = HaloOrbitClip()
    private val haloLiquidPainter = HaloLiquidMorphPainter()
    private val haloTransitionPainter = HaloTransitionPainter()
    private val waterdropHaloPainter = WaterdropHaloPainter()
    private var morphSeed: HaloVisual? = null
    private val haloBridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val animator = AnimatorEngine(host.canvasView)
    private val motion = IslandMotion()
    private val pillReveal = PillReveal()
    private val companionReveal = PillReveal()
    private val companionExchange = CompanionExchangeMotion()

    private var geometry: IslandGeometry? = null
    private var content: IslandContent = DEFAULT_CONTENT
    private var collapsedStyle: IslandRenderStyle = IslandRenderStyle.Default
    private var expandedStyle: IslandRenderStyle = IslandRenderStyle.Default
    private var cardLayout: IslandCardLayout? = null
    private val cardResize = CardResizeTransition()
    private var companionConfig: CompanionConfig = CompanionConfig()
    private var companionContent: IslandContent? = null
    private var companionQueued = false
    private var companionZone: RectF? = null
    private var haloZone: RectF? = null
    private var capsuleZone: RectF? = null
    private val cardTouch = CardTouchController(
        context = host.canvasView.context,
        applySlider = ::applySlider,
        bodyActionAt = ::bodyActionAt,
        onChipPressed = ::onChipPressed,
        onBodyPressed = ::onBodyPressed,
        onSearchPick = { searchListener?.onPick(it) },
    )
    private val gestureBindings = CapsuleGestureBindings()
    private var widgetView: View? = null
    private var returnToIdleAfterDock = false
    private var widgetBaseContent: IslandContent? = null
    private var searching = false
    private var searchBaseContent: IslandContent? = null
    private var animation: AnimationConfig = AnimationConfig()
    private var haloConfig: HaloConfig = HaloConfig()
    private val labelSwap = LabelSwapMotion()
    private var haloPowerSave = false
    private var haloAllowed = false
    private var haloFullscreen = false
    private var haloThemeAccent = HaloEffect.DEFAULT_PRIMARY_COLOR.toInt()
    private var haloCoralTide = false
    private var haloThemeSecondary: Int? = null
    private var haloThemeSpectrum: List<Int> = emptyList()
    private var haloTask: HaloTask? = null
    private var haloShownAtMs = 0L
    private var selectedTransfer: Pair<String, Long>? = null
    private var selectedTransferAt = 0L
    private var ownerWakeAt = Long.MAX_VALUE
    private var sceneOwner = HaloSceneOwner.NONE
    private var presentedHaloTask: HaloTask? = null
    private var haloCompletion: HaloCompletion? = null
    private var haloFrame = HaloRingState.Hidden
    private var haloVisual: HaloVisual? = null
    private val haloFusion = HaloFusionRuntime()
    private var activityColors = emptyList<Int>()
    private var secondaryReminder: HaloSecondaryReminder? = null
    private val noticeCache = HaloNoticeCache()
    private var noticeDots = emptyList<Int>()
    private var activityRefreshAt = 0L
    private var flowFocus: HaloFlowFocus? = null
    private var flowExit: HaloFlowFocus? = null
    private val haloWake = Runnable { refreshHalo() }
    // A real provider clock needs one redraw per second, never a permanent 60fps animator.
    private val clockTick = object : Runnable {
        override fun run() {
            if (needsClockTicks()) {
                host.requestRender()
                host.canvasView.postDelayed(this, CLOCK_TICK_MS)
            }
        }
    }
    private val compactContent: IslandContent
        get() = searchBaseContent ?: widgetBaseContent ?: content

    /** Действие жеста, назначенное пользователем (04 §4.3); возвращает true, если выполнено. */
    var actionHandler: ((ActionSpec) -> Boolean)? = null

    var cardListener: CardListener? = null

    var searchListener: SearchListener? = null

    var state: IslandState = IslandState.HIDDEN
        private set

    /** Идёт поиск: события не подменяют карточку, а политика видимости её не прячет. */
    val isSearching: Boolean get() = searching

    /** Карточка отдана виджету (05 §4.1, P-4): канва рисует поверхность, окно виджета — поверх. */
    val isShowingWidget: Boolean get() = widgetView != null

    /** Уведомление о завершении анимации: в каком состоянии остров успокоился. */
    var onSettled: ((IslandState) -> Unit)? = null
    var onCompanionPromoted: ((IslandContent) -> IslandContent)? = null
    /** Тап по кольцу Halo вокруг объектива: вернуть карточку передачи и раскрыть её. */
    var onHaloTap: ((HaloTask) -> Unit)? = null
    var onHaloHistory: (() -> Unit)? = null
    var onSymphonyShade: (() -> Unit)? = null

    init {
        host.drawBlock = { canvas -> render(canvas) }
        host.listener = this
    }

    fun updateGeometry(value: IslandGeometry?) {
        if (geometry == value) return
        SafeCameraDiagnostics.update(
            value?.let {
                CameraDiagnosticGeometry(
                    it.screenWidthPx, it.screenHeightPx,
                    it.capsuleLeft, it.capsuleTop, it.capsuleWidth, it.capsuleHeight,
                    it.cameraCenterX, it.cameraCenterY, it.cameraDiameterPx,
                    it.hasCameraAnchor, it.waterdrop,
                )
            },
        )
        host.clearSystemBlur()
        cardResize.clear()
        geometry = value
        host.cancelCapsuleGestures()
        cameraTouchZone = null
        // No old-orientation Halo path or hit zone may survive a geometry change.
        haloVisual = null
        morphSeed = null
        haloZone = null
        refreshCardLayout()
        syncBlocker()
        syncWidgetWindow()
        refreshHalo()
        updateIdleVisibility()
        host.requestRender()
    }

    /** Оформление из настроек «Форма»/«Шрифт» (02 §4.2–4.3) для обоих состояний. */
    fun updateRenderStyle(
        collapsed: IslandRenderStyle,
        expanded: IslandRenderStyle,
    ) {
        if (collapsedStyle.material != collapsed.material) host.clearSystemBlur()
        host.cancelDecorativeRender()
        collapsedStyle = collapsed
        expandedStyle = expanded
        syncBlocker()
        host.requestRender()
    }

    /** Кольцо вокруг камеры (Camera Halo): включение, палитра, эффекты, тайминг пилюли. */
    fun updateHalo(
        config: HaloConfig,
        themeAccent: Int,
        coralTide: Boolean = false,
        themeSecondary: Int? = null,
        themeSpectrum: List<Int> = emptyList(),
    ){
        val unchanged = haloConfig == config && haloThemeAccent == themeAccent &&
            haloCoralTide == coralTide && haloThemeSecondary == themeSecondary &&
            haloThemeSpectrum == themeSpectrum
        if (unchanged) return
        haloConfig = config
        morphSeed = null
        activityRefreshAt = 0L
        haloThemeAccent = themeAccent
        haloCoralTide = coralTide
        haloThemeSecondary = themeSecondary
        haloThemeSpectrum = themeSpectrum
        haloZone = null
        refreshHalo()
    }

    fun setHaloVisibility(allowed: Boolean, fullscreen: Boolean) {
        if (haloAllowed == allowed && haloFullscreen == fullscreen) return
        haloAllowed = allowed
        haloFullscreen = fullscreen
        refreshHalo()
    }

    /** Режим энергосбережения: волна не бежит, дуга статична, чтобы не будить экран зря. */
    fun setPowerSave(enabled: Boolean) {
        if (haloPowerSave == enabled) return
        haloPowerSave = enabled
        if (enabled) {
            SafeDiagnostics.record(DiagnosticEvent.POWER_SAVER_ENTERED)
            host.clearSystemBlur()
        }
        refreshHalo()
        if (!enabled && (barsAnimating() || chargeAnimating())) animator.start(::onFrame)
        host.requestRender()
    }

    /** Вторая капсула из настроек (02 §4.4): включение, сторона, зазор, форма, кольцо. */
    fun updateCompanion(config: CompanionConfig) {
        companionConfig = config
        if (!config.enabled) {
            companionContent = null
            companionQueued = false
            companionReveal.clear()
            clearCompanionExchange()
        }
        syncBlocker()
        host.requestRender()
    }

    /**
     * Показать второе событие во второй капсуле (04 §2: «маленький круг рядом с островом»).
     * @return false — вторая капсула выключена или остров ещё не показан.
     */
    fun showCompanion(content: IslandContent): Boolean {
        if (!companionConfig.enabled || state == IslandState.HIDDEN) return false
        val previous = companionContent
        if (previous == null) companionReveal.clear()
        val changedEvent = previous != null && (previous.kind != content.kind ||
            previous.title != content.title || previous.glyph != content.glyph)
        companionContent = content
        syncClockTicks()
        val compactReady = CompanionVisibilityGate.isReady(
            state, motion.progress, motion.isAnimating, pillReveal.isAnimating,
        )
        if (!compactReady) {
            // Previously the drop animation ran invisibly while the main pill
            // expanded. Queue a FULL timeline until there is room to draw it.
            companionQueued = true
            companionReveal.clear()
            clearCompanionExchange()
        } else {
            if (changedEvent && companionReveal.targetVisible && !companionReveal.isAnimating) {
                beginCompanionExchange(previousMain = null, previousCompanion = previous)
            }
            startCompanionReveal(SystemClock.uptimeMillis())
        }
        syncBlocker()
        animator.start(::onFrame)
        host.requestRender()
        return true
    }

    private fun startCompanionReveal(nowMs: Long) {
        companionReveal.move(
            visible = true,
            now = nowMs,
            speedPercent = animation.speedPercent,
            durationMs = CompanionMotion.durationMs(
                companionConfig.separation, animation.speedPercent, appearing = true,
            ),
            linear = true,
        )
        syncClockTicks()
    }

    private fun startQueuedCompanion(nowMs: Long) {
        val queued = companionQueued && companionContent != null
        val allowed = companionConfig.enabled
        if (!queued || !allowed) return
        if (!CompanionVisibilityGate.isReady(
                state, motion.progress, motion.isAnimating, pillReveal.isAnimating,
            )
        ) return
        companionQueued = false
        startCompanionReveal(nowMs)
        syncBlocker()
    }

    /** Снять второе событие (оно закончилось), не трогая основную капсулу. */
    fun clearCompanion() {
        if (companionContent == null) return
        companionQueued = false
        syncClockTicks()
        clearCompanionExchange()
        companionReveal.move(
            visible = false,
            now = SystemClock.uptimeMillis(),
            speedPercent = animation.speedPercent,
            durationMs = CompanionMotion.durationMs(
                companionConfig.separation, animation.speedPercent, appearing = false,
            ),
            linear = true,
        )
        animator.start(::onFrame)
        host.requestRender()
    }

    fun refreshCompanion(updated: IslandContent) {
        val shown = companionContent ?: return
        if (shown.kind != updated.kind || (!companionQueued && !companionReveal.targetVisible)) return
        companionContent = updated
        syncClockTicks()
        syncBlocker()
        host.requestRender()
    }

    val hasCompanion: Boolean get() = companionContent != null

    private fun updateIdleVisibility() {
        if (state != IslandState.HIDDEN) return
        host.setCanvasVisible(pillReveal.isAnimating || haloVisual != null)
        host.setBlockerEnabled(
            OverlayHost.Blocker.AROUND_CAPSULE,
            canTapHalo() || cameraTouchZone != null,
        )
    }

    private fun canTapHalo(): Boolean {
        if (haloTask == null) return false
        val tappableTask = flowExit == null
        return state == IslandState.HIDDEN && haloVisual != null && tappableTask &&
            (!coordinatedHalo() || pillReveal.fraction == 0f)
    }

    /**
     * Фокусная задача с учётом per-app настроек: выключенный пакет не попадает в кольцо,
     * а его приоритет складывается с приоритетом вида события (ТЗ §7, §9).
     */
    private fun focusedHaloTask(): HaloTask? =
        haloConfig.takeIf { canShowHalo() }?.let {
            val snapshot = HaloEventStore.snapshot.value
            snapshot.byId(snapshot.selectedId)?.takeIf(it::showsRingFor) ?: HaloEventStore.focused(
                policy = it.focusPolicy,
                allows = it::showsRingFor,
                priorityOf = { task -> it.priorityOf(task.sourcePackage) },
            )
        }

    /**
     * Играющая музыка: эквалайзер в капсуле и блик по дорожке в карточке требуют кадров,
     * пока остров виден в любом состоянии. Кадры прекращаются вместе с событием.
     */
    private fun barsAnimating(): Boolean =
        haloConfig.profile == PowerProfile.SMOOTH && !haloPowerSave &&
            ValueAnimator.areAnimatorsEnabled() &&
            (compactContent.playing || barsAnimateTransfer()) &&
            state != IslandState.HIDDEN && pillReveal.fraction > BARS_REVEAL_MIN

    /** Карточка установки или завершённого скачивания уже не показывает бегущие полосы. */
    private fun barsAnimateTransfer(): Boolean {
        val transfer = compactContent.transfer ?: return false
        return transfer.installedPackage == null && !transfer.downloadCompleted
    }

    private fun startLabelSwap(old: String, new: String) {
        if (state == IslandState.HIDDEN || old.isBlank() || old == new) return
        if (labelSwap.start(old, new, SystemClock.uptimeMillis())) animator.start(::onFrame)
    }

    fun updateAnimation(config: AnimationConfig) {
        animation = config
        motion.configure(config)
    }

    private var requireUnlockForGestures = false

    private var musicSwipes = true
    private var cameraTouchAllowed = false
    private var cameraTouchZone: RectF? = null

    fun setCameraTouchAllowed(allowed: Boolean) {
        val changed = cameraTouchAllowed != allowed
        cameraTouchAllowed = allowed
        if (state == IslandState.HIDDEN) {
            if (changed || cameraTouchZone == null) syncBlocker()
            updateIdleVisibility()
        }
    }

    fun updateGestures(
        bindings: List<GestureBinding>,
        requireUnlock: Boolean = false,
        musicSwipes: Boolean = true,
    ) {
        this.musicSwipes = musicSwipes
        requireUnlockForGestures = requireUnlock
        gestureBindings.update(bindings)
        val doubleTap = bindings.configuredGestureAction(GestureType.DOUBLE_TAP)
        val tripleTap = bindings.configuredGestureAction(GestureType.TRIPLE_TAP)
        host.setConfirmSingleTap(
            doubleTap != null && doubleTap.id != ACTION_NOTHING,
            triple = tripleTap != null && tripleTap.id != ACTION_NOTHING,
        )
    }

    /** Блокировщик касаний повторяет нарисованную капсулу, включая её расширение под контент. */
    private fun syncBlocker(reveal: Float = pillReveal.fraction) {
        val currentGeometry = geometry ?: return
        val idle = state == IslandState.HIDDEN
        cameraTouchZone = if (idle) idleCameraTouchZone(currentGeometry) else null
        val anchor = if (idle && reveal <= 0f) DEFAULT_CONTENT else compactContent
        val pill = renderer.capsuleRect(currentGeometry, anchor, collapsedStyle, reveal)
        capsuleZone = if (idle) null else RectF(pill)
        val companion = companionBounds(currentGeometry, pill)
        companionZone = companion?.let { RectF(it) }
        // Остров скрыт, но кольцо видно: касание кольца открывает карточку передачи.
        haloZone = haloZoneRect(currentGeometry)
        host.updateGeometry(
            geometry = currentGeometry,
            capsuleRect = if (idle) idleTouchRegion(pill) else pill,
            companion = companionZone,
        )
        if (idle) updateIdleVisibility()
    }

    private fun idleCameraTouchZone(geometry: IslandGeometry): RectF? =
        OverlayTouchGeometry.cameraZone(geometry, cameraTouchAllowed)

    private fun idleTouchRegion(pill: RectF): RectF =
        OverlayTouchGeometry.idleRegion(pill, null, haloZone, cameraTouchZone)

    private fun companionBounds(geometry: IslandGeometry, pill: RectF): RectF? {
        val ready = companionReveal.fraction >= 1f && companionReveal.targetVisible
        val pinned = ready && state == IslandState.COLLAPSED && motion.progress <= 0f && !pillReveal.isAnimating
        if (!pinned) return null
        return companionContent?.let { renderer.companion.rect(geometry, companionConfig, pill, it) }
            ?.takeUnless { it.isEmpty }
    }

    private fun haloZoneRect(geometry: IslandGeometry): RectF? {
        val visual = haloVisual?.takeIf { canTapHalo() } ?: return null
        return OverlayTouchGeometry.haloZone(geometry, visual)
    }

    private fun refreshCardLayout() {
        cardLayout = geometry?.let { renderer.layout(it, content, cardExtraHeightDp()) }
        syncClockTicks()
        // Touch must follow the same card bounds used for rendering/hit-tests.
        // No fullscreen catcher: outside gestures reach the underlying app.
        host.updateCardTouchRegion(cardLayout?.card)
    }

    private fun needsClockTicks(): Boolean {
        if (state == IslandState.HIDDEN) return false
        val primary = shouldTickClock(content.clock)
        val companion = companionReveal.targetVisible && shouldTickClock(companionContent?.clock)
        return primary || companion
    }

    private fun shouldTickClock(clock: OngoingClock?): Boolean {
        if (clock?.running != true) return false
        return clock.mode != OngoingClockMode.COUNTDOWN ||
            (clock.timeAt(SystemClock.elapsedRealtime()) ?: 0L) > 0L
    }

    private fun syncClockTicks() {
        host.canvasView.removeCallbacks(clockTick)
        if (needsClockTicks()) {
            host.canvasView.postDelayed(clockTick, CLOCK_TICK_MS)
        }
    }

    /** Обновление состояния не запускает повторно показ острова и не сбрасывает его таймер. */
    fun refreshContent(updated: IslandContent) {
        if (!canRefreshContent(updated)) return
        startLabelSwap(compactContent.compactLabel, updated.compactLabel)
        val from = resizedCardOrigin(updated)
        val clockOnly = content.clock != null && updated.clock != null &&
            content.copy(clock = updated.clock, value = updated.value) == updated
        content = updated
        if (clockOnly) {
            // Per-second provider ticks are not a new layout or touch window.
            syncClockTicks()
            host.requestRender()
            return
        }
        refreshCardLayout()
        if (from != null) startCardResize(from)
        syncBlocker()
        if (barsAnimating() || chargeAnimating()) animator.start(::onFrame)
        host.requestRender()
    }

    private fun canRefreshContent(updated: IslandContent): Boolean {
        if (state == IslandState.HIDDEN || content.kind != updated.kind || cardTouch.draggingSlider != null) {
            return false
        }
        return !searching && widgetView == null
    }

    /** Карточка меняет высоту контролов: запоминаем, откуда начинать пружину. */
    private fun resizedCardOrigin(updated: IslandContent): RectF? {
        val resize = state == IslandState.EXPANDED && motion.isExpanded &&
            content.expandable && updated.expandable &&
            content.controlsExpanded != updated.controlsExpanded &&
            ValueAnimator.areAnimatorsEnabled()
        if (!resize) return null
        return currentResizedCard(SystemClock.uptimeMillis()) ?: cardLayout?.card?.let { RectF(it) }
    }

    private fun startCardResize(from: RectF) {
        cardResize.start(from, SystemClock.uptimeMillis())
        host.clearSystemBlur()
        animator.start(::onFrame)
    }

    fun show(newContent: IslandContent = content) {
        // Во время поиска и показа виджета карточка занята: событие не подменяет содержимое.
        if (searching || widgetView != null) return
        returnToIdleAfterDock = false
        startLabelSwap(compactContent.compactLabel, newContent.compactLabel)
        cardResize.clear()
        content = newContent
        refreshCardLayout()
        if (state != IslandState.HIDDEN) {
            syncBlocker()
            if (barsAnimating()) animator.start(::onFrame)
            host.requestRender()
            return
        }
        captureMorphSeed()
        state = IslandState.COLLAPSED
        syncClockTicks()
        motion.resetToCollapsed()
        syncBlocker()
        host.setCanvasVisible(true)
        host.setBlockerEnabled(OverlayHost.Blocker.AROUND_CAPSULE, enabled = true)
        host.setBlockerEnabled(OverlayHost.Blocker.FULLSCREEN, enabled = false)
        pillReveal.move(
            visible = true,
            now = SystemClock.uptimeMillis(),
            speedPercent = animation.speedPercent,
            bounce = animation.style.effective == MotionStyle.SPRING,
        )
        animator.start(::onFrame)
        host.requestRender()
    }

    /** Таймаут события — короткий выезд обратно в камеру; касания отключаются сразу. */
    fun dismiss() {
        if (state != IslandState.COLLAPSED) return
        state = IslandState.HIDDEN
        syncClockTicks()
        companionContent = null
        companionQueued = false
        companionReveal.clear()
        clearCompanionExchange()
        motion.resetToCollapsed()
        pillReveal.move(visible = false, now = SystemClock.uptimeMillis(), speedPercent = animation.speedPercent)
        updateIdleVisibility()
        syncBlocker()
        animator.start(::onFrame)
    }

    /** Скрыть остров целиком (политика видимости, выключение). */
    fun hide() {
        returnToIdleAfterDock = false
        endSearch()
        endWidget()
        animator.cancel()
        resetHalo()
        content = DEFAULT_CONTENT
        state = IslandState.HIDDEN
        syncClockTicks()
        motion.resetToCollapsed()
        pillReveal.clear()
        companionReveal.clear()
        companionContent = null
        companionQueued = false
        clearCompanionExchange()
        cameraTouchZone = null
        labelSwap.clear()
        host.setCanvasVisible(false)
        host.setBlockerEnabled(OverlayHost.Blocker.AROUND_CAPSULE, enabled = false)
        host.setBlockerEnabled(OverlayHost.Blocker.FULLSCREEN, enabled = false)
    }

    override fun onCapsuleTap() {
        if (requireUnlockForGestures && host.isKeyguardLocked()) return
        if (state != IslandState.COLLAPSED) return
        expand()
    }

    /** Жест капсулы: сначала действие пользователя, затем поведение по умолчанию (04 §4.3). */
    @Suppress("CyclomaticComplexMethod", "ReturnCount") // Ветки жеста: свайпы, тапы и удержания.
    override fun onCapsuleGesture(
        gesture: GestureType,
        x: Float,
        y: Float,
    ) {
        if (requireUnlockForGestures && host.isKeyguardLocked()) return
        if (handleHaloTap(gesture, x, y)) return
        if (state == IslandState.HIDDEN && !isIdleGestureTarget(x, y)) return
        // The little capsule has its own gestures: tap swaps both events,
        // long press opens this event's real interactive card.
        val onCompanion = companionZone?.contains(x, y) == true &&
            capsuleZone?.contains(x, y) != true
        if (onCompanion && gesture == GestureType.TAP) {
            swapCompanion()
            return
        }
        if (onCompanion && gesture == GestureType.LONG_PRESS) {
            promoteCompanionForCard()
            return
        }
        if (companionExchange.isAnimating && gesture == GestureType.TAP) return
        if (gesture == GestureType.TAP) {
            if (state == IslandState.HIDDEN) return
            onDefaultTap()
            return
        }
        if (gesture == GestureType.SWIPE_DOWN) {
            if (state == IslandState.EXPANDED) collapse()
            return
        }
        if (gesture == GestureType.LONG_PRESS) {
            if (!host.isKeyguardLocked()) onHaloHistory?.invoke()
            return
        }
        if (gesture == GestureType.TRIPLE_TAP && host.isKeyguardLocked()) return
        val musicSwipeEnabled = musicSwipes && !haloConfig.enabled && state == IslandState.COLLAPSED
        val activeMusic = compactContent.kind?.id == "media" && compactContent.playing
        val trackAction = gestureBindings.trackAction(gesture, musicSwipeEnabled, activeMusic)
        if (trackAction != null) {
            if (executeAction(trackAction) && animation.vibration) host.haptic()
            return
        }
        val action = gestureBindings.actionFor(gesture)
        if (action?.id == ACTION_NOTHING) return
        if (action != null && executeAction(action)) {
            if (animation.vibration && action.id != ACTION_EXPAND && action.id != ACTION_COLLAPSE) host.haptic()
            return
        }
    }

    private fun isIdleGestureTarget(x: Float, y: Float): Boolean =
        !host.isKeyguardLocked() &&
            (cameraTouchZone?.contains(x, y) == true || haloZone?.contains(x, y) == true)

    /** Тап по кольцу, когда остров скрыт: карточка передачи возвращается и раскрывается. */
    private fun handleHaloTap(
        gesture: GestureType,
        x: Float,
        y: Float,
    ): Boolean {
        val hit = state == IslandState.HIDDEN && haloZone?.contains(x, y) == true
        if (!hit) return false
        return when (gesture) {
            GestureType.TAP -> {
                haloTask?.let { onHaloTap?.invoke(it) }
                true
            }
            GestureType.LONG_PRESS -> {
                if (!host.isKeyguardLocked()) onHaloHistory?.invoke()
                true
            }
            else -> false
        }
    }

    private fun onDefaultTap() {
        when {
            state != IslandState.EXPANDED -> expand()
            else -> collapse()
        }
    }

    private fun executeAction(action: ActionSpec): Boolean =
        when (action.id) {
            ACTION_EXPAND -> expand()
            ACTION_COLLAPSE -> collapse()
            else -> actionHandler?.invoke(action) ?: false
        }

    fun expand(): Boolean {
        if (state != IslandState.COLLAPSED) return false
        return expandCurrent()
    }

    private fun expandCurrent(): Boolean {
        if (companionContent != null && companionReveal.targetVisible) {
            // The secondary shell is not drawn over an expanded card; replay it
            // only after the parent settles, rather than consuming hidden frames.
            companionQueued = true
            companionReveal.clear()
            clearCompanionExchange()
        }
        state = IslandState.EXPANDED
        refreshCardLayout()
        val now = SystemClock.uptimeMillis()
        motion.expand(now)
        if (animation.vibration) host.haptic()
        host.setBlockerEnabled(OverlayHost.Blocker.FULLSCREEN, enabled = cardLayout != null)
        animator.start(::onFrame)
        return true
    }

    fun collapse(): Boolean {
        if (state != IslandState.EXPANDED) return false
        // Поиск и виджет живут только в раскрытой карточке.
        endSearch()
        endWidget()
        cardResize.clear()
        state = IslandState.COLLAPSED
        cardTouch.clearCardPress()
        val now = SystemClock.uptimeMillis()
        motion.collapse(now)
        if (animation.vibration) host.haptic()
        host.setBlockerEnabled(OverlayHost.Blocker.FULLSCREEN, enabled = false)
        animator.start(::onFrame)
        return true
    }

    private fun onChipPressed(chipId: String) {
        when {
            chipId == "symphony_shade" -> onSymphonyShade?.invoke()
            chipId == IslandChipIds.EXPAND_MORE -> cardListener?.onExpandMore()
            chipId == IslandChipIds.NOTIFICATION_OPEN -> {
                val key = content.notificationCard?.key
                // Always release the expanded overlay, including when the provider
                // is already showing this very Clock activity.
                collapse()
                cardListener?.onChipTap(chipId, key)
            }
            else -> cardListener?.onChipTap(chipId, content.notificationCard?.key ?: content.transfer?.notificationKey)
        }
    }

    /** Fallback for touches on transparent rounded corners inside the card window. */
    override fun onOutsideTap() {
        if (state == IslandState.EXPANDED) collapse()
    }

    /**
     * Касания раскрытой карточки: слайдеры тянутся, чипы нажимаются,
     * тап по пустому месту карточки не сворачивает остров (04 §2).
     */
    @Suppress("CyclomaticComplexMethod", "ReturnCount")
    override fun onCardTouch(
        phase: IslandTouchView.Phase,
        x: Float,
        y: Float,
    ): Boolean {
        if (state != IslandState.EXPANDED) return false
        val layout = cardLayout ?: return false
        // Хит-зоны финальной карточки не должны активировать ещё невидимые контролы.
        if (!motion.isExpanded || cardResize.isActive) return layout.isInsideCard(x, y)
        if (phase == IslandTouchView.Phase.DOWN && !searching && capsuleZone?.contains(x, y) == true) {
            collapse()
            return true
        }
        val search = content.search
        if (search != null) return cardTouch.onSearchTouch(phase, x, y, layout, search)
        return cardTouch.onTouch(phase, layout, x, y)
    }

    private fun bodyActionAt(layout: IslandCardLayout, x: Float, y: Float): Pair<String, String?>? {
        val blocked = host.isKeyguardLocked() || widgetView != null || !layout.isInsideCard(x, y)
        if (blocked || layout.sliderAt(x, y) != null || CardTouchController.cardChipAt(layout, x, y) != null) {
            return null
        }
        return if (BatteryCardContent.isBatteryCard(content) && layout.hero?.contains(x, y) == true) {
            "battery_settings" to null
        } else {
            notificationBodyAction()
        }
    }

    private fun notificationBodyAction(): Pair<String, String?>? {
        val note = content.notificationCard ?: return null
        val single = content.kind?.id in NOTIFICATION_BODY_KINDS
        return if (single && note.canOpen) IslandChipIds.NOTIFICATION_OPEN to note.key else null
    }

    private fun onBodyPressed(body: Pair<String, String?>) {
        collapse()
        cardListener?.onChipTap(body.first, body.second)
    }

    private fun applySlider(
        zone: SliderZone,
        x: Float,
        committed: Boolean,
    ) {
        val value = zone.fractionAt(x)
        content = if (zone.id == IslandSliderIds.MEDIA_PROGRESS) {
            content.copy(
                progress = value,
                mediaPositionMs = content.mediaDurationMs?.let { (it * value).toLong() },
            )
        } else {
            content.withSliderValue(zone.id, value)
        }
        host.requestRender()
        if (committed) {
            cardListener?.onSliderCommitted(zone.id, value)
        } else {
            cardListener?.onSliderChanged(zone.id, value)
        }
    }

    /**
     * Открыть поиск на раскрытой карточке (05 §4.1, P-6).
     * Остров раскрывается, если был свёрнут; поле ввода появляется после анимации.
     * @return false — искать негде: остров скрыт.
     */
    fun beginSearch(): Boolean {
        if (state == IslandState.HIDDEN) return false
        if (!searching) {
            searchBaseContent = content
            searching = true
        }
        content = IslandContent(search = SearchContent())
        refreshCardLayout()
        if (state == IslandState.COLLAPSED) expand() else host.requestRender()
        syncSearchField()
        return true
    }

    fun showSearchResults(hits: List<SearchHit>) {
        if (!searching) return
        content = IslandContent(search = SearchContent(hits))
        refreshCardLayout()
        host.requestRender()
    }

    fun endSearch() {
        if (!searching) return
        searching = false
        cardTouch.clearSearchPress()
        host.hideSearchField()
        searchBaseContent?.let { content = it }
        searchBaseContent = null
        refreshCardLayout()
        host.requestRender()
    }

    /** Поле ввода ставится на строку запроса, когда карточка уже раскрыта. */
    private fun syncSearchField() {
        val currentGeometry = geometry
        val query = cardLayout?.searchQuery
        if (!searching || state != IslandState.EXPANDED) {
            host.hideSearchField()
        } else if (motion.isExpanded && !host.hasSearchField) {
            if (currentGeometry == null || query == null) return
            val density = currentGeometry.densityPxPerDp
            val textLeft = query.left + (IslandTokens.SEARCH_ICON_DP + IslandTokens.SEARCH_ICON_GAP_DP) * density
            val field = RectF(textLeft, query.top, query.right, query.bottom)
            host.showSearchField(field, expandedStyle, searchFieldListener)
        }
    }

    private val searchFieldListener =
        object : OverlayHost.SearchListener {
            override fun onQueryChanged(text: String) {
                searchListener?.onQueryChanged(text)
            }

            override fun onSubmit() {
                searchListener?.onSubmit()
            }
        }

    /**
     * Показать виджет на раскрытой карточке (05 §4.1, P-4; F-14).
     *
     * Канва рисует только поверхность карточки и её заголовок, сам виджет —
     * настоящее представление провайдера в своём окне поверх (касания внутри
     * достаются ему). Заголовок занимает полосу над виджетом: без него карточка
     * выглядит пустой сверху.
     * @return false — остров скрыт, показывать некуда.
     */
    val quickDockStyle: IslandRenderStyle get() = expandedStyle

    fun beginQuickDock(view: View): Boolean {
        if (geometry == null || host.isKeyguardLocked()) return false
        val idle = state == IslandState.HIDDEN
        if (idle) show(DEFAULT_CONTENT)
        returnToIdleAfterDock = returnToIdleAfterDock || idle
        return beginWidget(view, title = "Quick Dock")
    }

    fun beginWidget(
        view: View,
        title: String = "",
    ): Boolean {
        if (state == IslandState.HIDDEN) return false
        endSearch()
        if (widgetView !== view) {
            widgetBaseContent = content
            widgetView = view
        }
        content = IslandContent(title = title)
        refreshCardLayout()
        if (state == IslandState.COLLAPSED) expand() else host.requestRender()
        syncWidgetWindow()
        return true
    }

    /** Убрать виджет и вернуть карточке прежнее содержимое. */
    fun endWidget() {
        if (widgetView == null) return
        widgetView = null
        host.hideWidget()
        widgetBaseContent?.let { content = it }
        widgetBaseContent = null
        refreshCardLayout()
        host.requestRender()
    }

    /** Окно виджета встаёт по раскрытой карточке: одна геометрия с её поверхностью. */
    private fun syncWidgetWindow() {
        val view = widgetView
        val currentGeometry = geometry
        val layout = cardLayout
        if (view == null || state != IslandState.EXPANDED) {
            host.hideWidget()
            return
        }
        if (!motion.isExpanded || currentGeometry == null || layout == null) return
        val card = layout.card
        val inset = IslandTokens.CARD_PADDING_DP * currentGeometry.densityPxPerDp
        // Виджет встаёт под строкой заголовка: подпись провайдера остаётся видимой.
        host.showWidget(
            view,
            RectF(card.left + inset, layout.bodyTop + layout.headerHeight, card.right - inset, card.bottom - inset),
        )
    }

    /**
     * Высота карточки сверх обычной: площадь виджета плюс строка заголовка
     * и нижний отступ (05 §4.1, P-4). Без заголовка карточка выглядела бы
     * пустой полосой над виджетом.
     */
    private fun cardExtraHeightDp(): Float {
        val current = geometry
        val header =
            if (current != null && current.hasCameraAnchor && !current.expandedAsCard) {
                IslandTokens.CAMERA_CARD_HEADER_DP
            } else {
                IslandTokens.CARD_HEIGHT_DP
            }
        return if (widgetView != null) IslandTokens.WIDGET_HEIGHT_DP + header + IslandTokens.CARD_PADDING_DP else 0f
    }

    /** Two-stage liquid exchange, preserving the previous surfaces until crossfade finishes. */
    fun swapCompanion(): Boolean {
        val cardInUse = searching || widgetView != null
        val compactReady = CompanionVisibilityGate.isReady(
            state, motion.progress, motion.isAnimating, pillReveal.isAnimating,
        )
        val companionReady = companionReveal.targetVisible &&
            !companionReveal.isAnimating && !companionExchange.isAnimating
        val stable = compactReady && companionReady
        val other = companionContent?.takeUnless { cardInUse || !stable } ?: return false
        val previousMain = content
        beginCompanionExchange(previousMain, other)
        companionContent = previousMain
        content = onCompanionPromoted?.invoke(other) ?: other
        refreshCardLayout()
        syncClockTicks()
        syncBlocker()
        host.requestRender()
        return true
    }

    /** Direct open from the little pill; don't waste time playing the swap first. */
    private fun promoteCompanionForCard(): Boolean {
        val occupied = searching || widgetView != null
        val other = companionContent ?: return false
        return if (state == IslandState.COLLAPSED && !occupied) promoteCompanionTo(other) else false
    }

    private fun promoteCompanionTo(other: IslandContent): Boolean {
        val previousMain = content
        clearCompanionExchange()
        companionContent = previousMain
        companionQueued = true
        companionReveal.clear()
        content = onCompanionPromoted?.invoke(other) ?: other
        refreshCardLayout()
        syncClockTicks()
        syncBlocker()
        return expand()
    }

    private fun beginCompanionExchange(
        previousMain: IslandContent?,
        previousCompanion: IslandContent,
    ) {
        companionExchange.start(previousMain, previousCompanion, SystemClock.uptimeMillis(), animation.speedPercent)
        animator.start(::onFrame)
    }

    private fun clearCompanionExchange() = companionExchange.clear()

    private fun onFrame(nowMs: Long): Boolean {
        IslandEventBus.frames.incrementAndGet()
        cardResize.retire(nowMs)
        val cardWasMoving = motion.isAnimating
        val cardMoving = motion.tick(nowMs)
        val pillMoving = tickPillReveal(nowMs)
        startQueuedCompanion(nowMs)
        val extraMoving = tickOverlays(nowMs)
        val haloMoving = syncHalo()
        if (state == IslandState.HIDDEN && !pillReveal.isAnimating) updateIdleVisibility()
        host.requestRender()
        val dockClosed = state == IslandState.COLLAPSED && !cardMoving && widgetView == null
        if (returnToIdleAfterDock && dockClosed) {
            returnToIdleAfterDock = false
            dismiss()
            onSettled?.invoke(state)
            return true
        }
        if (cardWasMoving && !cardMoving) onMotionSettled()
        return isFrameAnimating(cardMoving, pillMoving, extraMoving, haloMoving)
    }

    private fun isFrameAnimating(
        cardMoving: Boolean,
        pillMoving: Boolean,
        extraMoving: Boolean,
        haloMoving: Boolean,
    ): Boolean =
        cardMoving || pillMoving || extraMoving ||
            (companionQueued && state == IslandState.COLLAPSED) ||
            barsAnimating() || chargeAnimating() ||
            cardResize.isActive || haloMoving

    private fun tickPillReveal(nowMs: Long): Boolean {
        val wasMoving = pillReveal.isAnimating
        val moving = pillReveal.tick(nowMs)
        val visible = state != IslandState.HIDDEN
        if (wasMoving && !moving && visible) syncBlocker()
        return moving
    }

    private fun onMotionSettled() {
        syncSearchField()
        syncWidgetWindow()
        onSettled?.invoke(state)
    }

    /** Вторая доля и смена значения живут своим темпом, независимо от раскрытия карточки. */
    @Suppress("CyclomaticComplexMethod") // Один тик ведёт несколько независимых анимаций.
    private fun tickOverlays(nowMs: Long): Boolean {
        val companionWasMoving = companionReveal.isAnimating
        val companionMoving = companionReveal.tick(nowMs)
        if (companionContent != null && CompanionVisibilityGate.shouldRetire(
                companionQueued, companionReveal.isAnimating, companionReveal.targetVisible,
            )
        ) {
            companionContent = null
            syncBlocker()
        } else if (companionWasMoving && !companionMoving) {
            syncBlocker()
        }
        val exchangeMoving = companionExchange.tick(nowMs)
        if (!exchangeMoving && companionExchange.previousCompanion != null) {
            clearCompanionExchange()
            syncBlocker()
        }
        if (labelSwap.isActive && labelSwap.fraction(SystemClock.uptimeMillis()) >= 1f) labelSwap.clear()
        return companionMoving || exchangeMoving || labelSwap.isActive
    }

    private fun render(canvas: Canvas) {
        // A draw can exit early (rotation, idle, hidden). Always retire unused regions.
        host.beginSystemBlurFrame(false, 0, canvas.width, canvas.height)
        try {
            renderFrame(canvas)
        } finally {
            host.endSystemBlurFrame()
            scheduleDecorations()
        }
    }

    private fun hasTimedPlayback(): Boolean =
        content.playing && content.mediaDurationMs != null && content.mediaPositionMs != null

    private fun scheduleDecorations() {
        val sceneTick = dev.kapsula.island.core.model.SakuraPetals.interval(collapsedStyle.sceneMotion)
        // Saver: keep actual playback progress current at 1 Hz, without
        // a continuous frame loop. Other progress is pushed by its source.
        val limited = haloPowerSave || haloConfig.profile != PowerProfile.SMOOTH
        val mediaTick = limited && state != IslandState.HIDDEN && hasTimedPlayback()
        val sceneReady = !haloPowerSave && sceneTick > 0L &&
            collapsedStyle.dualTone?.studio?.livingScene == true
        val sceneVisible = state != IslandState.HIDDEN || pillReveal.isAnimating
        if (mediaTick) {
            host.requestDecorativeRender(if (haloPowerSave) MEDIA_SAVER_TICK_MS else HaloFusionMath.ECO_TICK_MS)
        } else if (sceneReady && sceneVisible) {
            host.requestDecorativeRender(
                if (haloConfig.profile == PowerProfile.BALANCED) maxOf(sceneTick, HaloFusionMath.ECO_TICK_MS)
                else sceneTick,
            )
        } else host.cancelDecorativeRender()
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod") // Layer order and stable-shape gates.
    private fun renderFrame(canvas: Canvas) {
        val currentGeometry = geometry
        // Никогда не рисуем старую портретную сцену на новом альбомном холсте.
        val matchesViewport = currentGeometry != null &&
            canvas.width == currentGeometry.screenWidthPx && canvas.height == currentGeometry.screenHeightPx
        if (currentGeometry == null || !matchesViewport) return
        val now = SystemClock.uptimeMillis()
        if (state == IslandState.HIDDEN && pillReveal.fraction == 0f) {
            morphSeed = null
            if (coordinatedHalo()) drawHalo(canvas)
            if (!coordinatedHalo()) drawHalo(canvas)
            return
        }
        val liquidTransition = companionContent?.takeIf {
            state == IslandState.COLLAPSED &&
                !pillReveal.isAnimating && (companionExchange.previousMain != null ||
                    (companionConfig.separation == CompanionSeparation.DROP && companionReveal.isAnimating))
        }?.let {
            CompanionTransition(
                companionConfig, it, companionReveal.fraction,
                companionExchange.previousCompanion.takeIf { companionExchange.previousMain != null },
                companionExchange.fraction,
            )
        }
        val shellStyle = motion.activeStyle
        val shellProgress = motion.progress
        val cinematicFrame = shellProgress > 0f && shellProgress < 1f &&
            CardMotionProfile.isExtended(shellStyle)
        val mergedHalo = !cinematicFrame && shouldMergeHalo(currentGeometry) && liquidTransition == null
        val morphCoverage = HaloLiquidMorph.coverage(pillReveal.fraction, shellProgress,
            0f)
        val sharedMorph = morphSeed?.takeIf {
            haloConfig.resolvedTransition == HaloCoordinatedTransition.LIQUID_MORPH &&
                !isCriticalPill() && currentGeometry.hasCameraAnchor && !currentGeometry.expandedAsCard &&
                !cinematicFrame && liquidTransition == null && morphCoverage > 0f &&
                HaloLiquidMorph.railAmount(morphCoverage) < 1f &&
                (collapsedStyle.isThemed || collapsedStyle.outlineWidthDp > 0f) && anchoredToCamera(it, currentGeometry)
        }
        val material = collapsedStyle.material
        val blurAllowed = !haloPowerSave && !currentGeometry.waterdrop &&
            material.systemBlurEnabled && material.systemBlurRadiusDp > 0 &&
            state != IslandState.HIDDEN && !mergedHalo && liquidTransition == null &&
            (shellProgress > 0f || motion.isExpanded || pillReveal.fraction >= BARS_REVEAL_MIN) &&
            !host.isKeyguardLocked()
        host.beginSystemBlurFrame(
            blurAllowed, (material.systemBlurRadiusDp * currentGeometry.densityPxPerDp).roundToInt(),
            currentGeometry.screenWidthPx, currentGeometry.screenHeightPx,
        )
        val phase = if (barsAnimating()) (now % BAR_CYCLE_MS).toFloat() / BAR_CYCLE_MS else 0f
        val sheen = if (barsAnimating()) (now % SHEEN_CYCLE_MS).toFloat() / SHEEN_CYCLE_MS else STATIC_SHEEN
        val displayContent = currentBatteryContent(interpolatedMediaContent(now))
        val liveCompact = compactContent.let { current ->
            current.clock?.let { clock ->
                current.copy(value = clock.displayAt(SystemClock.elapsedRealtime()))
            } ?: current
        }
        // Orbit is behind the growing shell, never painted across its content.
        if (coordinatedHalo() && sharedMorph == null) {
            drawHalo(canvas)
            val drawAccent = !cinematicFrame && liquidTransition == null && !isCriticalPill() && !haloPowerSave
            if (drawAccent && ValueAnimator.areAnimatorsEnabled()) {
                drawTransitionAccent(canvas, currentGeometry, morphCoverage)
            }
        }
        renderer.render(
            canvas = canvas,
            geometry = currentGeometry,
            progress = motion.progress,
            contentAlpha = motion.contentAlpha(MotionTokens.PHASE_SECOND_WIDE),
            content = displayContent,
            collapsedStyle = collapsedStyle,
            expandedStyle = expandedStyle,
            cardExtraHeightDp = cardExtraHeightDp(),
            pillReveal = pillReveal.fraction,
            pillContent = liveCompact,
            animationPhase = phase,
            previousLabel = labelSwap.previousLabel,
            labelSwap = if (labelSwap.isActive) labelSwap.fraction(SystemClock.uptimeMillis()) else 1f,
            exchangeFrom = companionExchange.previousMain,
            exchangeProgress = companionExchange.fraction,
            sheenPhase = sheen,
            suppressOutline = mergedHalo,
            companionTransition = liquidTransition,
            backgroundBlur = host::requestMainSystemBlur,
            resizedCardBounds = currentResizedCard(now),
            chargePhase = if (chargeAnimating()) (now % 1800L).toFloat() / 1800f else 0f,
            motionStyle = shellStyle,
            sharedHaloRim = sharedMorph?.let { seed ->
                { target: Canvas, bounds: RectF, radius: Float ->
                    val amount = HaloLiquidMorph.railAmount(morphCoverage)
                    val current = haloVisual
                    val rim = if (state != IslandState.HIDDEN) seed
                        else if (current == null) haloOrbitClip.fade(seed, amount)
                        else haloLiquidPainter.returnVisual(seed, current, 1f - amount)
                    val shellRim = rim.withShellPalette(collapsedStyle)
                    if (currentGeometry.waterdrop) {
                        waterdropHaloPainter.drawLiquid(target, rim, bounds, radius, morphCoverage, shellRim)
                    } else {
                        haloLiquidPainter.draw(target, rim, bounds, radius, morphCoverage, shellRim)
                    }
                }
            },
        )
        if (!renderer.joinedCompanionDrawn) renderCompanion(canvas, currentGeometry)
        if (!coordinatedHalo() && !cinematicFrame) drawHalo(canvas, mergedHalo)
    }

    private fun currentResizedCard(now: Long): RectF? =
        cardResize.bounds(now, cardLayout?.card, geometry?.screenHeightPx)

    private fun chargeAnimating(): Boolean = !haloPowerSave && ValueAnimator.areAnimatorsEnabled() &&
        state == IslandState.EXPANDED && BatteryCardContent.isBatteryCard(content) &&
        HaloEventStore.flow.value.energy?.charging == true

    private fun currentBatteryContent(value: IslandContent): IslandContent =
        BatteryCardContent.update(
            host.canvasView.context,
            value,
            HaloEventStore.flow.value.energy,
            state == IslandState.EXPANDED,
        )

    /** The actual MediaSession position is authoritative, except while the user is dragging. */
    private fun interpolatedMediaContent(now: Long): IslandContent {
        val duration = content.mediaDurationMs
        val position = content.mediaPositionMs
        val observed = content.mediaSnapshotUptimeMs
        val hasClock = duration != null && position != null && observed != null
        val dragging = cardTouch.draggingSlider?.id == IslandSliderIds.MEDIA_PROGRESS
        return if (content.playing && hasClock && !dragging) {
            val mediaDuration = requireNotNull(duration)
            val mediaPosition = requireNotNull(position)
            val timestamp = requireNotNull(observed)
            val updated = MediaProgressClock.positionMs(
                mediaPosition, mediaDuration, content.mediaPlaybackSpeed, now - timestamp,
            )
            content.copy(
                mediaPositionMs = updated,
                progress = updated.toFloat() / mediaDuration.coerceAtLeast(1L),
            )
        } else {
            content
        }
    }

    /** Latch only light actually present before opening; background source changes cannot flash the shell. */
    private fun captureMorphSeed() {
        if (haloConfig.resolvedTransition !in listOf(HaloCoordinatedTransition.LIQUID_MORPH,
                HaloCoordinatedTransition.RIPPLE, HaloCoordinatedTransition.PARTICLES) || morphSeed != null) return
        morphSeed = haloVisual?.takeIf { it.arcAlpha > 0f && it.radiusPx > 0f }
    }

    private fun drawTransitionAccent(canvas: Canvas, anchor: IslandGeometry, coverage: Float) {
        val mode = haloConfig.resolvedTransition
        val supported = mode == HaloCoordinatedTransition.RIPPLE || mode == HaloCoordinatedTransition.PARTICLES
        val inRange = coverage > 0f && coverage < 1f
        val seed = morphSeed ?: haloVisual
        if (!supported || !inRange || seed == null) return
        if (!anchoredToCamera(seed, anchor)) return
        val pill = renderer.capsuleRect(anchor, compactContent, collapsedStyle, pillReveal.fraction)
        if (anchor.waterdrop) {
            waterdropHaloPainter.drawTransition(canvas, seed, mode, coverage, pill.centerX(), pill.centerY())
        } else {
            haloTransitionPainter.draw(canvas, seed, mode, coverage, pill.centerX(), pill.centerY())
        }
    }

    private fun shouldMergeHalo(currentGeometry: IslandGeometry): Boolean =
        // Only compact pills share the camera contour. A full card uses its own
        // rounded outline; bridging it to the lens created stray interior rails.
        !coordinatedHalo() && currentGeometry.hasCameraAnchor && haloVisual != null &&
            haloMorphStyle() != HaloMorphStyle.OFF &&
            state == IslandState.COLLAPSED && !motion.isAnimating && motion.progress <= COLLAPSED_PROGRESS_MAX &&
            haloTask?.let(::matchesPill) == true &&
            haloConfig.flow.fusionTransition != HaloFusionTransition.LIGHT_FLOW &&
            haloConfig.flow.fusionTransition != HaloFusionTransition.MINIMAL_FADE

    private fun drawHalo(canvas: Canvas, merged: Boolean = false) {
        val anchor = geometry
        if (anchor?.waterdrop == true) {
            drawWaterdropHalo(canvas, anchor)
            return
        }
        val visual = fadingHaloVisual()
        if (visual == null || anchor == null || !anchoredToCamera(visual, anchor)) return
        // Independent decorative clock: CIRCLE_TRACE keeps measured ring progress.
        val spectrumPhase = (SystemClock.elapsedRealtime() % SPECTRUM_CYCLE_MS).toFloat() / SPECTRUM_CYCLE_MS
        if (coordinatedHalo()) {
            drawOrbitHalo(canvas, visual, spectrumPhase)
        } else if (merged) {
            drawMergedHalo(canvas, visual, spectrumPhase)
        } else {
            haloPainter.draw(canvas, visual)
            if (hasMusicSpectrum()) {
                haloSpectrumPainter.draw(canvas, visual, spectrumPhase, style = haloConfig.flow.spectrumStyle)
            }
            drawHaloBridge(canvas, visual)
        }
    }

    private fun drawWaterdropHalo(canvas: Canvas, anchor: IslandGeometry) {
        val notchVisual = haloVisual ?: return
        val visible = if (haloConfig.resolvedTransition == HaloCoordinatedTransition.LEGACY) {
            dev.kapsula.island.core.model.WaterdropMotion.classicVisibility(
                pillReveal.fraction, motion.progress,
                0f,
            )
        } else {
            orbitVisibleFraction()
        }
        if (!anchoredToCamera(notchVisual, anchor)) return
        val phase = if (hasMusicSpectrum()) {
            (SystemClock.elapsedRealtime() % SPECTRUM_CYCLE_MS).toFloat() / SPECTRUM_CYCLE_MS
        } else {
            null
        }
        waterdropHaloPainter.draw(canvas, notchVisual, visible, phase, haloConfig.flow.spectrumStyle)
    }

    private fun drawMergedHalo(canvas: Canvas, visual: HaloVisual, spectrumPhase: Float) {
        val currentGeometry = geometry ?: return
        val growingRight = if (currentGeometry.splitsCompactContent) null
            else currentGeometry.expandDirection != ExpandDirection.LEFT
        haloMorphPainter.draw(
            canvas = canvas,
            visual = visual,
            surfaceBounds = renderer.currentSurfaceBounds,
            cornerRadius = renderer.currentSurfaceRadius,
            growingRight = growingRight,
            haloPainter = haloPainter,
            neonOutline = collapsedStyle.isNeon,
            shellVisual = visual.withShellPalette(collapsedStyle),
        )
        if (hasMusicSpectrum()) drawHaloSpectrum(canvas, visual, spectrumPhase, growingRight)
    }

    private fun drawHaloSpectrum(
        canvas: Canvas,
        visual: HaloVisual,
        phase: Float,
        growingRight: Boolean?,
    ) {
        if (growingRight == null) {
            haloSpectrumPainter.draw(canvas, visual, phase, style = haloConfig.flow.spectrumStyle)
        } else {
            haloSpectrumPainter.draw(canvas, visual, phase, growingRight, haloConfig.flow.spectrumStyle)
        }
    }

    /** Clip decoration and measured arc together, without changing measured progress. */
    private fun drawOrbitHalo(canvas: Canvas, visual: HaloVisual, spectrumPhase: Float) {
        val fraction = orbitVisibleFraction()
        if (fraction <= 0f) return
        val save = canvas.save()
        haloOrbitClip.apply(canvas, visual, fraction)
        haloPainter.draw(canvas, visual)
        if (hasMusicSpectrum()) {
            haloSpectrumPainter.draw(canvas, visual, spectrumPhase, style = haloConfig.flow.spectrumStyle)
        }
        canvas.restoreToCount(save)
    }

    private fun coordinatedHalo(): Boolean = haloConfig.coordinatedHandoff || geometry?.waterdrop == true

    private fun orbitVisibleFraction(): Float =
        if (!coordinatedHalo()) 1f
        else HaloOrbitHandoff.visibleFraction(
            pillReveal.fraction, motion.progress,
            0f,
        )

    private fun hasMusicSpectrum(): Boolean =
        !haloPowerSave && ValueAnimator.areAnimatorsEnabled() &&
            haloConfig.flow.enabled && haloConfig.flow.music == HaloMusicMode.SPECTRUM &&
            flowFocus?.task?.kind == HaloEventKind.MEDIA && flowFocus?.task?.status == HaloStatus.RUNNING &&
            flowFocus?.decoration == true &&
            MusicHaloApps.shouldDance(
                flowFocus?.task?.sourcePackage.orEmpty(),
                haloConfig.apps[flowFocus?.task?.sourcePackage]?.musicSpectrum,
            )

    private fun drawHaloBridge(canvas: Canvas, visual: HaloVisual) {
        val anchor = geometry ?: return
        val handoff = haloFrame.handoff
        val reveal = pillReveal.fraction
        if (state != IslandState.COLLAPSED || !showsHaloBridge(handoff, reveal)) return
        val pill = renderer.capsuleRect(anchor, compactContent, collapsedStyle, reveal)
        val alpha = (visual.arcAlpha * (1f - handoff) * reveal * HALO_BRIDGE_ALPHA).roundToInt()
        haloBridgePaint.color = visual.secondaryColor
        haloBridgePaint.alpha = alpha
        val lightFlow = haloConfig.flow.fusionTransition == HaloFusionTransition.LIGHT_FLOW
        haloBridgePaint.strokeWidth = visual.thicknessPx * (if (lightFlow) LIGHT_FLOW_STROKE else 1f)
        val radius = pill.height() / HALO_RADIUS_DIVISOR
        canvas.drawRoundRect(pill, radius, radius, haloBridgePaint)
    }

    private fun showsHaloBridge(handoff: Float, reveal: Float): Boolean =
        (haloMorphStyle() == HaloMorphStyle.FLOW || haloConfig.flow.fusionTransition == HaloFusionTransition.LIGHT_FLOW)
            && reveal > 0f
            && handoff < 1f &&
            haloTask?.let(::matchesPill) == true

    private fun canShowHalo(): Boolean =
        haloAllowed && haloConfig.enabled && geometry != null &&
            (haloConfig.inFullscreen || !haloFullscreen)

    /** Только пилюля той же операции может уступить кольцу. */
    fun haloOwnsTransfer(key: String?): Boolean =
        key != null && key == haloTask?.id && haloVisual != null &&
            haloConfig.transferFromPill && haloConfig.untilTransferEnd && haloFrame.handoff >= transferHandoffPoint()

    private fun haloMorphStyle(): HaloMorphStyle =
        haloConfig.flow.morph.takeIf { haloConfig.flow.enabled } ?: HaloMorphStyle.OFF

    private fun transferHandoffPoint(): Float =
        if (haloMorphStyle() == HaloMorphStyle.FLOW) HALO_HANDOFF_TRIGGER else 1f

    fun refreshHalo() {
        activityRefreshAt = 0L
        if (canShowHalo()) {
            host.canvasView.removeCallbacks(haloWake)
            animator.startIfIdle(::onFrame)
        } else if (hasHaloState()) {
            resetHalo()
            syncBlocker()
            updateIdleVisibility()
            host.requestRender()
        }
    }

    private fun hasHaloState(): Boolean =
        haloTask != null || haloVisual != null || haloCompletion != null || morphSeed != null

    private fun resetHalo() {
        host.canvasView.removeCallbacks(haloWake)
        haloTask = null
        selectedTransfer = null
        selectedTransferAt = 0L
        ownerWakeAt = Long.MAX_VALUE
        sceneOwner = HaloSceneOwner.NONE
        presentedHaloTask = null
        haloCompletion = null
        haloFrame = HaloRingState.Hidden
        haloVisual = null
        morphSeed = null
        haloFusion.reset()
        activityColors = emptyList()
        activityRefreshAt = 0L
        flowFocus = null
        flowExit = null
        haloZone = null
    }

    /** Отладочный снимок кольца: видно ли, какая доля, где якорь камеры. */
    fun haloDebugState(): String {
        val ring = haloFrame
        val anchor = geometry
        val camera =
            if (anchor == null) {
                "нет геометрии"
            } else {
                "(${anchor.cameraCenterX},${anchor.cameraCenterY}) d=${anchor.cameraDiameterPx}"
            }
        val alpha = ((haloVisual?.arcAlpha ?: 0f) * orbitVisibleFraction() * PERCENT_SCALE).roundToInt() / PERCENT_SCALE
        val handoff = (ring.handoff * PERCENT_SCALE).roundToInt() / PERCENT_SCALE
        val phase = flowFocus?.phase(SystemClock.elapsedRealtime(), state == IslandState.EXPANDED, haloMorphStyle())
        return "ring visible=${haloVisual != null} alpha=$alpha handoff=$handoff progress=${ring.progress} " +
            "pulse=${ring.pulse} camera=$camera policy=$haloAllowed fullscreen=$haloFullscreen " +
            "phase=$phase island=$state owner=$sceneOwner orbit=${orbitVisibleFraction()} " +
            "fit=${haloConfig.fitCameraContour} ringCenter=(${haloVisual?.centerX},${haloVisual?.centerY}) " +
            "ringInnerRadius=${haloVisual?.let { it.radiusPx - it.thicknessPx / 2f }}"
    }

    /** Один кадр для рендера и hit-test. В ожидании таймера не гоняем Choreographer. */
    /** Кольцо гаснет, пока карточка раскрывается, и возвращается на обратном ходу. */
    private fun fadingHaloVisual(): HaloVisual? {
        val base = haloVisual
        val amount = if (coordinatedHalo()) orbitVisibleFraction()
            else 1f - HaloFusionMath.handoff(motion.progress / HANDOFF_WINDOW, null)
        return when {
            base == null || amount <= 0f -> null
            amount >= 1f -> base
            else -> haloOrbitClip.fade(base, amount)
        }
    }

    /** Устаревшая геометрия после поворота не должна тянуть кольцо к старому вырезу. */
    private fun anchoredToCamera(visual: HaloVisual, anchor: IslandGeometry): Boolean =
        kotlin.math.abs(visual.centerX - HaloRing.centerX(anchor, haloConfig.fitCameraContour)) <= 1f &&
            kotlin.math.abs(visual.centerY - HaloRing.centerY(anchor, haloConfig.fitCameraContour)) <= 1f

    // 
    // Кадр Halo — общий стейт-машина кольца и карточки: последовательные шаги
    // обновляют владельца, фокус, точки и пробуждение, поэтому оставлен единым.
    @Suppress("ReturnCount", "CyclomaticComplexMethod")
    private fun syncHalo(): Boolean {
        if (!canShowHalo()) return false
        val now = SystemClock.elapsedRealtime()
        val wasTouchable = canTapHalo()
        val transfer = focusedHaloTask()
        updateTransferClock(transfer, now)
        noticeCache.update(HaloEventStore.flow.value, haloConfig, haloThemeAccent, now)
        updateFlowFocus(transfer, now)
        val task = when (sceneOwner) {
            HaloSceneOwner.TRANSFER -> transfer
            HaloSceneOwner.FLOW -> flowFocus?.task
            else -> null
        }
        val previousTask = haloTask
        updateHaloFocus(task, now)
        val wasFinishing = haloCompletion != null
        val motionEnabled = !haloPowerSave && ValueAnimator.areAnimatorsEnabled()
        refreshActivityColors(now)
        ownerWakeAt = minOf(ownerWakeAt, noticeCache.nextChange)
        val critical = isCriticalPill()
        val pendingNotices = if (critical) emptyList() else noticeCache.pending
        val secondary = task?.kind != HaloEventKind.MESSAGE && task != null
        secondaryReminder = if (secondary && haloConfig.ownerPriority != HaloOwnerPriority.MINIMAL)
            HaloSecondaryNotices.reminder(pendingNotices, haloConfig, now, sceneOwner == HaloSceneOwner.TRANSFER)
            else null
        noticeDots = if (critical || haloConfig.ownerPriority == HaloOwnerPriority.MINIMAL) emptyList()
            else noticeCache.dots
        secondaryReminder?.let { ownerWakeAt = minOf(ownerWakeAt, it.nextWake) }
        val effect = updateHaloFrame(now, motionEnabled)
        syncHaloBlocker(wasTouchable, previousTask?.id)
        if (state == IslandState.COLLAPSED && !hasCompanion && haloOwnsTransfer(content.transfer?.notificationKey)) {
            dismiss()
        }
        val moving = haloMoving(task, effect, wasFinishing, now, motionEnabled) ||
            (motionEnabled && orbitVisibleFraction() > 0f && (secondaryReminder?.strength ?: 0f) > 0f)
        if (!moving && ownerWakeAt != Long.MAX_VALUE && task == null) {
            scheduleHaloWake(now, ownerWakeAt, Long.MAX_VALUE, Long.MAX_VALUE)
        }
        if (moving && haloConfig.profile != PowerProfile.SMOOTH && !haloTransitional(wasFinishing)) {
            scheduleHaloWake(now, now + HaloFusionMath.ECO_TICK_MS, Long.MAX_VALUE, Long.MAX_VALUE)
            return false
        }
        return moving
    }

    /** Цвета активностей обновляются по общему ритму, а не на каждом кадре. */
    private fun refreshActivityColors(now: Long) {
        if (now < activityRefreshAt) return
        activityColors = HaloFusionMath.activityColors(
            HaloEventStore.snapshot.value.tasks,
            HaloEventStore.flow.value,
            haloConfig,
            now,
            themeAccent = haloThemeAccent.toLong() and 0xFFFFFFFFL,
        )
        activityRefreshAt = now + ACTIVITY_REFRESH_MS
    }

    /** Кольцу нужен новый кадр: поток, задача или затухание перехода. */
    private fun haloMoving(
        task: HaloTask?,
        effect: HaloEffect?,
        wasFinishing: Boolean,
        now: Long,
        motionEnabled: Boolean,
    ): Boolean {
        val ambient = flowFocus
        val active = when {
            ambient != null -> keepFlowActive(ambient, now, motionEnabled)
            task != null && effect != null -> keepHaloActive(task, effect, now, motionEnabled)
            else -> wasFinishing && orbitVisibleFraction() > 0f
        }
        val blending = motionEnabled && haloVisual != null && orbitVisibleFraction() > 0f &&
            haloFusion.blending(now) && state != IslandState.EXPANDED
        return active || blending
    }

    /** Переход ещё идёт: экосбережение не имеет права его обрывать. */
    private fun haloTransitional(wasFinishing: Boolean): Boolean =
        haloFrame.handoff < 1f || haloFrame.pulse > 0f || wasFinishing

    private fun updateTransferClock(transfer: HaloTask?, now: Long) {
        val key = transfer?.let { it.id to it.startedAtMillis }
        if (selectedTransfer != key) {
            selectedTransfer = key
            selectedTransferAt = now
        }
    }

    private fun updateFlowFocus(transfer: HaloTask?, now: Long) {
        val completion = HaloEventStore.completion.value
        val finishing = haloCompletion != null || (completion != null && isRecentHaloCompletion(completion))
        val snapshot = HaloEventStore.flow.value
        val critical = isCriticalPill()
        val next = if (critical) null else HaloFlowPolicy.select(snapshot, haloConfig, now, noticeCache)
        val pinned = isTransferPinned(transfer)
        sceneOwner = HaloScenePolicy.select(
            transfer, next, haloConfig.ownerPriority, now,
            transferPinned = pinned, critical = critical, completion = finishing, idle = haloConfig.idleLight,
        )
        ownerWakeAt = ownerWakeDeadline(critical, transfer, next, now)
        if (sceneOwner == HaloSceneOwner.FLOW && transfer != null && now >= haloStallDeadline(transfer)) {
            HaloEventStore.markStalled(now)
        }
        val mayExit = canAmbientExit(critical, transfer, finishing, next)
        flowExit = if (mayExit) ambientExit(now) else null
        flowFocus = if (sceneOwner == HaloSceneOwner.FLOW) next else flowExit
        if (flowExit != null) sceneOwner = HaloSceneOwner.FLOW
    }

    private fun isTransferPinned(transfer: HaloTask?): Boolean =
        transfer != null && (
            HaloEventStore.snapshot.value.selectedId == transfer.id ||
                (haloConfig.ownerPriority != HaloOwnerPriority.MUSIC_FIRST &&
                    state == IslandState.COLLAPSED && content.transfer?.notificationKey == transfer.id &&
                    haloConfig.transferFromPill && haloConfig.untilTransferEnd)
            )

    private fun ownerWakeDeadline(critical: Boolean, transfer: HaloTask?, next: HaloFlowFocus?, now: Long): Long {
        if (critical) return Long.MAX_VALUE
        val snapshot = HaloEventStore.flow.value
        val reminder = if (haloConfig.ownerPriority != HaloOwnerPriority.TRANSFERS_FIRST || transfer == null) {
            HaloFlowPolicy.nextReminderWake(snapshot, haloConfig, now, noticeCache)
        } else {
            Long.MAX_VALUE
        }
        val enter = next?.enterAt?.takeIf { it > now } ?: Long.MAX_VALUE
        val stall = transfer?.let(::haloStallDeadline)?.takeIf { it > now } ?: Long.MAX_VALUE
        return minOf(reminder, enter, stall)
    }

    private fun canAmbientExit(
        critical: Boolean,
        transfer: HaloTask?,
        finishing: Boolean,
        next: HaloFlowFocus?,
    ): Boolean =
        !critical && transfer == null && !finishing && next == null && haloConfig.flow.enabled

    private fun ambientExit(now: Long): HaloFlowFocus? {
        flowExit?.let { return it.takeIf { now < it.expiresAt + HaloTimeline.EXIT_MS } }
        return flowFocus?.takeIf { it.task.kind != HaloEventKind.MESSAGE && haloFrame.visible }
            ?.copy(expiresAt = now, decoration = false, dynamicProgress = false)
    }

    private fun isCriticalPill(): Boolean {
        val alarm = state != IslandState.HIDDEN && (content.kind == AlertCatalog.ALARM_RINGING.kind ||
            content.kind?.id == "ongoing_call")
        return alarm || HaloEventStore.flow.value.activeCalls.isNotEmpty()
    }

    private fun matchesPill(task: HaloTask): Boolean =
        when (task.kind) {
            HaloEventKind.MEDIA -> compactContent.kind == AlertCatalog.MEDIA.kind
            HaloEventKind.BATTERY -> compactContent.kind == AlertCatalog.CHARGING_STARTED.kind
            HaloEventKind.MESSAGE -> false
            else -> compactContent.transfer?.notificationKey == task.id
        }

    private fun updateHaloFocus(task: HaloTask?, now: Long) {
        val previousTask = haloTask
        val pending = HaloEventStore.completion.value
        if (task?.id != previousTask?.id || task?.startedAtMillis != previousTask?.startedAtMillis) {
            haloShownAtMs = if (sceneOwner == HaloSceneOwner.TRANSFER) selectedTransferAt else now
            haloCompletion = if (task == null && sceneOwner == HaloSceneOwner.COMPLETION)
                pending?.takeIf(::isRecentHaloCompletion) else null
            presentedHaloTask = null
        }
        if (sceneOwner == HaloSceneOwner.TRANSFER) haloShownAtMs = selectedTransferAt
        haloTask = task
        if (pending != null) HaloEventStore.dismissCompletion(pending)
    }

    @Suppress("CyclomaticComplexMethod") // Кадр Halo: очередь источника, переход и затухание.
    private fun updateHaloFrame(now: Long, motionEnabled: Boolean): HaloEffect? {
        val task = haloTask
        val completion = haloCompletion?.takeIf { haloConfig.allows(it.task.sourcePackage, it.task.kind) }
        val style = haloMorphStyle()
        haloFrame = flowFocus?.frame(now, style, motionEnabled, haloConfig.flow.fusionTransition) ?: HaloTimeline.state(
            task = task,
            config = haloConfig,
            shownAtMillis = haloShownAtMs,
            finishedAtMillis = completion?.atMillis,
            finishedStatus = completion?.task?.status,
            nowMillis = now,
            finishedProgress = completion?.task?.progress,
            animate = motionEnabled,
            handoffMillis = style.fadeMillis,
            transition = haloConfig.flow.fusionTransition,
        )
        val paintTask = task ?: completion?.task
        val effect = paintTask?.let { haloConfig.effectFor(it.sourcePackage, HaloEventPolicy.slotOf(it)) }
        val shouldDraw = haloFrame.visible && !isCriticalPill()
        haloVisual = if (sceneOwner == HaloSceneOwner.IDLE && !isCriticalPill()) {
            idleHaloVisual(now, motionEnabled)
        } else if (shouldDraw && paintTask != null && effect != null) {
            createHaloVisual(
                paintTask,
                effect,
                now,
                motionEnabled,
            )?.let { haloFusion.blend(it, now, motionEnabled && !haloFrame.failed && orbitVisibleFraction() > 0f) }
        } else {
            null
        }
        haloVisual = haloVisual?.let { visual ->
            val reminder = secondaryReminder
            if (reminder != null && reminder.strength > 0f && !isCriticalPill()) {
                val colors = noticeCache.colors(reminder.notice)
                    ?: haloThemeSpectrum.map { it.toLong() }.takeIf { it.size >= 2 }
                    ?: listOf(haloThemeAccent.toLong(), (haloThemeSecondary ?: haloThemeAccent).toLong())
                // No change to owner, progress, or hit target. Only the palette flashes.
                val blend = reminder.strength
                fun mix(from: Int, to: Long): Int {
                    val target = to.toInt()
                    fun channel(a: Int, b: Int) = (a + (b - a) * blend).toInt().coerceIn(0, MAX_ALPHA)
                    return android.graphics.Color.rgb(
                        channel(android.graphics.Color.red(from), android.graphics.Color.red(target)),
                        channel(android.graphics.Color.green(from), android.graphics.Color.green(target)),
                        channel(android.graphics.Color.blue(from), android.graphics.Color.blue(target)),
                    )
                }
                visual.copy(
                    primaryColor = mix(visual.primaryColor, colors.first()),
                    secondaryColor = mix(visual.secondaryColor, colors.last()),
                    middleColor = colors.getOrNull(1)?.takeIf { colors.size >= MIDDLE_COLOR_MIN }
                        ?.let { mix(visual.middleColor ?: visual.primaryColor, it) },
                    fourthColor = colors.getOrNull(2)?.takeIf { colors.size >= FOURTH_COLOR_MIN }
                        ?.let { mix(visual.fourthColor ?: visual.secondaryColor, it) },
                    studio = null, noticeDots = noticeDots,
                )
            } else visual.copy(noticeDots = noticeDots)
        }
        if (!haloFrame.visible) haloCompletion = null
        if (task != null && haloVisual != null && orbitVisibleFraction() > 0f) presentedHaloTask = task
        return effect
    }

    /** A static decorative circle, not a synthetic notification or fake 100% progress. */
    private fun idleHaloVisual(now: Long, motionEnabled: Boolean): HaloVisual? {
        val anchor = geometry ?: return null
        val visual = HaloVisual.of(
            geometry = anchor,
            config = haloConfig,
            progress = null,
            phase = 0f,
            effect = haloConfig.effect.copy(fusionEffect = HaloFusionEffect.PRECISION,
                colorMotion = HaloColorMotion.STATIC),
            style = HaloRingStyle(
                opacity = 0.38f,
                trackAlphaFraction = 0f,
                animateWave = false,
                showIndeterminate = false,
                notificationIndicator = true,
                themeAccent = haloThemeAccent,
                themeSecondary = haloThemeSecondary,
                themeSpectrum = haloThemeSpectrum,
                coralTide = haloCoralTide,
                studio = collapsedStyle.dualTone?.studio,
            ),
        )
        return visual.takeIf { it.radiusPx > 0f && it.arcAlpha > 0f }
            ?.let { haloFusion.blend(it, now, motionEnabled && orbitVisibleFraction() > 0f) }
    }

    private fun syncHaloBlocker(wasTouchable: Boolean, previousId: String?) {
        val needsNewBounds = canTapHalo() && (haloZone == null || previousId != haloTask?.id)
        if (wasTouchable != canTapHalo() || needsNewBounds) {
            syncBlocker()
        }
    }

    private fun isRecentHaloCompletion(completion: HaloCompletion): Boolean {
        val seen = presentedHaloTask?.takeIf { haloFrame.visible } ?: return false
        val task = completion.task
        return task.id == seen.id && task.startedAtMillis == seen.startedAtMillis &&
            haloConfig.allows(task.sourcePackage, task.kind)
    }

    private fun createHaloVisual(task: HaloTask, effect: HaloEffect, now: Long, motionEnabled: Boolean): HaloVisual? {
        val anchor = geometry ?: return null
        val colors = HaloPalettePolicy.sourceColors(task, effect, haloConfig)
        val visualConfig = HaloPalettePolicy.paletteFor(task, haloConfig, flowFocus?.noticeKind)
        val canDecorate = canDecorateHalo(now, motionEnabled)
        return HaloVisual.of(
            geometry = anchor,
            config = visualConfig,
            progress = haloFrame.progress,
            phase = haloFusion.phaseAt(now, effect.periodMillis, canDecorate),
            effect = effect,
            style = haloRingStyle(task, effect, colors, canDecorate),
        ).copy(pulse = haloFrame.pulse, activityColors = activityColors)
            .takeIf { it.radiusPx > 0f && it.arcAlpha > 0f }
    }

    private fun canDecorateHalo(now: Long, motionEnabled: Boolean): Boolean {
        val decoration = flowFocus?.decoration != false
        return motionEnabled && orbitVisibleFraction() > 0f &&
            (decoration || flowFocus?.noticePulseActive(now) == true) && !haloFrame.dimmed
    }

    private fun haloRingStyle(
        task: HaloTask,
        effect: HaloEffect,
        colors: Pair<Int?, Int?>,
        canDecorate: Boolean,
    ): HaloRingStyle {
        val failed = haloFrame.failed
        return HaloRingStyle(
            primaryColor = colors.first,
            secondaryColor = colors.second,
            opacity = haloFrame.alpha,
            trackAlphaFraction = haloTrackAlpha(task, SystemClock.elapsedRealtime()),
            animateWave = canDecorate,
            showIndeterminate = haloFrame.indeterminate,
            segmentCount = if (effect.kind == HaloEffectKind.MULTI_APP_SEGMENTS) {
                HaloEventStore.snapshot.value.tasks.count(haloConfig::showsRingFor)
            } else {
                0
            },
            themeAccent = haloThemeAccent,
            themeSecondary = haloThemeSecondary,
            themeSpectrum = haloThemeSpectrum,
            studio = collapsedStyle.dualTone?.studio?.takeUnless { failed },
            coralTide = haloCoralTide,
            notificationIndicator = task.kind == HaloEventKind.MESSAGE,
        )
    }

    private fun haloTrackAlpha(task: HaloTask, now: Long): Float {
        val ambient = flowFocus
        if (task.kind == HaloEventKind.MESSAGE || (ambient?.showIndeterminate == false && haloFrame.progress == null)) {
            return HALO_AMBIENT_TRACK
        }
        val notice = HaloEventStore.flow.value.notice
        val age = notice?.let { now - it.atMillis } ?: Long.MAX_VALUE
        val activity = haloConfig.flow.enabled && haloConfig.flow.notificationAccent &&
            notice != null && haloConfig.allows(notice.packageName, HaloEventKind.MESSAGE)
        return if (activity && age in 0L until HaloFlowPolicy.NOTICE_MS) {
            HALO_STANDARD_TRACK + HALO_NOTICE_TRACK * (1f - age.toFloat() / HaloFlowPolicy.NOTICE_MS)
        } else {
            HALO_STANDARD_TRACK
        }
    }

    private fun keepFlowActive(flow: HaloFlowFocus, now: Long, motion: Boolean): Boolean {
        val style = haloMorphStyle()
        val phase = flow.phase(now, state == IslandState.EXPANDED, style)
        val exiting = phase == HaloPresentationPhase.EXIT && haloFrame.visible
        val transitional = phase == HaloPresentationPhase.HANDOFF || exiting
        val live = !haloFrame.dimmed && (flow.decoration || flow.dynamicProgress)
        val noticeAnimating = flow.noticePulseActive(now)
        // The 20-minute reminder must not keep the display at 60 fps:
        // draw only the 2.4s beat, then wake for the next 10s cycle.
        val decorVisible = haloVisual != null && (live || noticeAnimating)
        val moving = motion && orbitVisibleFraction() > 0f && state != IslandState.EXPANDED &&
            (transitional || decorVisible)
        if (!moving) {
            val refreshAt = flowRefreshDeadline(flow, now)
            val seedEnds = if (phase == HaloPresentationPhase.SEED) flow.task.startedAtMillis + HaloFlowPolicy.SEED_MS
                else Long.MAX_VALUE
            scheduleHaloWake(
                now, minOf(refreshAt, seedEnds, flow.nextNoticePulse(now)),
                flow.enterAt, flow.expiresAt,
            )
        }
        return moving
    }

    private fun flowRefreshDeadline(flow: HaloFlowFocus, now: Long): Long {
        val animating = flow.dynamicProgress && haloVisual != null && orbitVisibleFraction() > 0f
        return if (animating) now + FLOW_REDUCED_TICK_MS else Long.MAX_VALUE
    }

    private fun keepHaloActive(task: HaloTask, effect: HaloEffect, now: Long, motionEnabled: Boolean): Boolean {
        val stallAt = haloStallDeadline(task)
        if (now >= stallAt) {
            HaloEventStore.markStalled(now)
            return true
        }
        val enter = haloShownAtMs + if (haloConfig.transferFromPill) haloConfig.pillDurationClampedMs else 0
        val settled = enter + if (motionEnabled) haloMorphStyle().fadeMillis else 0
        val exit = if (haloConfig.untilTransferEnd) Long.MAX_VALUE else settled + HaloTimeline.BRIEF_HOLD_MS
        val animateDecor = !haloFrame.dimmed && (haloFrame.indeterminate || effect.animates)
        val inTransition = now in enter until settled
        val animateRing = haloVisual != null && (animateDecor || now >= exit)
        val canAnimateRing = motionEnabled && orbitVisibleFraction() > 0f && state != IslandState.EXPANDED
        val needsFrames = canAnimateRing && (inTransition || animateRing)
        if (!needsFrames) scheduleHaloWake(now, transferWakeDeadline(now, stallAt), enter, exit)
        return needsFrames
    }

    private fun transferWakeDeadline(now: Long, stallAt: Long): Long {
        val noticeEnd = HaloEventStore.flow.value.notice?.atMillis
            ?.plus(haloConfig.flow.noticeDurationMs) ?: return stallAt
        return if (noticeEnd > now) minOf(stallAt, noticeEnd) else stallAt
    }

    private fun haloStallDeadline(task: HaloTask): Long =
        when (task.status) {
            HaloStatus.RUNNING, HaloStatus.STARTING -> task.lastSourceUpdateMillis + HaloEventStore.STALE_AFTER_MS
            else -> Long.MAX_VALUE
        }

    private fun scheduleHaloWake(now: Long, stallAt: Long, enter: Long, exit: Long) {
        val multiActivity = haloConfig.multiActivity && haloVisual != null && orbitVisibleFraction() > 0f
        val wakeAt = HaloWakePolicy.nextWake(now, stallAt, ownerWakeAt, enter, exit, multiActivity)
        host.canvasView.removeCallbacks(haloWake)
        if (wakeAt != Long.MAX_VALUE) host.canvasView.postDelayed(haloWake, (wakeAt - now).coerceAtLeast(1L))
    }

    private fun renderCompanion(canvas: Canvas, currentGeometry: IslandGeometry) {
        val secondary = companionContent
        val isCompact = state == IslandState.COLLAPSED && motion.progress <= 0f
        if (secondary != null && isCompact && !pillReveal.isAnimating) {
            renderer.companion.render(
                canvas = canvas,
                geometry = currentGeometry,
                config = companionConfig,
                content = secondary.clock?.let { clock ->
                    secondary.copy(value = clock.displayAt(SystemClock.elapsedRealtime()))
                } ?: secondary,
                style = collapsedStyle,
                alpha = MAX_ALPHA,
                // The main shell itself changes width during exchange.
                // Anchor the little droplet to the ACTUAL rendered surface,
                // not the already-swapped final capsule width.
                pill = renderer.currentSurfaceBounds,
                reveal = companionReveal.fraction,
                attached = state != IslandState.EXPANDED,
                exchangeFrom = companionExchange.previousCompanion,
                exchangeProgress = companionExchange.fraction,
                backgroundBlur = host::requestCompanionSystemBlur,
            )
        }
    }

    companion object {
            const val ACTION_EXPAND = "island_expand"
        const val ACTION_COLLAPSE = "island_collapse"
        const val ACTION_NOTHING = "none"
        private const val MAX_ALPHA = 255
        private const val BAR_CYCLE_MS = 900L
        private const val CLOCK_TICK_MS = 1_000L
        private const val SPECTRUM_CYCLE_MS = 1_800L
        private const val SHEEN_CYCLE_MS = 2_400L
        private const val BARS_REVEAL_MIN = 0.99f
        private const val COLLAPSED_PROGRESS_MAX = 0.01f
        private const val STATIC_SHEEN = 0.5f
        private const val HALO_BRIDGE_ALPHA = 110f
        private const val HALO_RADIUS_DIVISOR = 2f
        private const val HALO_HANDOFF_TRIGGER = 0.08f
        private const val HALO_AMBIENT_TRACK = 0.62f
        private const val HALO_STANDARD_TRACK = 0.22f
        private const val HALO_NOTICE_TRACK = 0.25f
        private const val FLOW_REDUCED_TICK_MS = 1_000L


        /** Редкий тик, обновляющий позицию воспроизведения без постоянного цикла кадров. */
        private const val MEDIA_SAVER_TICK_MS = 1_000L

        /** Минимум цветов палитры, чтобы закрасить средний и четвёртый оттенок. */
        private const val MIDDLE_COLOR_MIN = 3
        private const val FOURTH_COLOR_MIN = 4


        /** Предел индикаторов уведомлений в ярлыке-точках. */

        private val NOTIFICATION_BODY_KINDS = setOf("notification", "message_telegram", "symphony_notices")

        /** Масштаб процентов для отладочного вывода доли. */
        private const val PERCENT_SCALE = 100f

        private val DEFAULT_CONTENT = IslandContent()
    }
}

/** Перемычка слияния живёт первые 40 % перехода. */
private const val HANDOFF_WINDOW = 0.40f

/** В режиме LIGHT_FLOW мост тоньше: он подсвечивается, а не заливается. */
private const val LIGHT_FLOW_STROKE = 0.65f

/** Ритм обновления активностей на внешнем рельсе. */
private const val ACTIVITY_REFRESH_MS = 500L
