@file:Suppress("MagicNumber")
package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.MoltenMotion
import dev.kapsula.island.core.model.SceneMotion
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Draws cached rock geometry and animated heat along its fissures. */
@Suppress("TooManyFunctions")
class MoltenPainter {
    enum class Surface { AUTO, BACKDROP, HERO, CARD, ICON, CAPSULE, SWITCH }

    private data class Rock(val path: Path, val shader: Shader, val bevel: Shader)
    private data class Fissure(
        val path: Path,
        val measure: PathMeasure,
        val weight: Float,
        val length: Float,
        val highlight: Path,
    )

    private data class Geometry(
        val width: Float,
        val height: Float,
        val surface: Surface,
        val fissures: List<Fissure>,
        val still: Lazy<StillGeometry>,
    )

    private data class StillGeometry(
        val rocks: List<Rock>,
        val base: Shader,
        val ambient: Shader,
        val gloss: Shader,
        val shade: Shader?,
        val grain: Path,
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trail = Path()
    private val cache = SurfaceGeometryCache<Surface, Geometry>()

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private fun geometryFor(w: Float, h: Float, density: Float, requested: Surface): Geometry {
        val kind = if (requested != Surface.AUTO) requested else when {
            maxOf(w, h) < 64f * density -> Surface.ICON
            w > h * 1.6f -> Surface.CARD
            else -> Surface.BACKDROP
        }
        cache.find(w, h, density, kind)?.let { return it }
        val crackPoints = when (kind) {
            Surface.ICON -> ICON_CRACKS
            Surface.SWITCH -> SWITCH_CRACKS
            Surface.CARD, Surface.CAPSULE, Surface.HERO -> EDGE_CRACKS
            else -> CRACKS
        }
        val fissures = crackPoints.mapIndexed { index, points ->
            val p = polygon(points, w, h, density, false)
            val measure = PathMeasure(p, false)
            val length = measure.length
            val highlight = Path()
            if (length > 0f) measure.getSegment(length * .18f, length * .49f, highlight, true)
            Fissure(p, measure, if (index % 3 == 0) 1.3f else if (index % 3 == 1) .78f else .43f,
                length, highlight)
        }
        // A cached UI bitmap may bypass drawStill entirely.
        val geometry = Geometry(w, h, kind, fissures, lazy(LazyThreadSafetyMode.NONE) {
            createStillGeometry(w, h, density, kind)
        })
        cache.put(w, h, density, kind, geometry)
        return geometry
    }

    @Suppress("LongMethod")
    private fun createStillGeometry(w: Float, h: Float, density: Float, kind: Surface): StillGeometry {
        val compact = kind == Surface.ICON || kind == Surface.CARD || kind == Surface.CAPSULE
        val field = kind == Surface.BACKDROP
        val platePoints = when (kind) {
            Surface.ICON, Surface.SWITCH -> ICON_PLATES
            Surface.CARD, Surface.CAPSULE, Surface.HERO -> EDGE_PLATES
            else -> PLATES
        }
        val base = LinearGradient(0f, 0f, w * .35f, h,
            intArrayOf(0xFF252730.toInt(), 0xFF0A0A0E.toInt(), 0xFF111016.toInt(), 0xFF080709.toInt()),
            floatArrayOf(0f, .24f, .66f, 1f), Shader.TileMode.CLAMP)
        val ambient = RadialGradient(w * .86f, h * .90f, maxOf(w, h) * .47f,
            intArrayOf(0x34FF3200, 0x10E82C00, 0x00E82C00), null, Shader.TileMode.CLAMP)
        val gloss = LinearGradient(0f, 0f, 0f, h,
            intArrayOf(0x64DDEAFF, 0x26B9C7DD, 0x00FFFFFF, 0x00000000, 0x58000000),
            floatArrayOf(0f, .045f, .19f, .76f, 1f), Shader.TileMode.CLAMP)
        val shade = if (compact) RadialGradient(w * if (kind == Surface.ICON) .5f else .42f, h * .5f,
            maxOf(w, h) * if (kind == Surface.ICON) .45f else .52f,
            intArrayOf(0xE609090C.toInt(), 0xA009090C.toInt(), 0x0009090C),
            floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP) else null
        val rocks = platePoints.mapIndexed { index, points ->
            val p = polygon(points, w, h, density, true)
            val tone = if (index % 3 == 0) 0xFF505561.toInt() else 0xFF30343E.toInt()
            val x = points[0] * w
            val y = points[1] * h
            Rock(p, LinearGradient(x, y, x + w * .28f + 1f, y + h * .27f + 1f,
                intArrayOf(tone, 0xFF1C1D23.toInt(), 0xFF101014.toInt(), 0xFF08080B.toInt()),
                floatArrayOf(0f, .18f, .54f, 1f), Shader.TileMode.CLAMP),
                LinearGradient(x, y, x + w * .24f + 1f, y + h * .24f + 1f,
                    intArrayOf(0xA9AAB6CD.toInt(), 0x174B505C, 0xD8000000.toInt()),
                    floatArrayOf(0f, .28f, 1f), Shader.TileMode.CLAMP))
        }
        val grain = Path()
        val random = Random(741)
        val count = if (field) 420 else if (kind == Surface.ICON) 28 else 130
        repeat(count) {
            val x = random.nextFloat() * w
            val y = random.nextFloat() * h
            val length = density * (.35f + random.nextFloat() * 1.6f)
            grain.moveTo(x, y)
            grain.lineTo(x + length, y + length * .37f)
        }
        return StillGeometry(rocks, base, ambient, gloss, shade, grain)
    }

    // Shared edges get the same displacement in either direction: the glowing
    // fissure follows the rock fracture, instead of floating on top of it.
    private fun polygon(points: FloatArray, w: Float, h: Float, density: Float, close: Boolean): Path =
        Path().apply {
            moveTo(points[0] * w, points[1] * h)
            val count = points.size / 2
            for (edge in 0 until if (close) count else count - 1) {
                val next = (edge + 1) % count
                val ax = points[edge * 2] * w
                val ay = points[edge * 2 + 1] * h
                val bx = points[next * 2] * w
                val by = points[next * 2 + 1] * h
                tremble(ax, ay, bx, by, w, h, density)
                lineTo(bx, by)
            }
            if (close) close()
        }

    /** Displaces one edge with two out-of-phase waves while the shared ends stay fixed. */
    private fun Path.tremble(ax: Float, ay: Float, bx: Float, by: Float, w: Float, h: Float, density: Float) {
        val dx = bx - ax
        val dy = by - ay
        val length = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val forward = ax < bx || (ax == bx && ay <= by)
        val direction = if (forward) 1f else -1f
        val boundary = (ax == bx && (ax == 0f || ax == w)) ||
            (ay == by && (ay == 0f || ay == h))
        val segments = (length / (9f * density).coerceAtLeast(1f)).toInt().coerceIn(2, 19)
        val amplitude = if (boundary) 0f else minOf(length * .12f, 3.8f * density)
        val seed = (ax + bx) * .031f + (ay + by) * .047f
        for (i in 1 until segments) {
            val t = i.toFloat() / segments
            val u = if (forward) t else 1f - t
            val noise = (sin(u * 29f + seed) * .57f + sin(u * 71f - seed) * .30f) *
                sin(u * Math.PI).toFloat() * amplitude * direction
            lineTo(ax + dx * t - dy / length * noise, ay + dy * t + dx / length * noise)
        }
    }

    fun drawStill(canvas: Canvas, bounds: RectF, density: Float, alpha: Int, kind: Surface = Surface.AUTO) {
        if (bounds.width() < 1f || bounds.height() < 1f || alpha <= 0) return
        val geometry = geometryFor(bounds.width(), bounds.height(), density, kind)
        val still = geometry.still.value
        val save = canvas.save()
        canvas.translate(bounds.left, bounds.top)
        paint.style = Paint.Style.FILL
        paint.shader = still.base
        paint.alpha = alpha
        canvas.drawRect(0f, 0f, geometry.width, geometry.height, paint)
        drawRocks(canvas, still, density, alpha)
        drawCracks(canvas, geometry, density, alpha)
        paint.style = Paint.Style.FILL
        paint.shader = still.ambient
        paint.alpha = alpha
        canvas.drawRect(0f, 0f, geometry.width, geometry.height, paint)
        still.shade?.let {
            paint.shader = it
            paint.alpha = alpha
            canvas.drawRect(0f, 0f, geometry.width, geometry.height, paint)
        }
        paint.shader = still.gloss
        paint.alpha = alpha
        canvas.drawRect(0f, 0f, geometry.width, geometry.height, paint)
        paint.shader = null
        canvas.restoreToCount(save)
    }

    private fun drawRocks(canvas: Canvas, geometry: StillGeometry, density: Float, alpha: Int) {
        for (rock in geometry.rocks) {
            paint.style = Paint.Style.FILL
            paint.shader = rock.shader
            paint.alpha = alpha
            canvas.drawPath(rock.path, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * density
            paint.shader = rock.bevel
            paint.alpha = (alpha * .85f).toInt()
            canvas.drawPath(rock.path, paint)
            paint.shader = null
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .36f * density
        paint.color = 0xFF9CA2B2.toInt()
        paint.alpha = (alpha * .18f).toInt()
        canvas.drawPath(geometry.grain, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawCracks(canvas: Canvas, geometry: Geometry, density: Float, alpha: Int) {
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        val scale = when (geometry.surface) {
            Surface.BACKDROP -> .75f
            Surface.ICON -> .55f
            Surface.SWITCH -> .85f
            else -> 1f
        }
        for (crack in geometry.fissures) {
            val unit = density * scale * crack.weight
            // Recess, diffuse red heat, molten orange body and narrow gold core.
            stroke(canvas, crack.path, 0xFF020103.toInt(), 5.4f * unit, (alpha * .95f).toInt())
            stroke(canvas, crack.path, 0xFFFF2100.toInt(), 7.8f * unit, (alpha * .12f).toInt())
            stroke(canvas, crack.path, 0xFFC32305.toInt(), 4.5f * unit, (alpha * .52f).toInt())
            stroke(canvas, crack.path, 0xFFFF4805.toInt(), 2.6f * unit, (alpha * .90f).toInt())
            stroke(canvas, crack.path, 0xFFFFB326.toInt(), 1.05f * unit, (alpha * .86f).toInt())
            if (crack.length > 0f) {
                stroke(canvas, crack.highlight, 0xFFFFF1B3.toInt(), .55f * unit, (alpha * .92f).toInt())
            }
        }
    }

    fun drawMoving(
        canvas: Canvas,
        bounds: RectF,
        density: Float,
        time: Long,
        mode: SceneMotion,
        alpha: Int,
        kind: Surface = Surface.AUTO,
    ) {
        if (mode == SceneMotion.STATIC || alpha <= 0) return
        if (bounds.width() < 1f || bounds.height() < 1f) return
        val geometry = geometryFor(bounds.width(), bounds.height(), density, kind)
        val save = canvas.save()
        canvas.translate(bounds.left, bounds.top)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        if (geometry.surface != Surface.ICON) {
            drawFissures(canvas, geometry, density, time, mode, alpha)
        }
        canvas.restoreToCount(save)
    }

    /** Glowing cracks that follow the cached rock fractures, plus embers on the wide surfaces. */
    private fun drawFissures(
        canvas: Canvas,
        geometry: Geometry,
        density: Float,
        time: Long,
        mode: SceneMotion,
        alpha: Int,
    ) {
        val step = if (mode == SceneMotion.FULL) 1 else 2
        for (index in geometry.fissures.indices step step) {
            val fissure = geometry.fissures[index]
            val measure = fissure.measure
            val length = fissure.length
            val phase = MoltenMotion.phase(time, index, 5600L)
            val start = (phase * 1.26f - .26f) * length
            val end = (start + length * .26f).coerceAtMost(length)
            trail.rewind()
            if (end <= 0f || !measure.getSegment(start.coerceAtLeast(0f), end, trail, true)) continue
            val heat = .56f + MoltenMotion.heat(phase) * .44f
            val unit = density * fissure.weight * if (geometry.surface == Surface.SWITCH) .72f else 1f
            stroke(canvas, trail, 0xFFFF3D08.toInt(), unit * 5f, (alpha * heat * .24f).toInt())
            stroke(canvas, trail, 0xFFFF9D24.toInt(), unit * 1.7f, (alpha * heat * .88f).toInt())
            stroke(canvas, trail, 0xFFFFE9AD.toInt(), unit * .65f, (alpha * heat).toInt())
        }
        if (geometry.surface == Surface.BACKDROP || geometry.surface == Surface.HERO) {
            drawEmbers(canvas, geometry, density, time, mode, alpha)
        }
    }

    private fun drawEmbers(
        canvas: Canvas,
        geometry: Geometry,
        density: Float,
        time: Long,
        mode: SceneMotion,
        alpha: Int,
    ) {
        paint.style = Paint.Style.FILL
        val count = minOf(MoltenMotion.emberCount(mode), if (geometry.height < 70f * density) 4 else 18)
        repeat(count) { index ->
            val t = MoltenMotion.phase(time, index, 4900L + index * 173L)
            val x = geometry.width * (((index * 37 + 19) % 101) / 101f) + sin(t * 5f + index) * 7f * density
            val y = geometry.height * (1.06f - t * 1.12f)
            val fade = (sin(t * Math.PI).toFloat()).coerceIn(0f, 1f)
            val radius = density * (.65f + index % 3 * .25f)
            paint.color = 0xFFFF4508.toInt()
            paint.alpha = (alpha * fade * .16f).toInt()
            canvas.drawCircle(x, y, radius * 3.2f, paint)
            paint.color = 0xFFFFD18A.toInt()
            paint.alpha = (alpha * fade * .85f).toInt()
            canvas.drawCircle(x, y, radius, paint)
        }
    }

    private fun stroke(canvas: Canvas, path: Path, color: Int, width: Float, alpha: Int) {
        paint.color = color
        paint.strokeWidth = width
        paint.alpha = alpha.coerceIn(0, 255)
        canvas.drawPath(path, paint)
    }

    private companion object {
        // Broad dark centre for UI text. Fractures live near the corners and rim.
        val EDGE_CRACKS = listOf(
            floatArrayOf(0f,.40f,.08f,.17f,.15f,.10f,.19f,0f),
            floatArrayOf(.08f,.17f,.035f,0f),
            floatArrayOf(.64f,0f,.76f,.11f,.86f,.12f,.95f,.34f,1f,.39f),
            floatArrayOf(.86f,.12f,.91f,0f),
            floatArrayOf(1f,.70f,.92f,.77f,.85f,.94f,.71f,1f),
            floatArrayOf(.92f,.77f,.96f,1f),
            floatArrayOf(0f,.89f,.10f,.92f,.16f,1f),
            floatArrayOf(.15f,.10f,.25f,.17f,.31f,.065f,.40f,0f),
            floatArrayOf(.25f,.17f,.28f,.29f,.35f,.35f),
            floatArrayOf(.76f,.11f,.67f,.20f,.59f,.11f,.51f,0f),
            floatArrayOf(.95f,.34f,.88f,.44f,.94f,.58f,1f,.70f),
            floatArrayOf(.85f,.94f,.76f,.80f,.67f,.88f,.59f,1f),
            floatArrayOf(.76f,.80f,.72f,.67f,.64f,.64f),
            floatArrayOf(.10f,.92f,.20f,.80f,.28f,.88f,.37f,1f),
            floatArrayOf(0f,.40f,.07f,.56f,.04f,.73f,0f,.89f),
        )
        val SWITCH_CRACKS = listOf(
            floatArrayOf(0f,.72f,.16f,.48f,.30f,.57f,.48f,.30f,.66f,.41f,.82f,.19f,1f,.32f),
            floatArrayOf(.30f,.57f,.42f,.84f,.57f,1f),
            floatArrayOf(.66f,.41f,.72f,.67f,.91f,.80f,1f,.72f),
            floatArrayOf(.48f,.30f,.39f,.08f,.30f,0f),
        )
        val EDGE_PLATES = listOf(
            floatArrayOf(0f,0f,.035f,0f,.08f,.17f,0f,.40f),
            floatArrayOf(.035f,0f,.19f,0f,.15f,.10f,.08f,.17f),
            floatArrayOf(.64f,0f,.91f,0f,.86f,.12f,.76f,.11f),
            floatArrayOf(.91f,0f,1f,0f,1f,.39f,.95f,.34f,.86f,.12f),
            floatArrayOf(1f,.70f,1f,1f,.96f,1f,.92f,.77f),
            floatArrayOf(.92f,.77f,.96f,1f,.71f,1f,.85f,.94f),
            floatArrayOf(0f,.89f,.10f,.92f,.16f,1f,0f,1f),
            floatArrayOf(.19f,0f,.40f,0f,.31f,.065f,.25f,.17f,.15f,.10f),
            floatArrayOf(.51f,0f,.64f,0f,.76f,.11f,.67f,.20f,.59f,.11f),
            floatArrayOf(.59f,1f,.67f,.88f,.76f,.80f,.85f,.94f,.71f,1f),
            floatArrayOf(.16f,1f,.10f,.92f,.20f,.80f,.28f,.88f,.37f,1f),
        )
        val ICON_CRACKS = listOf(
            floatArrayOf(0f,.33f,.15f,.15f,.34f,.12f,.43f,0f),
            floatArrayOf(1f,.66f,.83f,.80f,.70f,.84f,.60f,1f),
        )
        val ICON_PLATES = listOf(
            floatArrayOf(0f,0f,.43f,0f,.34f,.12f,.15f,.15f,0f,.33f),
            floatArrayOf(1f,.66f,1f,1f,.60f,1f,.70f,.84f,.83f,.80f),
        )
        // Jagged, interlocking slabs for the large backdrop.
        val PLATES = listOf(
            floatArrayOf(0f,0f,.36f,0f,.32f,.08f,.22f,.17f,.17f,.30f,0f,.37f),
            floatArrayOf(.36f,0f,.70f,0f,.65f,.13f,.49f,.23f,.38f,.16f,.32f,.08f),
            floatArrayOf(.70f,0f,1f,0f,1f,.26f,.85f,.33f,.72f,.26f,.65f,.13f),
            floatArrayOf(.22f,.17f,.38f,.16f,.49f,.23f,.44f,.39f,.29f,.47f,.17f,.30f),
            floatArrayOf(0f,.37f,.17f,.30f,.29f,.47f,.22f,.60f,.08f,.67f,0f,.59f),
            floatArrayOf(.49f,.23f,.65f,.13f,.72f,.26f,.85f,.33f,.69f,.48f,.56f,.51f,.44f,.39f),
            floatArrayOf(.85f,.33f,1f,.26f,1f,.55f,.88f,.63f,.76f,.58f,.69f,.48f),
            floatArrayOf(.29f,.47f,.44f,.39f,.56f,.51f,.50f,.67f,.36f,.75f,.22f,.60f),
            floatArrayOf(0f,.59f,.08f,.67f,.22f,.60f,.36f,.75f,.27f,.90f,0f,1f),
            floatArrayOf(.56f,.51f,.69f,.48f,.76f,.58f,.72f,.75f,.61f,.82f,.50f,.67f),
            floatArrayOf(.88f,.63f,1f,.55f,1f,.86f,.88f,.92f,.72f,.75f,.76f,.58f),
            floatArrayOf(.36f,.75f,.50f,.67f,.61f,.82f,.55f,1f,.19f,1f,.27f,.90f),
            floatArrayOf(.61f,.82f,.72f,.75f,.88f,.92f,1f,.86f,1f,1f,.55f,1f),
        )
        val CRACKS = listOf(
            floatArrayOf(0f,.37f,.17f,.30f,.22f,.17f,.32f,.08f,.36f,0f),
            floatArrayOf(.17f,.30f,.29f,.47f,.22f,.60f,.36f,.75f,.27f,.90f,.19f,1f),
            floatArrayOf(.32f,.08f,.38f,.16f,.49f,.23f,.65f,.13f,.70f,0f),
            floatArrayOf(.49f,.23f,.44f,.39f,.29f,.47f),
            floatArrayOf(.65f,.13f,.72f,.26f,.85f,.33f,1f,.26f),
            floatArrayOf(.44f,.39f,.56f,.51f,.69f,.48f,.85f,.33f),
            floatArrayOf(0f,.59f,.08f,.67f,.22f,.60f),
            floatArrayOf(.56f,.51f,.50f,.67f,.36f,.75f),
            floatArrayOf(.69f,.48f,.76f,.58f,.88f,.63f,1f,.55f),
            floatArrayOf(.76f,.58f,.72f,.75f,.61f,.82f,.55f,1f),
            floatArrayOf(.50f,.67f,.61f,.82f),
            floatArrayOf(.72f,.75f,.88f,.92f,1f,.86f),
        )
    }
}
