@file:Suppress("MagicNumber")

package dev.kapsula.island.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.StudioMaterial
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** One inexpensive interaction effect per control, with no idle animation or bitmap allocation. */
internal data class TactileIndication(
    val accent: Color,
    val secondary: Color,
    val material: StudioMaterial?,
    val pressEnabled: Boolean = true,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TactileNode(interactionSource, this)
}

private class TactileNode(
    private val source: InteractionSource,
    private val style: TactileIndication,
) : Modifier.Node(), DrawModifierNode {
    private val press = Animatable(0f)
    private val attention = Animatable(0f)
    private var pressJob: Job? = null
    private var attentionJob: Job? = null
    private var focused = false
    private var hovered = false
    private val matte = style.material in setOf(
        StudioMaterial.PAPER, StudioMaterial.PAPER_CUT, StudioMaterial.CLAY,
        StudioMaterial.MOCHI, StudioMaterial.SUMI, StudioMaterial.BAUHAUS,
    )
    private val springy = style.material == StudioMaterial.COMIC || style.material == StudioMaterial.PURR
    private val brush = when (style.material) {
        StudioMaterial.ALLOY, StudioMaterial.PATINA, StudioMaterial.CHROME, StudioMaterial.PRISM,
        StudioMaterial.OPAL, StudioMaterial.THERMAL, StudioMaterial.VITRAIL ->
            Brush.linearGradient(listOf(Color.Transparent, style.accent, style.secondary, Color.Transparent))
        StudioMaterial.AQUARELLE, StudioMaterial.SAKURA, StudioMaterial.BLOOM ->
            Brush.verticalGradient(listOf(style.secondary, Color.Transparent, style.accent))
        else -> Brush.verticalGradient(listOf(style.accent, Color.Transparent, style.secondary))
    }

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press -> animatePress(1f, 75)
                    is PressInteraction.Release -> animatePress(0f, 180, released = true)
                    is PressInteraction.Cancel -> animatePress(0f, 100)
                    is FocusInteraction.Focus -> { focused = true; animateAttention() }
                    is FocusInteraction.Unfocus -> { focused = false; animateAttention() }
                    is HoverInteraction.Enter -> { hovered = true; animateAttention() }
                    is HoverInteraction.Exit -> { hovered = false; animateAttention() }
                }
            }
        }
    }

    private fun animatePress(target: Float, duration: Int, released: Boolean = false) {
        if (!style.pressEnabled) return
        pressJob?.cancel()
        pressJob = coroutineScope.launch {
            if (released) press.snapTo(press.value.coerceAtLeast(.38f))
            press.animateTo(target, tween(duration))
        }
    }

    private fun animateAttention() {
        attentionJob?.cancel()
        attentionJob = coroutineScope.launch {
            attention.animateTo(if (focused || hovered) 1f else 0f, tween(120))
        }
    }

    override fun ContentDrawScope.draw() {
        val amount = press.value
        val emphasis = attention.value
        val depth = when {
            springy -> .025f
            matte -> .018f
            else -> .012f
        }
        if (amount > 0f) {
            scale(1f - depth * amount) {
                this@draw.drawContent()
            }
            drawRect(brush, alpha = amount * if (matte) .045f else .12f)
        } else {
            drawContent()
        }
        if (emphasis > 0f) {
            drawRoundRect(
                color = style.accent.copy(alpha = emphasis * .65f),
                cornerRadius = CornerRadius(8.dp.toPx()),
                style = Stroke(1.dp.toPx()),
            )
        }
    }
}
