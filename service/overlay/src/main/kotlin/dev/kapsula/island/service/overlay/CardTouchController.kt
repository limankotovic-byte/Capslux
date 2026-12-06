package dev.kapsula.island.service.overlay

import android.content.Context
import android.os.SystemClock
import android.view.ViewConfiguration
import dev.kapsula.island.core.render.IslandCardLayout
import dev.kapsula.island.core.render.IslandChipIds
import dev.kapsula.island.core.render.SearchContent
import dev.kapsula.island.core.render.SliderZone
import kotlin.math.abs

internal class CardTouchController(
    private val context: Context,
    private val applySlider: (SliderZone, Float, Boolean) -> Unit,
    private val bodyActionAt: (IslandCardLayout, Float, Float) -> Pair<String, String?>?,
    private val onChipPressed: (String) -> Unit,
    private val onBodyPressed: (Pair<String, String?>) -> Unit,
    private val onSearchPick: (String) -> Unit,
) {
    var draggingSlider: SliderZone? = null
        private set
    private var pressedChip: String? = null
    private var pressedBody: Pair<String, String?>? = null
    private var bodyDownX = 0f
    private var bodyDownY = 0f
    private var bodyDownAt = 0L
    private var pressedSearchRow: Int? = null

    fun clearControls() {
        draggingSlider = null
        pressedChip = null
    }

    fun clearCardPress() {
        clearControls()
        pressedBody = null
    }

    fun clearSearchPress() {
        pressedSearchRow = null
    }

    fun onTouch(
        phase: IslandTouchView.Phase,
        layout: IslandCardLayout,
        x: Float,
        y: Float,
    ): Boolean {
        return when (phase) {
            IslandTouchView.Phase.DOWN -> onCardDown(layout, x, y)
            IslandTouchView.Phase.MOVE -> {
                if (bodyMoved(x, y)) pressedBody = null
                val slider = draggingSlider ?: return pressedChip != null || pressedBody != null
                applySlider(slider, x, false)
                true
            }
            IslandTouchView.Phase.UP -> onCardUp(layout, x, y)
            IslandTouchView.Phase.CANCEL -> {
                clearCardPress()
                true
            }
        }
    }

    private fun onCardDown(layout: IslandCardLayout, x: Float, y: Float): Boolean {
        pressedBody = null
        if (!layout.isInsideCard(x, y)) return false
        val slider = layout.sliderAt(x, y)
        if (slider != null) {
            draggingSlider = slider
            applySlider(slider, x, false)
        } else {
            val chipId = cardChipAt(layout, x, y)
            if (chipId != null) {
                pressedChip = chipId
            } else {
                pressedBody = bodyActionAt(layout, x, y)
                bodyDownX = x
                bodyDownY = y
                bodyDownAt = SystemClock.uptimeMillis()
            }
        }
        return true
    }

    private fun onCardUp(layout: IslandCardLayout, x: Float, y: Float): Boolean {
        val slider = draggingSlider
        if (slider != null) {
            draggingSlider = null
            applySlider(slider, x, true)
            return true
        }
        val body = pressedBody
        pressedBody = null
        val chipId = pressedChip
        pressedChip = null
        return when {
            chipId != null && cardChipAt(layout, x, y) == chipId -> {
                onChipPressed(chipId)
                true
            }
            body != null && isBodyTap(x, y) && body == bodyActionAt(layout, x, y) -> {
                onBodyPressed(body)
                true
            }
            else -> false
        }
    }

    private fun isBodyTap(x: Float, y: Float): Boolean =
        !bodyMoved(x, y) &&
            SystemClock.uptimeMillis() - bodyDownAt < ViewConfiguration.getLongPressTimeout()

    private fun bodyMoved(x: Float, y: Float): Boolean {
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        return abs(x - bodyDownX) > slop || abs(y - bodyDownY) > slop
    }

    fun onSearchTouch(
        phase: IslandTouchView.Phase,
        x: Float,
        y: Float,
        layout: IslandCardLayout,
        search: SearchContent,
    ): Boolean {
        return when (phase) {
            IslandTouchView.Phase.DOWN -> {
                if (!layout.isInsideCard(x, y)) return false
                pressedSearchRow = layout.searchRowAt(x, y)?.takeIf { it < search.results.size }
                true
            }

            IslandTouchView.Phase.MOVE -> pressedSearchRow != null

            IslandTouchView.Phase.UP -> {
                val index = pressedSearchRow
                pressedSearchRow = null
                val hit =
                    if (index != null && layout.searchRowAt(x, y) == index) {
                        search.results.getOrNull(index)
                    } else {
                        null
                    }
                if (hit == null) {
                    false
                } else {
                    onSearchPick(hit.id)
                    true
                }
            }

            IslandTouchView.Phase.CANCEL -> {
                pressedSearchRow = null
                true
            }
        }
    }

    companion object {
        fun cardChipAt(layout: IslandCardLayout, x: Float, y: Float): String? =
            if (layout.expandMore?.contains(x, y) == true) IslandChipIds.EXPAND_MORE else layout.chipAt(x, y)?.id
    }
}
