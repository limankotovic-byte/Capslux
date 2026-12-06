package dev.kapsula.island.service.overlay

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.IslandGeometry
import dev.kapsula.island.core.render.IslandRenderStyle
import dev.kapsula.island.core.render.IslandTokens

/**
 * Хост трёх окон TYPE_ACCESSIBILITY_OVERLAY (04 §1):
 *  - **канва** — TRANSLUCENT, NOT_TOUCHABLE, рисует капсулу и карточку;
 *  - **блокировщик A** — малый, вокруг капсулы: тап → раскрытие;
 *  - **блокировщик B** — строго по прямоугольнику раскрытой карточки;
 *    скролл и тапы вне карточки идут сразу в приложение под оверлеем.
 *
 * Показ/скрытие канвы — через visibility + updateViewLayout, не remove/add (04 §5.3).
 * Выключенный блокировщик получает флаг NOT_TOUCHABLE; касания снаружи
 * локального окна B пропускаются системой благодаря NOT_TOUCH_MODAL.
 */
@Suppress("TooManyFunctions")
class OverlayHost(private val service: AccessibilityService) {

    interface Listener {
        fun onCapsuleTap()

        fun onOutsideTap()

        /** Жест на капсуле (04 §4.3); по умолчанию — как тап. Координаты — экранные. */
        fun onCapsuleGesture(
            gesture: GestureType,
            x: Float,
            y: Float,
        ) {
            if (gesture == GestureType.TAP) onCapsuleTap()
        }

        /**
         * Сырое касание по раскрытой карточке в экранных координатах.
         * @return true — жест забран карточкой (слайдер, чип, пустая область карточки).
         */
        fun onCardTouch(
            phase: IslandTouchView.Phase,
            x: Float,
            y: Float,
        ): Boolean = false
    }

    /** Поле ввода карточки поиска (05 §4.1, P-6): запрос и «Поиск» на клавиатуре. */
    interface SearchListener {
        fun onQueryChanged(text: String)

        fun onSubmit()
    }

    var listener: Listener? = null

    var drawBlock: ((Canvas) -> Unit)? = null

    private var searchField: SearchQueryView? = null
    private var widgetWindow: View? = null

    /** Размер окна виджета в dp, уже сообщённый провайдеру. */
    private var widgetSizeDp: Pair<Int, Int>? = null
    private var widgetParams: WindowManager.LayoutParams? = null

    private var systemGlass: SystemGlassController? = null
    private var canvas: IslandCanvasView? = null
    private var blockerA: IslandTouchView? = null
    private var blockerB: IslandTouchView? = null

    private lateinit var canvasParams: WindowManager.LayoutParams
    private var canvasVisible = false
    private lateinit var blockerAParams: WindowManager.LayoutParams
    private lateinit var blockerBParams: WindowManager.LayoutParams
    private var cardTouchBounds: CardTouchBounds? = null

    val isAttached: Boolean get() = canvas != null

    /** Канва для кадрового цикла; обязана существовать после [attach]. */
    val canvasView: IslandCanvasView
        get() = checkNotNull(canvas) { "OverlayHost не привязан: сначала attach()" }

    fun attach() {
        if (isAttached) return
        // В процессе должен быть один набор окон: служба доступности может
        // переподключиться и создать второй хост, а старые окна продолжают
        // перехватывать касания. Прежний набор снимаем здесь же.
        current?.takeIf { it !== this }?.detach()
        current = this
        val windowManager = windowManager()

        val canvasView = IslandCanvasView(service).also { it.visibility = View.INVISIBLE }
        val touchA = IslandTouchView(service)
        val touchB = IslandTouchView(service)
        canvasView.drawBlock = { frame -> this.drawBlock?.invoke(frame) }
        touchA.onGesture = { gesture, x, y -> listener?.onCapsuleGesture(gesture, x, y) }
        touchB.onTap = { listener?.onOutsideTap() }
        touchB.onOutside = { listener?.onOutsideTap() }
        touchB.onTouch = { phase, x, y -> listener?.onCardTouch(phase, x, y) ?: false }

        canvasParams = overlayParams(PixelFormat.TRANSLUCENT, MATCH_PARENT, MATCH_PARENT)
            .apply {
                flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
            }
        blockerAParams = overlayParams(PixelFormat.TRANSPARENT, 0, 0)
        // Do NOT create a fullscreen touch target even temporarily. Initially
        // disabled, and resized to the card before it can receive touches.
        blockerBParams = overlayParams(PixelFormat.TRANSPARENT, 0, 0)

        // Background-only windows must be inserted below the existing touch/canvas layers.
        systemGlass = SystemGlassController(service, windowManager, ::requestRender).also { it.prepare() }
        // Порядок z: A → B → канва; канва сверху для графики, но NOT_TOUCHABLE,
        // поэтому касания доходят до блокировщиков под ней.
        windowManager.addView(touchA, blockerAParams)
        windowManager.addView(touchB, blockerBParams)
        windowManager.addView(canvasView, canvasParams)

        canvas = canvasView
        canvasVisible = false
        blockerA = touchA
        blockerB = touchB
    }

