@file:Suppress("MagicNumber")

package dev.kapsula.island.core.ui.components

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.render.AbyssPainter
import dev.kapsula.island.core.ui.theme.LocalSakuraClock
import dev.kapsula.island.core.ui.theme.LocalSceneMotion
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Abyss = DualToneTheme.ABYSSAL_BLOOM

private data class AbyssStaticTexture(val hero: Boolean)
private data class AbyssTileTexture(val accent: Boolean, val visible: Boolean)

/** One immutable animation for every tile, prepared off the UI thread and released when unused. */
private object AbyssTileAtlas {
    private val mutex = Mutex()
    @Volatile private var cached = WeakReference<List<Bitmap>>(null)

    fun current(): List<Bitmap>? = cached.get()

    suspend fun load(): List<Bitmap> = withContext(Dispatchers.Default) {
        mutex.withLock {
            cached.get() ?: run {
                val painter = AbyssPainter()
                List(AbyssPainter.MENU_FRAME_COUNT) { index ->
                    currentCoroutineContext().ensureActive()
                    painter.createMenuSpriteFrame(index)
                }.also { cached = WeakReference(it) }
            }
        }
    }

    fun frame(frames: List<Bitmap>?, time: Long): Bitmap? {
        if (frames == null) return null
        val period = AbyssPainter.MENU_PERIOD_MS
        val count = AbyssPainter.MENU_FRAME_COUNT
        val cycle = ((time % period) + period) % period
        return frames[(cycle * count / period).toInt()]
    }
}

internal val LocalAbyssAtlas = staticCompositionLocalOf<State<List<Bitmap>?>?> { null }

/** One producer for the theme. Tiles observe completion only while drawing. */
@Composable
internal fun rememberAbyssAtlas(studio: StudioMaterial?, mode: SceneMotion): State<List<Bitmap>?>? {
    if (studio != StudioMaterial.ABYSS || mode == SceneMotion.STATIC) return null
    return produceState(AbyssTileAtlas.current()) {
        if (value == null) value = AbyssTileAtlas.load()
    }
}

/** For controls whose existing fill is painted in drawContent (e.g. sliders). */
@Composable
internal fun Modifier.abyssControlSparkles(): Modifier {
    if (LocalDualToneTheme.current?.studio != StudioMaterial.ABYSS) return this
    val painter = remember { AbyssPainter() }
    val mode = LocalSceneMotion.current
    val clock = LocalSakuraClock.current
    return drawWithCache {
        val bounds = RectF(0f, 0f, size.width, size.height)
        onDrawWithContent {
            drawContent()
            drawIntoCanvas {
                painter.drawSurfacePlankton(it.nativeCanvas, bounds, density, clock?.value ?: 0L, mode, 190)
            }
        }
    }
}

@Composable
internal fun AbyssBackdrop(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().abyssWater(gallery = false, hero = false))
}

@Composable
fun AbyssThemeHero(
    modifier: Modifier = Modifier,
    gallery: Boolean = false,
) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(shape)
            .abyssWater(gallery, hero = true)
            .border(1.dp, Brush.linearGradient(Abyss.rimColors.map { Color(it).copy(alpha = .65f) }), shape),
    ) {
        Column(Modifier.align(Alignment.CenterStart).padding(16.dp)) {
            Text(
                "KAPSLUX · ATMOSPHERE COLLECTION",
                style = MaterialTheme.typography.labelSmall,
                color = Color(Abyss.secondary),
            )
            Text("Abyssal Bloom", style = MaterialTheme.typography.headlineMedium, color = Color(Abyss.ink))
        }
    }
}

@Composable
private fun Modifier.abyssWater(gallery: Boolean, hero: Boolean): Modifier {
    val painter = remember { AbyssPainter() }
    val mode = if (gallery) SceneMotion.STATIC else LocalSceneMotion.current
    val clock = if (gallery) null else LocalSakuraClock.current
    // An independent display-list layer lets scrolling content reuse the scene until
    // its own clock advances. No forced offscreen bitmap or change to static mode.
    val layer = if (mode == SceneMotion.STATIC) this else graphicsLayer()
    return layer.drawWithCache {
        val bounds = RectF(0f, 0f, size.width, size.height)
        val base = Brush.verticalGradient(listOf(Color(Abyss.surface), Color(Abyss.background)))
        val depth = Brush.radialGradient(
            listOf(Color(Abyss.coolSurface).copy(alpha = .34f), Color.Transparent),
            center = Offset(size.width * .88f, size.height * .25f),
            radius = size.maxDimension.coerceAtLeast(1f) * .65f,
        )
        val alpha = if (hero) 230 else 135
        val texture = if (mode == SceneMotion.STATIC) {
            staticThemeTexture(AbyssStaticTexture(hero), size, this, layoutDirection, large = !hero) {
                val textureBounds = RectF(0f, 0f, size.width, size.height)
                drawIntoCanvas {
                    painter.drawScene(it.nativeCanvas, textureBounds, density, 0L, mode, alpha, hero = hero)
                }
            }
        } else null
        onDrawBehind {
            drawRect(base)
            drawRect(depth)
            if (texture != null) {
                drawSakuraTexture(texture)
            } else {
                drawIntoCanvas {
                    painter.drawScene(it.nativeCanvas, bounds, density, clock?.value ?: 0L, mode, alpha, hero = hero)
                }
            }
        }
    }
}

/** Preserve the BIO gradients; every material surface receives a small plankton layer. */
@Composable
internal fun Modifier.abyssCardLayer(accent: Boolean): Modifier {
    val painter = remember { AbyssPainter() }
    val mode = LocalSceneMotion.current
    val clock = LocalSakuraClock.current
    // Observe a slower derived tick in ECO only, rather than reading the shared clock
    // directly in every tile. Background, hero and native cards keep their original cadence.
    val atlas = LocalAbyssAtlas.current
    val tileClock = remember(clock, mode) {
        if (mode == SceneMotion.ECO && clock != null) {
            derivedStateOf(structuralEqualityPolicy()) { clock.value / 166L * 166L }
        } else clock
    }
    return drawWithCache {
        val bounds = RectF(0f, 0f, size.width, size.height)
        val visible = !accent && size.width >= 140.dp.toPx() && size.height >= 58.dp.toPx()
        val texture = if (mode == SceneMotion.STATIC) {
            staticThemeTexture(AbyssTileTexture(accent, visible), size, this, layoutDirection) {
                val textureBounds = RectF(0f, 0f, size.width, size.height)
                drawIntoCanvas {
                    painter.drawMenuTile(it.nativeCanvas, textureBounds, density, 0L, mode, accent, visible)
                }
            }
        } else null
        onDrawBehind {
            if (texture != null) {
                drawSakuraTexture(texture)
            } else {
                drawIntoCanvas {
                    val time = tileClock?.value ?: 0L
                    painter.drawMenuTile(
                        it.nativeCanvas, bounds, density, time, mode, accent, visible,
                        if (visible) AbyssTileAtlas.frame(atlas?.value, time) else null,
                    )
                }
            }
        }
    }
}

/** The menu decoration only; never used by the native capsule or event cards. */
@Suppress("LongParameterList")
private fun AbyssPainter.drawMenuTile(
    canvas: android.graphics.Canvas,
    bounds: RectF,
    density: Float,
    time: Long,
    mode: SceneMotion,
    accent: Boolean,
    visible: Boolean,
    sprite: Bitmap? = null,
) {
    drawSurfacePlankton(canvas, bounds, density, time, mode, if (accent) 162 else 125)
    if (visible) drawCard(canvas, bounds, density, time, mode, 100, menuSprite = sprite)
}
