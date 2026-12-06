package dev.kapsula.island.service.overlay

import android.accessibilityservice.AccessibilityService
import android.app.Dialog
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import dev.kapsula.island.core.common.log.DiagnosticEvent
import dev.kapsula.island.core.common.log.SafeDiagnostics
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import java.util.function.Consumer
import kotlin.math.abs

/**
 * Experimental public Window API, not FLAG_BLUR_BEHIND (which blurs the whole display).
 * Separate floating windows are inserted BEFORE the canvas, so the actual glyphs and touch
 * windows stay above the blur. Each window is non-focusable and non-touchable.
 *
 * Window mutations are on the main thread outside Canvas.onDraw. A conservative tint stays
 * readable while the rounded window moves. Android does not confirm rendered blur pixels.
 */
@Suppress("MagicNumber", "TooManyFunctions")
internal class SystemGlassController(
    private val service: AccessibilityService,
    private val manager: WindowManager,
    private val invalidate: () -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val main = Slot("main")
    private val companion = Slot("companion")
    private var available = false
    private var closed = false
    private var registered = false
    private var frameEnabled = false
    private var width = 0
    private var height = 0
    private var radius = 0
    private var frameMain: SystemBlurRegion? = null
    private var frameCompanion: SystemBlurRegion? = null
    private var queuedMain: SystemBlurRegion? = null
    private var queuedCompanion: SystemBlurRegion? = null
    private var posted = false
    private val applyQueued = Runnable {
        posted = false
        if (!closed) {
            main.apply(if (available) queuedMain else null)
            companion.apply(if (available) queuedCompanion else null)
        }
    }
    private val listener = Consumer<Boolean> { enabled ->
        if (!closed && available != enabled) {
            available = enabled
            Log.i(TAG, "Cross-window blur enabled=$enabled")
            if (!enabled) {
                SafeDiagnostics.record(DiagnosticEvent.GLASS_PLATFORM_UNAVAILABLE)
                clear()
            }
            invalidate()
        }
    }

    /** Keep the same z-order on runtime theme changes; the two tiny windows start hidden. */
    fun prepare() {
        available = runCatching { manager.isCrossWindowBlurEnabled }.getOrDefault(false)
        if (!available) SafeDiagnostics.record(DiagnosticEvent.GLASS_PLATFORM_UNAVAILABLE)
        main.prepare()
        companion.prepare()
        registered = runCatching {
            manager.addCrossWindowBlurEnabledListener(service.mainExecutor, listener)
        }.isSuccess
        Log.i(TAG, "Prepared system glass: platform=$available")
    }

    fun beginFrame(enabled: Boolean, radiusPx: Int, viewportWidth: Int, viewportHeight: Int) {
        frameEnabled = enabled && available && !closed && radiusPx > 0
        radius = radiusPx
        width = viewportWidth
        height = viewportHeight
        frameMain = null
        frameCompanion = null
    }

    fun request(bounds: RectF, corner: Float, secondary: Boolean): Boolean {
        if (!frameEnabled) return false
        val region = SystemBlurRegion.from(
            bounds.left, bounds.top, bounds.right, bounds.bottom, corner, radius, width, height,
        )
        val slot = if (secondary) companion else main
        val accepted = region != null && slot.usable
        if (accepted && region != null) {
            if (secondary) frameCompanion = region else frameMain = region
        }
        // The renderer keeps a readable tint even during the compositor's first frame.
        return accepted
    }

    fun endFrame() {
        if (closed) return
        if (queuedMain == frameMain && queuedCompanion == frameCompanion) return
        queuedMain = frameMain
        queuedCompanion = frameCompanion
        if (!posted) {
            posted = true
            handler.post(applyQueued)
        }
    }

    /** Called outside draw on hide, configuration changes, or material changes. */
    fun clear() {
        frameEnabled = false
        frameMain = null
        frameCompanion = null
        queuedMain = null
        queuedCompanion = null
        handler.removeCallbacks(applyQueued)
        posted = false
        main.apply(null)
        companion.apply(null)
    }

    fun close() {
        if (closed) return
        clear()
        closed = true
        if (registered) runCatching { manager.removeCrossWindowBlurEnabledListener(listener) }
        main.close()
        companion.close()
    }

    private inner class Slot(private val name: String) {
        private var dialog: Dialog? = null
        private var target: SystemBlurRegion? = null
        private var generation = 0
        val usable: Boolean get() = dialog != null

        fun prepare() {
            var candidate: Dialog? = null
            try {
                val created = Dialog(service, dev.kapsula.island.service.overlay.R.style.KapsluxSystemGlassWindow)
                candidate = created
                created.requestWindowFeature(Window.FEATURE_NO_TITLE)
                created.setCancelable(false)
                val window = checkNotNull(created.window)
                window.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
                window.setDecorFitsSystemWindows(false)
                window.setBackgroundDrawable(background(0))
                window.setBackgroundBlurRadius(0)
                window.attributes = window.attributes.apply {
                    format = PixelFormat.TRANSLUCENT
                    gravity = Gravity.TOP or Gravity.LEFT
                    width = 1
                    height = 1
                    x = 0
                    y = 0
                    flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                    dimAmount = 0f
                    windowAnimations = 0
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    setFitInsetsTypes(0)
                    setTitle("Kapslux system glass " + name)
                }
                // Install content only after the layout flags and window type are fixed.
                created.setContentView(FrameLayout(service).apply {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                })
                window.setElevation(0f)
                window.decorView.setPadding(0, 0, 0, 0)
                window.decorView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                created.show()
                created.hide()
                dialog = created
            } catch (error: @Suppress("TooGenericExceptionCaught") RuntimeException) {
                runCatching { candidate?.dismiss() }
                SafeDiagnostics.record(DiagnosticEvent.GLASS_WINDOW_REJECTED)
                Log.w(TAG, "Cannot attach " + name + " background-blur window; using optical fallback", error)
            }
        }

        fun apply(region: SystemBlurRegion?) {
            val current = dialog ?: return
            if (target == region) return
            target = region
            val version = ++generation
            try {
                val window = checkNotNull(current.window)
                if (region == null) {
                    hideWindow(window, current)
                } else {
                    showWindow(window, current, region, version)
                }
            } catch (error: @Suppress("TooGenericExceptionCaught") RuntimeException) {
                fail(error)
            }
        }

        /** Блюр больше не нужен: гасим радиус и прячем окно. */
        private fun hideWindow(window: Window, current: Dialog) {
            window.setBackgroundBlurRadius(0)
            current.hide()
            invalidate()
        }

        /** Переставляем окно под новый контур и просим блюр вместе с границами. */
        private fun showWindow(window: Window, current: Dialog, region: SystemBlurRegion, version: Int) {
            window.setBackgroundDrawable(background(region.cornerPx))
            window.attributes = window.attributes.apply {
                x = region.x
                y = region.y
                width = region.width
                height = region.height
            }
            // Blur запрашивается вместе с новыми границами; проверка остаётся страховкой.
            window.setBackgroundBlurRadius(region.blurPx)
            current.show()
            verifyPlacement(window, region, version, PLACEMENT_ATTEMPTS)
        }

        private fun verifyPlacement(window: Window, region: SystemBlurRegion, version: Int, attempts: Int) {
            val decor = window.decorView
            decor.postOnAnimation {
                val stale = closed || !available || version != generation || target != region
                if (stale) return@postOnAnimation
                val location = IntArray(2)
                decor.getLocationOnScreen(location)
                val matches = decor.isAttachedToWindow &&
                    abs(location[0] - region.x) <= 1 && abs(location[1] - region.y) <= 1 &&
                    abs(decor.width - region.width) <= 1 && abs(decor.height - region.height) <= 1
                if (!matches) {
                    if (attempts > 1) verifyPlacement(window, region, version, attempts - 1)
                    else fail(IllegalStateException("OEM changed the rounded blur window bounds"))
                    return@postOnAnimation
                }
                try {
                    window.setBackgroundBlurRadius(region.blurPx)
                    Log.d(TAG, "Requested " + name + " background blur: " + region.blurPx + "px")
                    invalidate()
                } catch (error: @Suppress("TooGenericExceptionCaught") RuntimeException) {
                    fail(error)
                }
            }
        }

        private fun fail(error: RuntimeException) {
            SafeDiagnostics.record(DiagnosticEvent.GLASS_RUNTIME_FAILED)
            Log.w(TAG, "System glass " + name + " rejected; using optical fallback", error)
            close()
            invalidate()
        }

        fun close() {
            generation++
            target = null
            val current = dialog
            dialog = null
            runCatching { current?.window?.setBackgroundBlurRadius(0) }
            runCatching { current?.dismiss() }
        }

        private fun background(corner: Int) = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            // A real round-rect drawable supplies the outline for Android background blur.
            setColor(Color.argb(1, 0, 0, 0))
            cornerRadius = corner.toFloat()
        }
    }

    private companion object {
        const val TAG = "KapsluxSystemGlass"
    }
}

/** Сколько кадров ждём, пока OEM применит границы окна. */
private const val PLACEMENT_ATTEMPTS = 3