    fun detach() {
        cancelDecorativeRender()
        systemGlass?.close()
        systemGlass = null
        hideSearchField()
        hideWidget()
        val windowManager = windowManager()
        // Обратный порядок добавлению.
        canvas?.let {
            it.onViewportChanged = null
            windowManager.removeView(it)
        }
        blockerB?.let(windowManager::removeView)
        blockerA?.let(windowManager::removeView)
        canvas = null
        blockerA = null
        blockerB = null
        cardTouchBounds = null
        if (current === this) current = null
    }

    /**
     * Позиционирует блокировщик A по нарисованной капсуле ([capsuleRect] учитывает контент:
     * значок и значение могут расширить капсулу за границы выреза).
     */
    fun updateGeometry(
        geometry: IslandGeometry,
        capsuleRect: RectF? = null,
        companion: RectF? = null,
        shortcut: RectF? = null,
    ) {
        val touchA = blockerA ?: return
        val inflate = (IslandTokens.TAP_INFLATE_DP * geometry.densityPxPerDp).toInt()
        val pill = capsuleRect ?: RectF(
            geometry.capsuleLeft.toFloat(),
            geometry.capsuleTop.toFloat(),
            geometry.capsuleRight.toFloat(),
            geometry.capsuleBottom.toFloat(),
        )
        var left = pill.left.toInt()
        var top = pill.top.toInt()
        var right = pill.right.toInt()
        var bottom = pill.bottom.toInt()
        // Вторая капсула рядом: зона касаний A покрывает обе (04 §2, 05 §4.1).
        if (companion != null) {
            left = minOf(left, companion.left.toInt())
            top = minOf(top, companion.top.toInt())
            right = maxOf(right, companion.right.toInt())
            bottom = maxOf(bottom, companion.bottom.toInt())
        }
        if (shortcut != null) {
            left = minOf(left, shortcut.left.toInt())
            top = minOf(top, shortcut.top.toInt())
            right = maxOf(right, shortcut.right.toInt())
            bottom = maxOf(bottom, shortcut.bottom.toInt())
        }
        val nextX = (left - inflate).coerceIn(0, geometry.screenWidthPx - 1)
        val nextY = (top - inflate).coerceIn(0, geometry.screenHeightPx - 1)
        val nextWidth = ((right + inflate).coerceAtMost(geometry.screenWidthPx) - nextX).coerceAtLeast(1)
        val nextHeight = ((bottom + inflate).coerceAtMost(geometry.screenHeightPx) - nextY).coerceAtLeast(1)
        val sameX = blockerAParams.x == nextX && blockerAParams.y == nextY
        val sameSize = blockerAParams.width == nextWidth && blockerAParams.height == nextHeight
        if (sameX && sameSize) return
        blockerAParams.x = nextX
        blockerAParams.y = nextY
        blockerAParams.width = nextWidth
        blockerAParams.height = nextHeight
        updateWindow(touchA, blockerAParams)
        requestRender()
    }

    /**
     * Shrink the interactive overlay window to the visible card. This is the
     * critical difference from a fullscreen transparent blocker: touch DOWN
     * outside these bounds is dispatched by Android directly to the app,
     * preserving that very first swipe instead of consuming it for dismissal.
     */
    fun updateCardTouchRegion(card: RectF?) {
        val touch = blockerB ?: return
        val region = card?.let {
            val density = service.resources.displayMetrics.density
            CardTouchBoundsCalculator.calculate(
                left = it.left,
                top = it.top,
                right = it.right,
                bottom = it.bottom,
                paddingPx = CARD_TOUCH_PADDING_DP * density,
                viewportWidth = canvas?.width?.takeIf { width -> width > 0 }
                    ?: service.resources.displayMetrics.widthPixels,
                viewportHeight = canvas?.height?.takeIf { height -> height > 0 }
                    ?: service.resources.displayMetrics.heightPixels,
            )
        }
        if (region == cardTouchBounds) return
        cardTouchBounds = region
        blockerBParams.x = region?.x ?: 0
        blockerBParams.y = region?.y ?: 0
        blockerBParams.width = region?.width ?: 0
        blockerBParams.height = region?.height ?: 0
        updateWindow(touch, blockerBParams)
    }

