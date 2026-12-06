@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import android.graphics.RectF
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.model.StudioMotifFrame
import dev.kapsula.island.core.model.StudioMotifLayout
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.render.FractalPainter
import dev.kapsula.island.core.render.GemstonePainter
import dev.kapsula.island.core.render.AquarellePainter
import dev.kapsula.island.core.render.ArtPrintPainter
import dev.kapsula.island.core.render.PurrPainter

private data class StudioMotifKey(val material: StudioMaterial, val strength: Float)
private data class StudioSurfaceKey(val theme: ThemeColors, val accent: Boolean)

private fun isStableMotifStrength(strength: Float): Boolean =
    strength == .13f || strength == .32f || strength == .045f || strength == .085f || strength == .17f

/** Shared normalized artwork in the live settings and theme gallery. */
fun DrawScope.drawStudioMotif(material: StudioMaterial, strength: Float = .13f) {
    if (material == StudioMaterial.SAKURA) {
        if (!isStableMotifStrength(strength)) {
            drawSakuraArtwork(SakuraArtwork(size,density,(strength*3f).coerceIn(.15f,1f),size.height >= 55.dp.toPx()))
            return
        }
        val texture=sakuraTexture(SakuraTexture.MOTIF,size,this,layoutDirection,variant=strength.toBits()) {
            drawSakuraArtwork(SakuraArtwork(size,density,(strength*3f).coerceIn(.15f,1f),size.height >= 55.dp.toPx()))
        }
        drawSakuraTexture(texture)
        return
    }
    // Gallery selection strength varies every frame. Do not populate the LRU with
    // a new bitmap for each animation step. Stable strengths use the shared cache.
    if (isStableMotifStrength(strength)) {
        val texture = staticThemeTexture(StudioMotifKey(material,strength),size,this,layoutDirection) {
            drawStudioMotifVector(material,strength)
        }
        drawSakuraTexture(texture)
    } else {
        drawStudioMotifVector(material,strength)
    }
}

/** Draw directly into the final material texture, without a nested bitmap. */
internal fun DrawScope.drawStudioMotifVector(material: StudioMaterial, strength: Float) {
    when {
        material == StudioMaterial.PURR -> {
            drawIntoCanvas {
                PurrPainter().drawPrints(it.nativeCanvas,RectF(0f,0f,size.width,size.height),density,0L,
                    dev.kapsula.island.core.model.SceneMotion.STATIC,(strength*4f*255f).toInt().coerceIn(0,255))
            }
        }
        material.artPrint -> {
            drawIntoCanvas {
                ArtPrintPainter().draw(it.nativeCanvas, RectF(0f, 0f, size.width, size.height),
                    material, ArtPrintPainter.Kind.MOTIF, (strength * 3f * 255f).toInt().coerceIn(0, 255))
            }
        }
        material == StudioMaterial.AQUARELLE -> {
            drawIntoCanvas {
                AquarellePainter().draw(it.nativeCanvas, RectF(0f,0f,size.width,size.height),
                    AquarellePainter.Kind.ART, (strength*3.5f*255f).toInt().coerceIn(0,255))
            }
        }
        material.gemstone -> {
            drawIntoCanvas {
                GemstonePainter().drawBackdrop(it.nativeCanvas, RectF(0f, 0f, size.width, size.height),
                    material, (strength * 3f).coerceIn(0f, 1f))
            }
        }
        material == StudioMaterial.FRACTAL -> {
            drawIntoCanvas {
                FractalPainter().draw(
                    it.nativeCanvas,
                    RectF(0f, 0f, size.width, size.height),
                    density,
                    (strength * 3.8f).coerceIn(0f, .78f),
                )
            }
        }
        else -> drawStudioMotifGrid(material, strength)
    }
}

/** Motif grid for the materials that have no dedicated painter. */
private fun DrawScope.drawStudioMotifGrid(material: StudioMaterial, strength: Float) {
    val frame = StudioMotifLayout.resolve(material, size.width, size.height, density)
    if (!frame.visible) return
    // The full-bleed artboard can extend beyond the surface, especially during
    // card animation; never let a direct (non-cached) draw escape its bounds.
    clipRect {
        if (frame.fullDetail) drawStudioPatches(material, frame, strength)
        drawStudioLines(material, frame, strength)
        drawStudioDots(material, frame, strength)
    }
}

