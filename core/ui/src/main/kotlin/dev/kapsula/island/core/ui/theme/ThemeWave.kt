package dev.kapsula.island.core.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import dev.kapsula.island.core.model.ThemePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.hypot

/** The gallery supplies the tile center in root coordinates before committing the new theme. */
val LocalThemeWave = staticCompositionLocalOf<(ThemePreset, Offset, () -> Unit) -> Unit> {
    { _, _, apply -> apply() }
}

/**
 * One live UI, one temporary image of its previous frame. No duplicate screens,
 * backdrop filters or permanent capture loop. Only the selected tile triggers capture.
 */
@Composable
fun ThemeWave(preset: ThemePreset, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val currentPreset = rememberUpdatedState(preset)
    val progress = remember { Animatable(1f) }
    var capture by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    var previous by remember { mutableStateOf<ImageBitmap?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var busy by remember { mutableStateOf(false) }
    val path = remember { Path() }
    val request: (ThemePreset, Offset, () -> Unit) -> Unit = { target, center, apply ->
        if (!busy && target != currentPreset.value) {
            busy = true
            scope.launch {
                try {
                    val ready = CompletableDeferred<Unit>()
                    capture = ready
                    val image = withTimeoutOrNull(CAPTURE_TIMEOUT_MS) {
                        ready.await()
                        captureImage { layer.toImageBitmap() }
                    }
                    capture = null
                    origin = center
                    progress.snapTo(0f)
                    previous = image
                    apply()
                    val changed = withTimeoutOrNull(SETTINGS_TIMEOUT_MS) {
                        snapshotFlow { currentPreset.value }.first { it == target }
                    }
                    if (image != null && changed != null) {
                        progress.animateTo(1f, tween(WAVE_DURATION_MS, easing = FastOutSlowInEasing))
                    }
                } finally {
                    capture = null
                    previous = null
                    busy = false
                }
            }
        }
    }
    CompositionLocalProvider(LocalThemeWave provides request) {
        Box(
            Modifier.fillMaxSize().drawWithContent {
                val pending = capture
                if (pending != null) {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                    pending.complete(Unit)
                } else {
                    drawContent()
                }
                val image = previous
                if (image != null && image.width == size.width.toInt() && image.height == size.height.toInt()) {
                    val center = Offset(origin.x.coerceIn(0f, size.width), origin.y.coerceIn(0f, size.height))
                    val radius = hypot(maxOf(center.x, size.width - center.x), maxOf(center.y, size.height - center.y))
                    path.rewind()
                    val distance = radius * progress.value
                    path.addOval(
                        Rect(
                            center.x - distance,
                            center.y - distance,
                            center.x + distance,
                            center.y + distance,
                        ),
                    )
                    clipPath(path, ClipOp.Difference) { drawImage(image) }
                }
            },
        ) { content() }
    }
}

@Suppress("TooGenericExceptionCaught")
private suspend fun captureImage(capture: suspend () -> ImageBitmap): ImageBitmap? =
    try {
        capture()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Unsupported capture must never prevent changing the theme.
        null
    }

private const val CAPTURE_TIMEOUT_MS = 750L
private const val SETTINGS_TIMEOUT_MS = 2500L
private const val WAVE_DURATION_MS = 520
