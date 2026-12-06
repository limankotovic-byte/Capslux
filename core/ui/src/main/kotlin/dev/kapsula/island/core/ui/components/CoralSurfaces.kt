package dev.kapsula.island.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.theme.CoralColors as C

private enum class CoralTexture { BACKDROP, TILE }

internal fun Modifier.coralSurface(shape: Shape, active: Boolean = false): Modifier =
    if (active) coralTile(shape, true) else clip(shape)
        .background(Brush.verticalGradient(listOf(C.Raised, C.Surface)))
        .border(1.dp, C.Border, shape)

@Suppress("MagicNumber")
internal fun Modifier.coralTile(shape: Shape, emphasized: Boolean = false): Modifier {
    val alpha = if (emphasized) 0.92f else 0.60f
    return clip(shape)
        .drawWithCache {
            val texture=staticThemeTexture(CoralTexture.TILE,size,this,layoutDirection) {
                drawRect(Brush.linearGradient(listOf(C.Warm, C.Deep, C.Cool)))
                val radius = size.maxDimension.coerceAtLeast(1f)
                val coral = Brush.radialGradient(listOf(C.Coral.copy(alpha = 0.19f), Color.Transparent),
                    Offset(size.width * 0.1f, size.height * 0.1f), radius * 0.75f)
                val tide = Brush.radialGradient(listOf(C.Tide.copy(alpha = 0.16f), Color.Transparent),
                    Offset(size.width * 0.9f, size.height * 0.8f), radius * 0.8f)
                drawRect(coral); drawRect(tide)
            }
            onDrawBehind { drawSakuraTexture(texture) }
        }
        .border(1.dp, Brush.linearGradient(listOf(C.Coral, C.Border, C.Tide).map { it.copy(alpha = alpha) }), shape)
}

/** Still water: a cached, static background without continuously running animation. */
@Suppress("MagicNumber")
@Composable
fun CoralBackdrop(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().drawWithCache {
        val texture=staticThemeTexture(CoralTexture.BACKDROP,size,this,layoutDirection,large=true) {
        val base = Brush.verticalGradient(listOf(C.Background, C.Deep, Color(0xFF12272A)))
        val radius = size.maxDimension.coerceAtLeast(1f)
        val cool = Brush.radialGradient(listOf(C.Tide.copy(alpha = 0.13f), Color.Transparent),
            Offset(size.width * 0.95f, size.height * 0.12f), radius * 0.57f)
        val warm = Brush.radialGradient(listOf(C.Coral.copy(alpha = 0.10f), Color.Transparent),
            Offset(size.width * 0.03f, size.height * 0.73f), radius * 0.47f)
            drawRect(base); drawRect(cool); drawRect(warm)
        }
        onDrawBehind { drawSakuraTexture(texture) }
    })
}