private fun DrawScope.drawStudioPatches(
    material: StudioMaterial,
    frame: StudioMotifFrame,
    strength: Float,
) {
    for (patch in material.patches) {
        val path = Path().apply {
            patch.points.forEachIndexed { i, pt ->
                if (i == 0) moveTo(frame.x(pt.x), frame.y(pt.y))
                else lineTo(frame.x(pt.x), frame.y(pt.y))
            }
            close()
        }
        drawPath(path, Color(material.swatches[patch.colorIndex]).copy(alpha = strength * 1.35f))
    }
    for (oval in material.ovals) {
        val center = Offset(frame.x(oval.x), frame.y(oval.y))
        val rx = frame.width * oval.rx
        val ry = frame.height * oval.ry
        rotate(oval.rotation, center) {
            drawOval(Color(material.swatches[oval.colorIndex]).copy(alpha = strength * 1.4f),
                Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
        }
    }
}

private fun DrawScope.drawStudioLines(material: StudioMaterial, frame: StudioMotifFrame, strength: Float) {
    for ((index, line) in material.lines.withIndex()) {
        if (!frame.fullDetail && index % 4 != 0) continue
        drawLine(Color(material.swatches[line.colorIndex % material.swatches.size]).copy(alpha = strength),
            Offset(frame.x(line.x1), frame.y(line.y1)), Offset(frame.x(line.x2), frame.y(line.y2)),
            strokeWidth = 1.dp.toPx())
    }
}

private fun DrawScope.drawStudioDots(material: StudioMaterial, frame: StudioMotifFrame, strength: Float) {
    for ((index, dot) in material.dots.withIndex()) {
        if (!frame.fullDetail && index % 3 != 0) continue
        drawCircle(Color(material.swatches[dot.colorIndex % material.swatches.size]).copy(alpha = strength),
            frame.radius(dot.radius), Offset(frame.x(dot.x), frame.y(dot.y)))
    }
}

@androidx.compose.runtime.Composable
internal fun Modifier.studioSurface(theme: ThemeColors, shape: Shape, accent: Boolean): Modifier {
    val material = requireNotNull(theme.studio)
    val preset = when (material) {
        StudioMaterial.SAKURA -> sakuraGlassSurface(theme, shape, accent)
        StudioMaterial.WINTER -> winterGlassSurface(theme, shape, accent)
        StudioMaterial.RAIN -> rainGlassSurface(theme, shape, accent)
        StudioMaterial.MOLTEN -> moltenSurface(theme, shape, accent)
        StudioMaterial.EMERALD, StudioMaterial.AMETHYST -> gemstoneSurface(theme, shape, accent)
        StudioMaterial.AQUARELLE -> aquarelleSurface(theme, shape, accent)
        StudioMaterial.SUMI, StudioMaterial.BAUHAUS, StudioMaterial.PAPER_CUT -> artPrintSurface(theme, shape, accent)
        StudioMaterial.PURR -> purrSurface(shape, accent)
        else -> null
    }
    if (preset != null) return preset
    val fill = if (material.flat) listOf(Color(theme.surface),Color(theme.surface))
        else if (accent) listOf(Color(theme.warmSurface),Color(theme.surface),Color(theme.coolSurface))
        else listOf(Color(theme.surface),Color(theme.background))
    val rim = if (material.flat) listOf(Color(theme.primary),Color(theme.primary))
        else theme.rimColors.map { Color(it) }
    val base = clip(shape).drawWithCache {
        val texture=staticThemeTexture(StudioSurfaceKey(theme,accent),size,this,layoutDirection) {
            drawRect(Brush.linearGradient(fill))
            drawStudioMotifVector(material, if (accent) .17f else .085f)
            if (!material.flat && material.sheen > .2f) {
                drawRect(Brush.verticalGradient(listOf(Color(theme.ink).copy(alpha = material.sheen*.10f),
                    Color.Transparent),endY = (size.height*.55f).coerceAtLeast(1f)))
            }
        }
        onDrawBehind { drawSakuraTexture(texture) }
    }
    val decorated = if (material == StudioMaterial.ABYSS) base.abyssCardLayer(accent) else base
    return decorated.border(
        material.strokeDp.dp,
        Brush.linearGradient(rim.map { it.copy(alpha = if (accent) .85f else .28f) }),
        shape,
    )
}
