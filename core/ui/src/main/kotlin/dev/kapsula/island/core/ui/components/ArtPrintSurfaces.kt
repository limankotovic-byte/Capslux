package dev.kapsula.island.core.ui.components

import android.graphics.RectF
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.render.ArtPrintPainter

private data class ArtPrintKey(
    val material: StudioMaterial,
    val accent: Boolean,
    val hero: Boolean = false,
    val paperLight: Boolean = false,
)

@Suppress("MagicNumber")
@Composable
internal fun Modifier.artPrintSurface(
    theme: ThemeColors,
    shape: Shape,
    accent: Boolean,
    paperLight: Boolean = false,
): Modifier {
    val material = requireNotNull(theme.studio)
    val rim = if (material == StudioMaterial.PAPER_CUT) {
        if (paperLight) listOf(Color(0xFFFFEFD3), Color(0xFFB59C76), Color(0xFFF1DAB1))
        else listOf(Color(0xFF8BC4B9), Color(0xFF17494F), Color(0xFFE5C595))
    } else if (material == StudioMaterial.SUMI) {
        listOf(Color(0xFFFFF5E5), Color(0xFFD7B894), Color(0xFFFFF5E5))
    } else {
        listOf(Color(0xFFF4D2A2), Color(0xFFAD6F38), Color(0xFFFFE4B7))
    }
    return clip(shape).drawWithCache {
        val key = ArtPrintKey(material, accent, paperLight = paperLight)
        val texture = staticThemeTexture(key, size, this, layoutDirection) {
            drawIntoCanvas {
                ArtPrintPainter().draw(
                    it.nativeCanvas, RectF(0f, 0f, size.width, size.height),
                    material, ArtPrintPainter.Kind.CARD, 255,
                    if (material == StudioMaterial.PAPER_CUT) paperLight else accent,
                )
            }
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }.border(if (accent) 1.4.dp else 1.dp, Brush.linearGradient(rim), shape)
}

/** Gallery/home hero uses the same real material, not a static screenshot of a mockup. */
@Composable
fun ArtPrintHero(theme: ThemeColors, modifier: Modifier = Modifier) {
    val material = requireNotNull(theme.studio)
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.fillMaxWidth().height(166.dp).clip(shape).drawWithCache {
            val texture = staticThemeTexture(ArtPrintKey(material, true, hero = true), size, this, layoutDirection) {
                drawIntoCanvas {
                    ArtPrintPainter().draw(
                        it.nativeCanvas, RectF(0f, 0f, size.width, size.height),
                        material, ArtPrintPainter.Kind.BACKDROP, 255,
                    )
                }
                val veil = Color(theme.background)
                drawRect(Brush.horizontalGradient(listOf(veil.copy(alpha = .94f), veil.copy(alpha = .20f),
                    Color.Transparent), endX = size.width.coerceAtLeast(1f)))
            }
            onDrawBehind { drawSakuraTexture(texture) }
        }.border(1.4.dp, Brush.linearGradient(theme.rimColors.map { Color(it) }), shape),
    ) {
        Column(Modifier.align(Alignment.CenterStart).padding(16.dp)) {
            Text("CAPSLUX · ART HOUSE", color = Color(theme.ink), style = MaterialTheme.typography.labelSmall)
            Text(theme.displayName, color = Color(theme.ink), style = MaterialTheme.typography.titleLarge)
        }
    }
}
