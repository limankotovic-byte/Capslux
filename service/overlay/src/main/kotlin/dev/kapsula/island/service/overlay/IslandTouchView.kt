package dev.kapsula.island.service.overlay

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import dev.kapsula.island.core.model.GestureType
import kotlin.math.abs

/**
 * Прозрачный ловец касаний (блокировщики A/B, 04 §1).
 *
 * Два режима:
 *  - **A** (капсула) — распознаёт жесты 04 §4.3 и отдаёт их в [onGesture];
 *  - **B** (раскрытая карточка) — отдаёт сырой поток в [onTouch] в координатах экрана,
 *    чтобы движок сам решал, попал ли палец в слайдер или чип. Если движок не взял
 *    жест, срабатывает обычный тап по свободному участку внутри окна карточки.
 *
 * Касания потребляются только ВНУТРИ окон капсулы и карточки.
 * Всё снаружи их границ Android отправляет в приложение под оверлеем.
 */
class IslandTouchView(context: Context) : View(context) {

    enum class Phase { DOWN, MOVE, UP, CANCEL }

    /** Тап внутри карточки без действия. */
    var onOutside: (() -> Unit)? = null

    /** Тап без разбора жестов — используется блокировщиком B (сворачивание). */
    var onTap: (() -> Unit)? = null

    /** Жесты капсулы (04 §4.3): касание, двойное, долгое, смахивания + экранные координаты. */
    var onGesture: ((GestureType, Float, Float) -> Unit)? = null

    /**
     * Сырой поток касаний для раскрытой карточки. Координаты — экранные (rawX/rawY).
     * true — жест забран движком (слайдер/чип), дальше тап не распознаётся.
     */
    var onTouch: ((Phase, Float, Float) -> Boolean)? = null

    /**
     * Ждать подтверждения тапа (≈300 мс), чтобы отличить его от двойного.
     * Включается, когда у пользователя назначено действие на двойное касание.
     */
    var confirmSingleTap: Boolean = false
    var confirmTripleTap: Boolean = false

    private val touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong()

    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var longPressFired = false
    private val taps = TapSequence(
        ViewConfiguration.getDoubleTapTimeout().toLong(),
        ViewConfiguration.get(context).scaledDoubleTapSlop,
    )
    private var lastX = 0f
    private var lastY = 0f
    private var streamActive = false

    private val longPressRunnable = Runnable {
        if (!moved && !streamActive) {
            clearTapSequence()
            longPressFired = true
            onGesture?.invoke(GestureType.LONG_PRESS, lastX, lastY)
        }
    }

    private val pendingTapRunnable = Runnable { taps.confirm()?.let(::emitTapResult) }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            // Sent separately from the same tap received by the underlying app.
            // Do not run gesture recognition or swallow its initial DOWN.
            onOutside?.invoke()
            return false
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                onTouch?.invoke(Phase.CANCEL, event.rawX, event.rawY)
                cancelGesture()
            }
            else -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    taps.begin(SystemClock.uptimeMillis(), event.rawX, event.rawY)?.let(::emitTapResult)
                    cancelPendingTap()
                }
                // Касание, забранное карточкой, не должно превращаться в тап «вне острова».
                val consumedBefore = streamActive
                dispatchStream(event)
                dispatchGestures(event, consumedBefore)
            }
        }
        return true
    }

    private fun dispatchStream(event: MotionEvent) {
        val stream = onTouch ?: return
        val phase = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> Phase.DOWN
            MotionEvent.ACTION_MOVE -> Phase.MOVE
            MotionEvent.ACTION_UP -> Phase.UP
            MotionEvent.ACTION_CANCEL -> Phase.CANCEL
            else -> return
        }
        val consumed = stream(phase, event.rawX, event.rawY)
        if (phase == Phase.DOWN) streamActive = consumed
        if (phase == Phase.UP || phase == Phase.CANCEL) streamActive = false
    }

    private fun dispatchGestures(
        event: MotionEvent,
        consumedBefore: Boolean,
    ) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastX = event.rawX
                lastY = event.rawY
                moved = false
                longPressFired = false
                if (!streamActive) postDelayed(longPressRunnable, longPressTimeoutMs)
            }

            MotionEvent.ACTION_MOVE -> {
                if (abs(event.rawX - downX) > touchSlopPx || abs(event.rawY - downY) > touchSlopPx) {
                    moved = true
                    clearTapSequence()
                    removeCallbacks(longPressRunnable)
                }
            }

            MotionEvent.ACTION_UP -> finishGesture(event, consumedBefore)

            MotionEvent.ACTION_CANCEL -> cancelGesture()
        }
    }

    @Suppress("ReturnCount")
    private fun finishGesture(
        event: MotionEvent,
        consumedBefore: Boolean,
    ) {
        removeCallbacks(longPressRunnable)
        if (consumedBefore || streamActive || longPressFired) {
            clearTapSequence()
            return
        }
        lastX = event.rawX
        lastY = event.rawY
        val dx = event.rawX - downX
        val dy = event.rawY - downY
        val swipe = swipeGesture(dx, dy)
        if (swipe != null) {
            clearTapSequence()
            onGesture?.invoke(swipe, downX, downY)
            return
        }
        if (moved) {
            clearTapSequence()
            return
        }
        val maxTaps = when {
            confirmTripleTap -> TRIPLE_TAP_COUNT
            confirmSingleTap -> 2
            else -> 1
        }
        val result = taps.record(SystemClock.uptimeMillis(), lastX, lastY, maxTaps)
        if (result != null) emitTapResult(result)
        else postDelayed(pendingTapRunnable, doubleTapWindowMs)
    }

    internal fun cancelGesture() {
        removeCallbacks(longPressRunnable)
        clearTapSequence()
        streamActive = false
        moved = true
        longPressFired = true
    }

    private fun emitTapResult(result: TapSequence.Result) {
        cancelPendingTap()
        val gesture = when (result.count) {
            1 -> GestureType.TAP
            2 -> GestureType.DOUBLE_TAP
            else -> GestureType.TRIPLE_TAP
        }
        val handler = onGesture
        if (handler != null) handler(gesture, result.x, result.y) else onTap?.invoke()
    }

    private fun swipeGesture(
        dx: Float,
        dy: Float,
    ): GestureType? {
        val horizontal = abs(dx) >= swipeThresholdPx && abs(dx) > abs(dy)
        val vertical = dy >= swipeThresholdPx && dy > abs(dx)
        return when {
            horizontal && dx < 0 -> GestureType.SWIPE_LEFT
            horizontal -> GestureType.SWIPE_RIGHT
            vertical -> GestureType.SWIPE_DOWN
            else -> null
        }
    }

    private fun clearTapSequence() {
        cancelPendingTap()
        taps.cancel()
    }

    override fun onDetachedFromWindow() {
        cancelGesture()
        super.onDetachedFromWindow()
    }

    private fun cancelPendingTap() {
        removeCallbacks(pendingTapRunnable)
    }

    /** Порог свайпа: заметно больше служебного slop-а, чтобы тап не считался свайпом. */
    private val swipeThresholdPx: Float get() = touchSlopPx * SWIPE_SLOP_FACTOR

    /** Окно двойного касания берём у системы: как в системном распознавателе жестов. */
    private val doubleTapWindowMs: Long get() = ViewConfiguration.getDoubleTapTimeout().toLong()

    private companion object {
        const val SWIPE_SLOP_FACTOR = 2.5f
        const val TRIPLE_TAP_COUNT = 3
    }
}
