@file:Suppress("MagicNumber")
package dev.kapsula.island.core.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import dev.kapsula.island.core.model.SakuraOrnament

/** Per-size cached vector art: glass orbs, engraved curves, and a small flowering branch. */
internal class SakuraArtwork(size: Size, density: Float, val strength: Float, branch: Boolean) {
    val w = size.width
    val h = size.height
    val unit = minOf(w,h).coerceAtLeast(1f)
    val orbRadius = unit*.55f
    val orbCenter = Offset(w*.88f,h*.27f)
    val orb = Brush.radialGradient(listOf(Color(0xFFEDB0D8).copy(alpha=.26f*strength),
        Color(0xFF9D86D6).copy(alpha=.13f*strength),Color.Transparent),
        orbCenter-Offset(orbRadius*.24f,orbRadius*.30f),orbRadius*1.25f)
    val lowerCenter = Offset(w*.12f,h*.96f)
    val lower = Brush.radialGradient(listOf(Color(0xFFA8D8FF).copy(alpha=.22f*strength),
        Color.Transparent),lowerCenter,unit*.72f)
    val waves = List(if (unit/density >= 80f) 11 else 5) { i ->
        val n = i.toFloat()
        Path().apply {
            moveTo(-w*.12f,h*(.69f+n*.045f))
            cubicTo(w*.21f,h*(1.12f+n*.025f),w*.49f,h*(.20f+n*.046f),w*1.12f,h*(.56f+n*.043f))
        }
    }
    val waveBrush = Brush.horizontalGradient(listOf(Color(0xFFA8D8FF).copy(alpha=.08f*strength),
        Color(0xFFB49AEC).copy(alpha=.34f*strength),Color(0xFFF3C2D8).copy(alpha=.13f*strength)),
        endX=w.coerceAtLeast(1f))
    val stars = List(if (unit/density >= 80f) 24 else 8) { i ->
        Offset(w*((i*73+19)%97)/100f,h*((i*47+13)%97)/100f)
    }
    val dotRadius = density*.65f
    val waveWidth = density*.66f
    val branchScale = minOf(w*.52f,h*.91f).coerceAtLeast(1f)
    val branchOrigin = Offset(w-branchScale*.96f,h*.04f)
    val showBranch = branch
}

private val branchPaths = SakuraOrnament.branches.map { c ->
    Path().apply { moveTo(c.x,c.y); cubicTo(c.c1x,c.c1y,c.c2x,c.c2y,c.endX,c.endY) } to c.width
}
private val blossomPetal = Path().apply {
    moveTo(0f,.06f)
    cubicTo(-.47f,-.20f,-.48f,-.75f,-.14f,-.91f)
    lineTo(0f,-.76f)
    lineTo(.14f,-.91f)
    cubicTo(.48f,-.75f,.47f,-.20f,0f,.06f)
    close()
}

internal fun DrawScope.drawSakuraArtwork(art: SakuraArtwork) {
    val s = art.strength
    drawCircle(art.orb,art.orbRadius,art.orbCenter)
    drawCircle(Color(0xFFDDC3F4).copy(alpha=.21f*s),art.orbRadius,art.orbCenter,style=Stroke(art.waveWidth))
    drawCircle(art.lower,art.unit*.72f,art.lowerCenter)
    for (wave in art.waves) drawPath(wave,art.waveBrush,style=Stroke(art.waveWidth))
    art.stars.forEachIndexed { i,p ->
        drawCircle(if (i%3==0) Color(0xFFFFD0A6).copy(alpha=.32f*s) else Color(0xFFD9C5FF).copy(alpha=.22f*s),
            art.dotRadius*(if(i%5==0) 1.8f else 1f),p)
    }
    if (!art.showBranch) return
    withTransform({
        translate(art.branchOrigin.x,art.branchOrigin.y)
        scale(art.branchScale,art.branchScale,Offset.Zero)
    }) {
        for ((path,width) in branchPaths) {
            drawPath(path,Color(0xFF65465E).copy(alpha=.78f*s),style=Stroke(width))
            drawPath(path,Color(0xFFE6B0C2).copy(alpha=.45f*s),style=Stroke(width*.30f))
        }
        for (b in SakuraOrnament.blossoms) {
            val center=Offset(b.x,b.y)
            withTransform({ translate(center.x,center.y); scale(b.radius,b.radius,Offset.Zero) }) {
                for (i in 0..4) {
                    withTransform({ rotate(b.angle+i*72f,Offset.Zero) }) {
                        drawPath(blossomPetal,Color(0xFFF4B9D7).copy(alpha=.63f*s))
                        drawPath(blossomPetal,Color(0xFFFFE5E5).copy(alpha=.52f*s),style=Stroke(.035f))
                    }
                }
                drawCircle(Color(0xFFFFD0A6).copy(alpha=.88f*s),.13f,Offset.Zero)
                for(i in 0..4) {
                    val angle=i*6.283185f/5f
                    drawCircle(Color(0xFFFDE3C4).copy(alpha=.8f*s),.037f,
                        Offset(kotlin.math.cos(angle)*.24f,kotlin.math.sin(angle)*.24f))
                }
            }
        }
    }
}
