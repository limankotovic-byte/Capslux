@file:Suppress("MagicNumber")

package dev.kapsula.island.core.ui.components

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

private val Abyss = DualToneTheme.ABYSSAL_BLOOM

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
    return drawWithCache {
        val bounds = RectF(0f, 0f, size.width, size.height)
        val base = Brush.verticalGradient(listOf(Color(Abyss.surface), Color(Abyss.background)))
        val depth = Brush.radialGradient(
            listOf(Color(Abyss.coolSurface).copy(alpha = .34f), Color.Transparent),
            center = Offset(size.width * .88f, size.height * .25f),
            radius = size.maxDimension.coerceAtLeast(1f) * .65f,
        )
        onDrawBehind {
            drawRect(base)
            drawRect(depth)
            drawIntoCanvas {
                painter.drawScene(
                    it.nativeCanvas, bounds, density, clock?.value ?: 0L, mode,
                    if (hero) 230 else 135, hero = hero,
                )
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
    return drawWithCache {
        val bounds = RectF(0f, 0f, size.width, size.height)
        val visible = !accent && size.width >= 140.dp.toPx() && size.height >= 58.dp.toPx()
        onDrawBehind {
            drawIntoCanvas {
                val time = clock?.value ?: 0L
                painter.drawSurfacePlankton(it.nativeCanvas, bounds, density, time, mode,
                    if (accent) 162 else 125)
                if (visible) painter.drawCard(it.nativeCanvas, bounds, density, time, mode, 100)
            }
        }
    }
}
