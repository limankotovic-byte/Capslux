@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import android.util.LruCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import kotlin.math.sqrt

private data class TextureKey(
    val kind: Any, val width: Int, val height: Int,
    val density: Float, val rtl: LayoutDirection, val variant: Int,
)

/**
 * Cache the finished decorative pixels, not merely paths/brushes. All calls are from
 * Compose's UI draw cache. Shared LRU avoids allocating identical button textures
 * repeatedly when a scrolling screen enters/leaves composition. Never recycle a bitmap
 * which a live draw node might still reference.
 */
private val sakuraTextures = object : LruCache<TextureKey, ImageBitmap>(16 * 1024 * 1024) {
    override fun sizeOf(key: TextureKey, value: ImageBitmap): Int =
        value.width * value.height * 4
}

private val studioTextures = object : LruCache<TextureKey, ImageBitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: TextureKey, value: ImageBitmap): Int =
        value.width * value.height * 4
}

internal fun sakuraTexture(
    kind: SakuraTexture, size: Size, density: Density, direction: LayoutDirection,
    variant: Int = 0, draw: DrawScope.() -> Unit,
): ImageBitmap? = cachedThemeTexture(sakuraTextures,kind,size,density,direction,
    variant,kind == SakuraTexture.BACKDROP,draw)

/** Other themes use an independent bounded LRU so a gallery does not evict Sakura. */
internal fun staticThemeTexture(
    kind: Any, size: Size, density: Density, direction: LayoutDirection,
    large: Boolean = false, draw: DrawScope.() -> Unit,
): ImageBitmap? = cachedThemeTexture(studioTextures,kind,size,density,direction,0,large,draw)

private fun cachedThemeTexture(
    cache: LruCache<TextureKey,ImageBitmap>, kind: Any, size: Size,
    density: Density, direction: LayoutDirection, variant: Int,
    large: Boolean, draw: DrawScope.() -> Unit,
): ImageBitmap? {
    val badWidth = size.width < 1f || !size.width.isFinite()
    val badHeight = size.height < 1f || !size.height.isFinite()
    if (badWidth || badHeight) return null
    // Decorative gradients do not need full-screen-size textures for every small control.
    // Preserve aspect ratio. Backdrop gets a larger budget; cap even very tall scroll cards.
    val maxPixels = if (large) 1_400_000f else 420_000f
    val maxSide = if (large) 2048f else 1536f
    val factor = minOf(1f, sqrt(maxPixels/(size.width*size.height)),
        maxSide/maxOf(size.width,size.height))
    val w = (size.width*factor).roundToInt().coerceAtLeast(1)
    val h = (size.height*factor).roundToInt().coerceAtLeast(1)
    val key = TextureKey(kind,w,h,density.density*factor,direction,variant)
    return cache.get(key) ?: ImageBitmap(w,h).also { bitmap ->
        CanvasDrawScope().draw(Density(density.density*factor,density.fontScale),direction,
            Canvas(bitmap),Size(w.toFloat(),h.toFloat()),draw)
        cache.put(key,bitmap)
    }
}

internal fun DrawScope.drawSakuraTexture(bitmap: ImageBitmap?) {
    if (bitmap == null) return
    drawImage(bitmap,dstSize=IntSize(size.width.roundToInt().coerceAtLeast(1),
        size.height.roundToInt().coerceAtLeast(1)))
}
