package dev.kapsula.island.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import dev.kapsula.island.core.ui.theme.LocalTabActive

internal const val TAB_SLIDE_MS = 230
private const val HALF_VIEWPORT = .5f

/** The two sheets share one edge. Reversing a tap picks up at the current pixel. */
internal class TabSlide(
    val from: Int,
    val to: Int,
    val direction: Int,
    private val start: Float = 0f,
    private val hold: Float = 0f,
    private val decorated: Boolean = false,
) {
    val clock = Animatable(if (from == to) 1f else 0f)

    fun fraction(): Float {
        val time = ((clock.value - hold) / (1f - hold)).coerceIn(0f, 1f)
        val easing = if (decorated) FastOutSlowInEasing else LinearOutSlowInEasing
        return start + (1f - start) * easing.transform(time)
    }

    fun retarget(tab: Int, sign: Int, hold: Float, themed: Boolean): TabSlide {
        // A settled page has no outgoing sheet to inherit an offset from.
        if (from == to) {
            val direction = if (tab > to) sign else -sign
            return TabSlide(to, tab, direction, hold = hold, decorated = themed)
        }
        val progress = fraction()
        val reverse = tab == from
        // A third tap must not promote a barely visible intermediate tab to full screen.
        val origin = if (!reverse && progress < HALF_VIEWPORT) from else to
        val direction = if (tab > origin) sign else -sign
        val offset = when {
            reverse -> 1f - progress
            origin == from && direction == this.direction -> progress
            origin == to && direction != this.direction -> 1f - progress
            else -> 0f
        }
        return TabSlide(origin, tab, direction, offset, hold, themed)
    }
}

/**
 * Keep the four root compositions only after first use. Unplaced tabs stay out of
 * measurement, drawing and hit testing. Leaving the root disposes the whole deck.
 */
@Composable
internal fun TabDeck(
    tab: Int,
    duration: Int = TAB_SLIDE_MS,
    delay: Int = 0,
    decoration: (@Composable BoxScope.(TabSlide) -> Unit)? = null,
    content: @Composable (AppPage) -> Unit,
) {
    val sign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    var visited by remember { mutableStateOf(listOf(tab)) }
    var slide by remember { mutableStateOf(TabSlide(tab, tab, sign)) }
    LaunchedEffect(tab) {
        if (tab == slide.to) return@LaunchedEffect
        if (tab !in visited) visited = visited + tab
        slide = slide.retarget(tab, sign, delay.toFloat() / duration, decoration != null)
        slide.clock.animateTo(1f, tween(duration, easing = LinearEasing))
        slide = TabSlide(tab, tab, sign)
    }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        TabLayers(visited, slide, content)
        decoration?.invoke(this, slide)
    }
}

@Composable
private fun TabLayers(visited: List<Int>, slide: TabSlide, content: @Composable (AppPage) -> Unit) {
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            visited.forEach { index ->
                CompositionLocalProvider(LocalTabActive provides (index == slide.to)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        content(AppPage(index, null, null))
                    }
                }
            }
        },
    ) { children, constraints ->
        val incoming = children[visited.indexOf(slide.to)].measure(constraints)
        val outgoing = if (slide.from == slide.to) null else children[visited.indexOf(slide.from)].measure(constraints)
        val distance = constraints.maxWidth * slide.direction
        layout(constraints.maxWidth, constraints.maxHeight) {
            outgoing?.placeWithLayer(0, 0) { translationX = -distance * slide.fraction() }
            incoming.placeWithLayer(0, 0) { translationX = distance * (1f - slide.fraction()) }
        }
    }
}