    val hasSearchField: Boolean get() = searchField != null

    /**
     * Показать поле ввода поверх строки запроса в карточке (05 §4.1, P-6).
     *
     * Окно фокусируемое (иначе не будет клавиатуры), но с `FLAG_NOT_TOUCH_MODAL`:
     * касания в пределах карточки достаются её блоку, а фон остаётся интерактивен.
     */
    fun showSearchField(
        rect: RectF,
        style: IslandRenderStyle,
        searchListener: SearchListener,
    ) {
        if (searchField != null) return
        val density = service.resources.displayMetrics.density
        val view =
            SearchQueryView(service).apply {
                applyStyle(style, density)
                onQueryChanged = searchListener::onQueryChanged
                onSubmit = searchListener::onSubmit
            }
        val params =
            overlayParams(PixelFormat.TRANSPARENT, rect.width().toInt(), rect.height().toInt()).apply {
                x = rect.left.toInt()
                y = rect.top.toInt()
                flags =
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                softInputMode =
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
            }
        windowManager().addView(view, params)
        searchField = view
        view.requestFocus()
        view.post { showKeyboard(view) }
    }

    fun hideSearchField() {
        val view = searchField ?: return
        searchField = null
        hideKeyboard(view)
        runCatching { windowManager().removeView(view) }
    }

    /**
     * Окно виджета на раскрытой карточке (05 §4.1, P-4).
     *
     * Виджет — настоящее представление провайдера (`AppWidgetHostView`), поэтому оно живёт
     * в своём окне 2032 поверх канвы: канва рисует только поверхность карточки, а касания
     * внутри области виджета достаются ему. Окно не фокусируемое: виджеты, которым нужен
     * ввод с клавиатуры, пока не поддерживаются (отмечено в `CHANGELOG.md`).
     */
    fun showWidget(
        view: View,
        rect: RectF,
    ) {
        val current = widgetWindow
        if (current === view) {
            positionWidget(rect)
            return
        }
        hideWidget()
        // Размер сообщаем до первого layout: провайдер выберет подходящую разметку.
        applyWidgetSize(view, rect)
        val params =
            overlayParams(PixelFormat.TRANSLUCENT, rect.width().toInt(), rect.height().toInt()).apply {
                x = rect.left.toInt()
                y = rect.top.toInt()
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            }
        windowManager().addView(view, params)
        widgetWindow = view
        widgetParams = params
    }

    /** Сдвинуть окно виджета, не пересоздавая его (например, после калибровки геометрии). */
    fun positionWidget(rect: RectF) {
        val view = widgetWindow ?: return
        val params = widgetParams ?: return
        applyWidgetSize(view, rect)
        params.x = rect.left.toInt()
        params.y = rect.top.toInt()
        params.width = rect.width().toInt()
        params.height = rect.height().toInt()
        runCatching { windowManager().updateViewLayout(view, params) }
    }

    fun hideWidget() {
        val view = widgetWindow ?: return
        widgetWindow = null
        widgetParams = null
        widgetSizeDp = null
        runCatching { windowManager().removeView(view) }
    }

