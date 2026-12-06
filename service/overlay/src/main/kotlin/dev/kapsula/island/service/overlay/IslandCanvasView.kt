package dev.kapsula.island.service.overlay

import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.view.WindowInsets

/** Полотно острова: окно NOT_TOUCHABLE, вся графика идёт через [drawBlock] (04 §1). */
class IslandCanvasView(context: Context) : View(context) {

    var drawBlock: ((Canvas) -> Unit)? = null
    var onViewportChanged: (() -> Unit)? = null
    var appliedInsets: WindowInsets? = null
        private set

    init {
        // Оверлей не отдавать в дерево доступности (04 §5.6): TalkBack не читает капсулу.
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    override fun onDraw(canvas: Canvas) {
        drawBlock?.invoke(canvas)
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        onViewportChanged?.invoke()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val previous = appliedInsets
        appliedInsets = insets
        val statusBars = WindowInsets.Type.statusBars()
        if (previous == null || previous.displayCutout != insets.displayCutout ||
            previous.isVisible(statusBars) != insets.isVisible(statusBars)
        ) onViewportChanged?.invoke()
        return super.onApplyWindowInsets(insets)
    }
}
