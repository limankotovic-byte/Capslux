package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import dev.kapsula.island.core.model.StudioMaterial
import kotlin.math.cos
import kotlin.math.sin

/** Decoration stays outside the measured progress arc and uses its existing animation clock. */
@Suppress("MagicNumber")
internal class StudioHaloPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val petal = Path()
    private val rain by lazy { RainPainter() }
    private val purr by lazy { PurrPainter() }

    fun draw(canvas: Canvas, visual: HaloVisual) {
        val material = visual.studio ?: return
        val room = visual.studioDecorationPx
        if (room < 1f || visual.arcAlpha <= 0f) return
        if (material == StudioMaterial.PURR) {
            drawPurrHalo(canvas,visual,room)
        } else {
            drawParticles(canvas, visual, material, room, visual.wavePhase ?: 0f)
        }
    }

    /** Decor particles spread around the arc of the studio material. */
    private fun drawParticles(
        canvas: Canvas,
        visual: HaloVisual,
        material: StudioMaterial,
        room: Float,
        phase: Float,
    ) {
        val count = particleCount(material)
        if (count == 0) return
        val base = visual.radiusPx + visual.thicknessPx*.5f
        val width = minOf(room*.22f, visual.thicknessPx*.65f).coerceAtLeast(.5f)
        paint.strokeWidth = width
        for (i in 0 until count) {
            val angle = i*6.283185f/count - 1.570796f
            val pulse = if (visual.wavePhase == null) .75f else .65f+.35f*cos((i.toFloat()/count-phase)*6.283185f)
            val length = room*(.45f+.45f*pulse)
            val ux = cos(angle)
            val uy = sin(angle)
            val x = visual.centerX+ux*(base+width*.5f)
            val y = visual.centerY+uy*(base+width*.5f)
            paint.color = particleColor(visual, i)
            paint.alpha = (255f*visual.arcAlpha*(.23f+.40f*pulse)).toInt().coerceIn(0,255)
            drawParticle(canvas, material, x, y, ux, uy, angle, length, width, room)
        }
    }

    private fun drawPurrHalo(canvas: Canvas, v: HaloVisual, room: Float) {
        val base=v.radiusPx+v.thicknessPx*.5f
        val r=minOf(room*.35f,v.thicknessPx*.85f).coerceAtLeast(.6f)
        val y=v.centerY-base-room*.50f
        purr.drawPaw(canvas,v.centerX,y,r,0f,0xFFFFD6AB.toInt(),(255f*v.arcAlpha*.9f).toInt(),.6f)
        paint.shader=null;paint.style=Paint.Style.STROKE
        paint.strokeWidth=minOf(room*.12f,v.thicknessPx*.32f).coerceAtLeast(.5f)
        paint.color=0xFFFFD6AB.toInt();paint.alpha=(255f*v.arcAlpha*.74f).toInt().coerceIn(0,255)
        for(side in -1..1 step 2) {
            val start=v.centerX+side*(base+room*.16f)
            val end=v.centerX+side*(base+room*.84f)
            for(i in -1..1) {
                val cy=v.centerY+i*room*.28f
                canvas.drawLine(start,cy,end,cy+i*room*.18f,paint)
            }
        }
    }

    /** Число частиц декора у каждого материала — часть художественного рецепта. */
    private fun particleCount(material: StudioMaterial): Int = when (material) {
        StudioMaterial.BLOOM, StudioMaterial.COMIC, StudioMaterial.EMERALD, StudioMaterial.AMETHYST -> 8
        StudioMaterial.SUMI, StudioMaterial.BAUHAUS, StudioMaterial.PAPER_CUT -> 0
        StudioMaterial.PURR -> 7
        StudioMaterial.SAKURA, StudioMaterial.CLAY, StudioMaterial.MOCHI, StudioMaterial.LAVA, StudioMaterial.RAIN -> 5
        StudioMaterial.MOLTEN -> 9
        StudioMaterial.BIO, StudioMaterial.ABYSS -> 16
        StudioMaterial.TERMINAL -> 24
        StudioMaterial.PAPER, StudioMaterial.VITRAIL, StudioMaterial.PRISM -> 4
        StudioMaterial.ALLOY, StudioMaterial.PATINA, StudioMaterial.CHROME -> 12
        StudioMaterial.CERAMIC, StudioMaterial.KINTSUGI, StudioMaterial.WINTER -> 6
        StudioMaterial.OPAL, StudioMaterial.TIDE, StudioMaterial.THERMAL,
        StudioMaterial.FRACTAL, StudioMaterial.AQUARELLE -> 10
    }

    private fun particleColor(visual: HaloVisual, index: Int): Int = when (index % 4) {
        0 -> visual.primaryColor
        1 -> visual.middleColor ?: visual.secondaryColor
        2 -> visual.secondaryColor
        else -> visual.fourthColor ?: visual.primaryColor
    }

    /** Одна частица в своей форме: лепесток, капля дождя, снежинка, пятно или штрих. */
    private fun drawParticle(
        canvas: Canvas,
        material: StudioMaterial,
        x: Float,
        y: Float,
        ux: Float,
        uy: Float,
        angle: Float,
        length: Float,
        width: Float,
        room: Float,
    ) {
        if (material == StudioMaterial.BLOOM || material == StudioMaterial.SAKURA) {
            petal.rewind()
            petal.moveTo(x,y)
            petal.quadTo(x+ux*length*.55f-uy*length*.70f,y+uy*length*.55f+ux*length*.70f,
                x+ux*length,y+uy*length)
            petal.quadTo(x+ux*length*.55f+uy*length*.70f,y+uy*length*.55f-ux*length*.70f,x,y)
            petal.close()
            paint.style = Paint.Style.FILL
            canvas.drawPath(petal,paint)
        } else if (material == StudioMaterial.RAIN) {
            rain.drawDrop(canvas,x+ux*length*.55f,y+uy*length*.55f,
                minOf(length*.65f,room*.45f),1.15f,paint.alpha)
        } else if (material == StudioMaterial.WINTER) {
            paint.style = Paint.Style.STROKE
            val cx=x+ux*length*.60f
            val cy=y+uy*length*.60f
            val arm=length*.35f
            for (j in 0..2) {
                val a=angle+j*1.0471976f
                canvas.drawLine(cx-cos(a)*arm,cy-sin(a)*arm,cx+cos(a)*arm,cy+sin(a)*arm,paint)
            }
        } else if (material.gemstone) {
            petal.rewind()
            petal.moveTo(x, y)
            petal.lineTo(x + ux * length * .5f - uy * width * .6f, y + uy * length * .5f + ux * width * .6f)
            petal.lineTo(x + ux * length, y + uy * length)
            petal.lineTo(x + ux * length * .5f + uy * width * .6f, y + uy * length * .5f - ux * width * .6f)
            petal.close()
            paint.style = Paint.Style.FILL
            canvas.drawPath(petal, paint)
        } else if (material in DOT_MATERIALS) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(x+ux*length*.65f,y+uy*length*.65f,minOf(length*.27f,width),paint)
        } else {
            paint.style = Paint.Style.STROKE
            canvas.drawLine(x,y,x+ux*length,y+uy*length,paint)
        }
    }
}

/** Материалы, чья частица декора — круглое пятно, а не штрих. */
private val DOT_MATERIALS = setOf(
    StudioMaterial.BIO, StudioMaterial.LAVA, StudioMaterial.MOCHI,
    StudioMaterial.CLAY, StudioMaterial.OPAL, StudioMaterial.MOLTEN, StudioMaterial.ABYSS, StudioMaterial.AQUARELLE,
)