    /**
     * Сообщить провайдеру реальный размер окна виджета (05 §4.1, P-4).
     *
     * Без `updateAppWidgetSize` провайдер строит разметку по своим минимальным
     * ячейкам: часть виджетов приходит в «узком» варианте и растягивается,
     * часть — обрезается. Размер в dp, как ждёт системный API.
     */
    private fun applyWidgetSize(view: View, rect: RectF) {
        val hostView = view as? AppWidgetHostView ?: return
        val density = view.resources.displayMetrics.density.takeIf { value -> value > 0f } ?: 1f
        val widthDp = (rect.width() / density).toInt()
        val heightDp = (rect.height() / density).toInt()
        if (widthDp <= 0 || heightDp <= 0 || widgetSizeDp == widthDp to heightDp) return
        widgetSizeDp = widthDp to heightDp
        val options =
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
            }
        runCatching { hostView.updateAppWidgetSize(options, widthDp, heightDp, widthDp, heightDp) }
    }

    fun setCanvasVisible(visible: Boolean) {
        val currentCanvas = canvas ?: return
        if (canvasVisible == visible) return
        canvasVisible = visible
        if (!visible) {
            cancelDecorativeRender()
            systemGlass?.clear()
        }
        currentCanvas.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        updateWindow(currentCanvas, canvasParams)
    }

    /**
     * Ждать подтверждения одиночного тапа (как в системном GestureDetector):
     * нужно, когда у пользователя назначено действие на двойное касание.
     */
    fun setConfirmSingleTap(enabled: Boolean, triple: Boolean = false) {
        blockerA?.let {
            if (it.confirmSingleTap != enabled || it.confirmTripleTap != triple) it.cancelGesture()
            it.confirmSingleTap = enabled
            it.confirmTripleTap = triple
        }
    }

    fun cancelCapsuleGestures() {
        blockerA?.cancelGesture()
    }

    /** Малый ловец капсулы и локальная интерактивная область карточки. */
    enum class Blocker {
        AROUND_CAPSULE,
        /** Legacy enum name: its window is now card-sized, NEVER fullscreen. */
        FULLSCREEN,
    }

    fun setBlockerEnabled(
        blocker: Blocker,
        enabled: Boolean,
    ) {
        val (view, params) = when (blocker) {
            Blocker.AROUND_CAPSULE -> blockerA to blockerAParams
            Blocker.FULLSCREEN -> blockerB to blockerBParams
        }
        view ?: return
        val flags = blockerFlags(enabled) or if (blocker == Blocker.FULLSCREEN && enabled) {
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        } else 0
        if (params.flags == flags) return
        if (!enabled) view.cancelGesture()
        params.flags = flags
        updateWindow(view, params)
    }

    internal fun beginSystemBlurFrame(enabled: Boolean, radiusPx: Int, width: Int, height: Int) {
        systemGlass?.beginFrame(enabled && canvasVisible, radiusPx, width, height)
    }

    internal fun requestMainSystemBlur(bounds: RectF, radius: Float): Boolean =
        systemGlass?.request(bounds, radius, secondary = false) == true

    internal fun requestCompanionSystemBlur(bounds: RectF, radius: Float): Boolean =
        systemGlass?.request(bounds, radius, secondary = true) == true

    internal fun endSystemBlurFrame() { systemGlass?.endFrame() }

    internal fun clearSystemBlur() { systemGlass?.clear() }

    fun requestRender() {
        canvas?.invalidate()
    }

    private val decorativeWake = Runnable { if (canvasVisible) canvas?.invalidate() }

    fun requestDecorativeRender(delayMs: Long) {
        val view = canvas ?: return
        view.removeCallbacks(decorativeWake)
        val viewReady = canvasVisible && view.isShown && view.isAttachedToWindow
        val interactive = service.getSystemService(android.os.PowerManager::class.java)?.isInteractive == true
        if (viewReady && interactive) {
            view.postDelayed(decorativeWake, delayMs)
        }
    }

    fun cancelDecorativeRender() { canvas?.removeCallbacks(decorativeWake) }

    fun isKeyguardLocked(): Boolean = service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    fun haptic() {
        val vibrator = service.getSystemService(Vibrator::class.java) ?: return
        if (!vibrator.hasVibrator()) return
        runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(HAPTIC_MS, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun showKeyboard(view: View) {
        val manager = service.getSystemService(InputMethodManager::class.java) ?: return
        manager.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard(view: View) {
        val manager = service.getSystemService(InputMethodManager::class.java) ?: return
        manager.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun blockerFlags(enabled: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!enabled) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return flags
    }

    private fun overlayParams(
        format: Int,
        width: Int,
        height: Int,
    ): WindowManager.LayoutParams = WindowManager.LayoutParams().apply {
        type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        this.format = format
        this.width = width
        this.height = height
        gravity = Gravity.START or Gravity.TOP
        flags = blockerFlags(enabled = false)
        setFitInsetsTypes(0)
        windowAnimations = WINDOW_ANIMATIONS_NONE
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    private fun updateWindow(view: View, params: WindowManager.LayoutParams) {
        windowManager().updateViewLayout(view, params)
    }

    private fun windowManager(): WindowManager =
        service.getSystemService(WindowManager::class.java)
            ?: error("WindowManager недоступен у AccessibilityService")

    private companion object {
        /** Единственный набор окон оверлея в процессе (см. [attach]). */
        var current: OverlayHost? = null

        const val WINDOW_ANIMATIONS_NONE = 0
        const val HAPTIC_MS = 12L
        const val CARD_TOUCH_PADDING_DP = 1f
        const val MATCH_PARENT = WindowManager.LayoutParams.MATCH_PARENT
    }
}
