package dev.kapsula.island.service.overlay

import android.os.SystemClock
import android.view.View

/**
 * Кадровый цикл движения (04 §5.2): View.postOnAnimation + дельты
 * SystemClock.uptimeMillis(). Пока колбэк возвращает true, кадры продолжаются.
 */
class AnimatorEngine(private val view: View) {

    private var running = false
    private var frame: Runnable? = null

    fun startIfIdle(tick: (nowMs: Long) -> Boolean) {
        if (!running) start(tick)
    }

    fun start(tick: (nowMs: Long) -> Boolean) {
        cancel()
        val loop = object : Runnable {
            override fun run() {
                if (!running || frame !== this) return
                val keepRunning = tick(SystemClock.uptimeMillis())
                if (frame !== this) return // callback мог запустить другую анимацию
                if (keepRunning) {
                    view.postOnAnimation(this)
                } else {
                    running = false
                    frame = null
                }
            }
        }
        frame = loop
        running = true
        view.postOnAnimation(loop)
    }

    fun cancel() {
        running = false
        frame?.let(view::removeCallbacks)
        frame = null
    }
}
