@file:Suppress("MagicNumber")
package dev.kapsula.island.core.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.StudioMaterial
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Polished gemstone: narrow, aspect-correct crown facets, dark optical table,
 * directional reflection gradients and localized caustics. No flat color mosaic.
 * Scratch paths, matrices, palette shaders and contour storage are reused.
 */
@Suppress("TooManyFunctions", "LongParameterList", "LargeClass")
class GemstonePainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val face = Path()
    private val ribbon = Path()
    private val outline = RectF()
    private val matrix = Matrix()
    private val outerX = FloatArray(96)
    private val outerY = FloatArray(96)
    private val innerX = FloatArray(96)
    private val innerY = FloatArray(96)
    private var pointCount = 0
    private val tableX = FloatArray(64)
    private val tableY = FloatArray(64)
    private lateinit var transmitted: Array<Shader>
    private lateinit var caustic: Shader
    private lateinit var polish: Shader
    private var material: StudioMaterial? = null
    private var deep = 0
    private var mid = 0
    private var bright = 0
    private var pale = 0
    private var metal = 0
    private lateinit var body: Shader
    private lateinit var silk: Shader
    private lateinit var rim: Shader
    private lateinit var facets: Array<Shader>

    private fun palette(value: StudioMaterial) {
        if (value == material) return
        material = value
        val emerald = value == StudioMaterial.EMERALD
        deep = if (emerald) 0xFF031A12.toInt() else 0xFF170926.toInt()
        mid = if (emerald) 0xFF087B55.toInt() else 0xFF6932A1.toInt()
        bright = value.swatches[0].toInt()
        pale = value.swatches[2].toInt()
        metal = value.swatches[3].toInt()
        body = LinearGradient(0f, 0f, 0f, 1f,
            intArrayOf(mid, deep, mix(deep,mid,.30f), deep, mid),
            floatArrayOf(0f, .24f, .48f, .77f, 1f), Shader.TileMode.CLAMP)
        silk = LinearGradient(0f, 0f, 0f, 1f,
            intArrayOf(deep and 0x00FFFFFF, mid, bright, mid, deep and 0x00FFFFFF),
            floatArrayOf(0f,.24f,.49f,.74f,1f), Shader.TileMode.CLAMP)
        rim = LinearGradient(0f, 0f, 0f, 1f,
            intArrayOf(pale, mid, deep, bright, pale),
            floatArrayOf(0f,.14f,.55f,.92f,1f), Shader.TileMode.CLAMP)
        facets = arrayOf(
            facet(Color.WHITE, bright, deep),
            facet(pale, bright, deep),
            facet(mid, deep, mid),
            facet(bright, pale, mid),
            facet(mid, bright, deep),
            facet(metal, bright, deep),
        )
        // Light transmission through the interior. Each plane has its own
        // oriented gradient with a transparent tail, not a solid painted triangle.
        transmitted = arrayOf(
            facet(pale, bright, bright and 0x00FFFFFF),
            facet(bright, mid, mid and 0x00FFFFFF),
            facet(mid, deep, deep and 0x00FFFFFF),
            facet(mix(bright,metal,.30f), mid, mid and 0x00FFFFFF),
        )
        caustic = RadialGradient(0f,0f,1f,
            intArrayOf(Color.WHITE,pale,withAlpha(bright,125),withAlpha(bright,0)),
            floatArrayOf(0f,.065f,.30f,1f),Shader.TileMode.CLAMP)
        polish = LinearGradient(0f,0f,0f,1f,
            intArrayOf(withAlpha(pale,130),withAlpha(bright,0),withAlpha(bright,0),withAlpha(pale,68)),
            floatArrayOf(0f,.12f,.85f,1f),Shader.TileMode.CLAMP)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or (alpha.coerceIn(0,255) shl 24)

    private fun mix(a: Int,b: Int,t: Float): Int = Color.rgb(
        (Color.red(a)+(Color.red(b)-Color.red(a))*t).toInt(),
        (Color.green(a)+(Color.green(b)-Color.green(a))*t).toInt(),
        (Color.blue(a)+(Color.blue(b)-Color.blue(a))*t).toInt(),
    )

    private fun facet(a: Int, b: Int, c: Int): Shader =
        LinearGradient(0f,0f,0f,1f,intArrayOf(a,b,c),
            floatArrayOf(0f,.24f,1f),Shader.TileMode.CLAMP)

    fun drawSurface(canvas: Canvas, bounds: RectF, material: StudioMaterial,
        density: Float, alpha: Int, accent: Boolean = false, phase: Float = 1f,
        dimmed: Boolean = false, cornerRadius: Float = -1f) {
        val w = bounds.width()
        val h = bounds.height()
        if (w < 1f || h < 1f) return
        if (density <= 0f || alpha <= 0) return
        palette(material)
        val saved = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left,bounds.top)
        val short = minOf(w,h)
        val radius = if (cornerRadius >= 0f) cornerRadius.coerceIn(0f,short*.5f)
            else minOf(23f*density,short*.46f)
        val depth = minOf(short * .24f, 13f*density)
        val intensity = if (dimmed) alpha * .30f else alpha * if (accent) .96f else .79f
        setVertical(body,h)
        paint.style = Paint.Style.FILL
        paint.shader = body
        paint.alpha = (alpha * .88f).toInt()
        canvas.drawRect(0f,0f,w,h,paint)
        paint.shader = null
        drawTable(canvas,w,h,density,intensity,accent)
        buildContour(w,h,radius,depth,density)
        drawCrown(canvas,intensity,depth)
        setVertical(polish,h)
        paint.style = Paint.Style.FILL
        paint.shader = polish
        paint.alpha = (intensity * .74f).toInt()
        canvas.drawRect(0f,0f,w,h,paint)
        paint.shader = null
        drawRim(canvas,w,h,radius,density,intensity)
        if (!dimmed) {
            val glint = (intensity * (.70f + .30f * phase.coerceIn(0f,1f))).toInt()
            val edge = minOf(depth, radius*.75f).coerceAtLeast(density)
            specular(canvas,edge*1.45f,edge*.50f,edge*2.1f,edge*.88f,glint)
            specular(canvas,w*.53f,density*1.2f,depth*2.4f,depth*.45f,(glint*.83f).toInt())
            specular(canvas,w-edge*1.45f,h-edge*.62f,edge*2.0f,edge*.90f,glint)
            specular(canvas,w*.30f,h-density*1.2f,depth*2f,depth*.46f,(glint*.72f).toInt())
        }
        canvas.restoreToCount(saved)
    }

    /**
     * A complete, irregular internal triangulation. Transparent gradient faces
     * extend through the body so the glass table is never an empty dark panel.
     * Smaller controls get fewer planes; no per-frame list or bitmap allocation.
     */
    private fun drawTable(canvas: Canvas,w: Float,h: Float,density: Float,alpha: Float,accent: Boolean) {
        val compact = w <= h*1.6f && minOf(w,h) < 65f*density
        val cols = if (compact) 3 else (w / (54f*density)).toInt().coerceIn(3,7)
        val rows = if (compact) 3 else (h / (64f*density)).toInt().coerceIn(2,6)
        val stride = cols+1
        fillTableGrid(w,h,cols,rows,stride)
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val a=row*stride+col
                val b=a+1
                val c=a+stride
                val d=c+1
                val edge = col == 0 || col == cols-1 || row == 0 || row == rows-1
                val gain = alpha * if (compact) .46f else if (edge) .43f else .23f
                if ((row+col)%2 == 0) {
                    tableFace(canvas,a,b,d,gain, row*3+col,accent)
                    tableFace(canvas,a,d,c,gain,row+col*5+2,accent)
                } else {
                    tableFace(canvas,a,b,c,gain,row*3+col,accent)
                    tableFace(canvas,b,d,c,gain,row+col*5+2,accent)
                }
            }
        }
    }

    /** Vertex grid with a deterministic jitter inside the panel; the outer rim stays on the bounds. */
    private fun fillTableGrid(w: Float,h: Float,cols: Int,rows: Int,stride: Int) {
        for (row in 0..rows) {
            for (col in 0..cols) {
                val i = row*stride+col
                val jitterX = if (col == 0 || col == cols) 0f else (((i*37+11)%17)-8)*.033f
                val jitterY = if (row == 0 || row == rows) 0f else (((i*23+7)%13)-6)*.037f
                tableX[i] = (col+jitterX)*w/cols
                tableY[i] = (row+jitterY)*h/rows
            }
        }
    }

    private fun tableFace(canvas: Canvas,a: Int,b: Int,c: Int,alpha: Float,index: Int,accent: Boolean) {
        val ax=tableX[a];val ay=tableY[a]
        val bx=tableX[b];val by=tableY[b]
        val cx=tableX[c];val cy=tableY[c]
        val shader = transmitted[index%transmitted.size]
        // Different reflection vectors across neighboring planes.
        if (index%2 == 0) orient(shader,ax,ay,(bx+cx)*.5f,(by+cy)*.5f,1f)
        else orient(shader,cx,cy,(ax+bx)*.5f,(ay+by)*.5f,1f)
        triangle(canvas,ax,ay,bx,by,cx,cy,shader,
            (alpha * if (accent) 1f else .83f).toInt())
    }

    /** Physical dp-sized facets: long cards get more small planes, not wider triangles. */
    private fun buildContour(w: Float,h: Float,r: Float,depth: Float,density: Float) {
        pointCount = 0
        val innerR = (r-depth).coerceAtLeast(0f)
        val step = maxOf(25f*density, depth*2.4f)
        val horizontal = ((w-2f*r)/step).toInt().coerceIn(1,20)
        val vertical = ((h-2f*r)/step).toInt().coerceIn(1,14)
        for (corner in 0..3) {
            val cx = if (corner == 0 || corner == 3) r else w-r
            val cy = if (corner < 2) r else h-r
            val ix = if (corner == 0 || corner == 3) depth+innerR else w-depth-innerR
            val iy = if (corner < 2) depth+innerR else h-depth-innerR
            val start = (-PI + corner*PI/2).toFloat()
            for (j in 0..4) {
                val a = start + j*(PI/8).toFloat()
                val ux = cos(a); val uy = sin(a)
                addPoint(cx+ux*r,cy+uy*r,ix+ux*innerR,iy+uy*innerR)
            }
            val segments = if (corner % 2 == 0) horizontal else vertical
            for (j in 1 until segments) {
                addSide(corner,j.toFloat()/segments,w,h,r,depth,innerR)
            }
        }
    }

    /** One point of the straight side that follows the rounded corner. */
    private fun addSide(corner: Int,t: Float,w: Float,h: Float,r: Float,depth: Float,innerR: Float) {
        when (corner) {
            0 -> addPoint(r+(w-2f*r)*t,0f,depth+innerR+(w-2f*depth-2f*innerR)*t,depth)
            1 -> addPoint(w,r+(h-2f*r)*t,w-depth,depth+innerR+(h-2f*depth-2f*innerR)*t)
            2 -> addPoint(w-r-(w-2f*r)*t,h,w-depth-innerR-(w-2f*depth-2f*innerR)*t,h-depth)
            else -> addPoint(0f,h-r-(h-2f*r)*t,depth,h-depth-innerR-(h-2f*depth-2f*innerR)*t)
        }
    }

    private fun addPoint(x: Float,y: Float,ix: Float,iy: Float) {
        outerX[pointCount] = x; outerY[pointCount] = y
        innerX[pointCount] = ix; innerY[pointCount] = iy
        pointCount++
    }

    private fun drawCrown(canvas: Canvas,alpha: Float,depth: Float) {
        for (i in 0 until pointCount) {
            val j = (i+1)%pointCount
            val ax=outerX[i]; val ay=outerY[i]
            val bx=outerX[j]; val by=outerY[j]
            val ix=innerX[i]; val iy=innerY[i]
            val jx=innerX[j]; val jy=innerY[j]
            val mx=(ax+bx)*.5f; val my=(ay+by)*.5f
            val nx=(ix+jx)*.5f; val ny=(iy+jy)*.5f
            val tint = when {
                i%9==0 -> 0
                i%13==0 -> 5
                else -> 1+i%4
            }
            val shader = facets[tint]
            orient(shader,mx,my,nx,ny,depth)
            triangle(canvas,ax,ay,bx,by,ix,iy,shader,(alpha*.96f).toInt())
            val second = facets[if (i%4==0) 3 else 2]
            orient(second,mx,my,nx,ny,depth)
            triangle(canvas,bx,by,jx,jy,ix,iy,second,(alpha*.86f).toInt())
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = depth*.035f
            paint.color = pale
            paint.alpha = (alpha * if(i%4==0) .36f else .11f).toInt()
            canvas.drawLine(ax,ay,ix,iy,paint)
        }
    }

    private fun drawRim(canvas: Canvas,w: Float,h: Float,r: Float,density: Float,alpha: Float) {
        val inset = minOf(minOf(w,h)*.08f,1.1f*density)
        outline.set(inset,inset,w-inset,h-inset)
        paint.style = Paint.Style.STROKE
        setVertical(rim,h)
        paint.shader = rim
        paint.strokeWidth = inset * .82f
        paint.alpha = (alpha*.90f).toInt()
        val rr=(r-inset).coerceAtLeast(0f)
        canvas.drawRoundRect(outline,rr,rr,paint)
        paint.shader = null
        // A hairline reflection just inside the material, not a thick outline.
        paint.color = pale
        paint.alpha = (alpha*.47f).toInt()
        paint.strokeWidth = inset*.32f
        outline.inset(inset*.65f,inset*.65f)
        val inner = (rr-inset*.65f).coerceAtLeast(0f)
        canvas.drawRoundRect(outline,inner,inner,paint)
        paint.style = Paint.Style.FILL
    }

    private fun setVertical(shader: Shader,height: Float) {
        matrix.setScale(1f,height.coerceAtLeast(1f))
        shader.setLocalMatrix(matrix)
    }

    /** Maps gradient's y axis to the facet normal in device pixels. */
    private fun orient(shader: Shader,x: Float,y: Float,ix: Float,iy: Float,fallback: Float) {
        val dx=ix-x; val dy=iy-y
        val length=sqrt(dx*dx+dy*dy)
        matrix.reset()
        if(length>.001f) {
            matrix.setScale(length,length)
            matrix.postRotate(Math.toDegrees(kotlin.math.atan2(dy,dx).toDouble()).toFloat()-90f)
        } else matrix.setScale(fallback,fallback)
        matrix.postTranslate(x,y)
        shader.setLocalMatrix(matrix)
    }

    private fun triangle(canvas: Canvas,ax: Float,ay: Float,bx: Float,by: Float,
        cx: Float,cy: Float,shader: Shader,alpha: Int) {
        face.rewind()
        face.moveTo(ax,ay);face.lineTo(bx,by);face.lineTo(cx,cy);face.close()
        paint.style=Paint.Style.FILL
        paint.shader=shader
        paint.alpha=alpha.coerceIn(0,255)
        canvas.drawPath(face,paint)
        paint.shader=null
    }

    fun drawBackdrop(canvas: Canvas,bounds: RectF,material: StudioMaterial,strength: Float) {
        val w=bounds.width(); val h=bounds.height()
        if(w<1f || h<1f || strength<=0f)return
        palette(material)
        val saved=canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left,bounds.top)
        val alpha=(strength.coerceIn(0f,1f)*255).toInt()
        val short=minOf(w,h)
        drawRibbons(canvas,w,h,alpha)
        for(i in 0..8) {
            val x=w*if(i%2==0) .07f+i*.013f else .94f-i*.011f
            val y=h*(.06f+i*.111f)
            val radius=short*if(i%4==0) .085f else .023f+i%3*.008f
            drawGem(canvas,x,y,radius,i*29f-19f,(alpha*.75f).toInt())
        }
        paint.style=Paint.Style.FILL
        paint.shader=null
        repeat(155) { i ->
            val x=w*(((i*37+13)%163)/163f)
            val y=h*(((i*61+7)%167)/167f)
            paint.color=if(i%11==0)pale else bright
            paint.alpha=(alpha*(.12f+i%5*.095f)).toInt()
            canvas.drawCircle(x,y,short*(.0008f+i%3*.0007f),paint)
        }
        canvas.restoreToCount(saved)
    }

    fun drawHero(canvas: Canvas,bounds: RectF,material: StudioMaterial,density: Float) {
        if(bounds.width()<1f || bounds.height()<1f)return
        drawSurface(canvas,bounds,material,density,255,true)
        val saved=canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left,bounds.top)
        val w=bounds.width();val h=bounds.height()
        drawRibbons(canvas,w,h,155)
        val radius=minOf(w*.29f,h*.64f)
        drawGem(canvas,w*.81f,h*.51f,radius,-19f,255)
        drawGem(canvas,w*.74f,h*.80f,radius*.35f,23f,215)
        drawGem(canvas,w*.94f,h*.24f,radius*.20f,40f,180)
        canvas.restoreToCount(saved)
    }

    /** Thin transparent ribbons with a graded cross section and narrow reflected light. */
    private fun drawRibbons(canvas: Canvas,w: Float,h: Float,alpha: Int) {
        for(i in 0..2) {
            val saved=canvas.save()
            canvas.translate(0f,h*(.18f+i*.32f))
            canvas.scale(w,minOf(h*.20f,w*.30f))
            ribbon.rewind()
            ribbon.moveTo(-.10f,.40f)
            ribbon.cubicTo(.18f,-.48f,.72f,1.45f,1.10f,-.46f)
            ribbon.cubicTo(.76f,1.66f,.18f,-.21f,-.10f,.57f)
            ribbon.close()
            matrix.reset();silk.setLocalMatrix(matrix)
            paint.shader=silk;paint.style=Paint.Style.FILL;paint.alpha=(alpha*.23f).toInt()
            canvas.drawPath(ribbon,paint)
            paint.shader=null;paint.style=Paint.Style.STROKE
            paint.color=metal;paint.strokeWidth=.0018f;paint.alpha=(alpha*.18f).toInt()
            canvas.drawPath(ribbon,paint)
            canvas.restoreToCount(saved)
        }
    }

    /** Crown, table and pavilion share the vertices of a coherent brilliant-cut jewel. */
    private fun drawGem(canvas: Canvas,x: Float,y: Float,radius: Float,rotation: Float,alpha: Int) {
        if(radius<1f || alpha<=0)return
        val saved=canvas.save()
        canvas.translate(x,y);canvas.rotate(rotation);canvas.scale(radius,radius)
        for(i in 0..7) {
            val a=(-PI/2+i*PI/4).toFloat()
            val b=a+(PI/4).toFloat()
            val ax=cos(a)*.85f;val ay=sin(a)*.96f
            val bx=cos(b)*.85f;val by=sin(b)*.96f
            val ix=ax*.52f;val iy=ay*.48f
            val jx=bx*.52f;val jy=by*.48f
            val shader=facets[if(i==7 || i==0)0 else 1+i%4]
            orient(shader,(ax+bx)*.5f,(ay+by)*.5f,(ix+jx)*.5f,(iy+jy)*.5f,.3f)
            triangle(canvas,ax,ay,bx,by,ix,iy,shader,alpha)
            val next=facets[if(i%3==0)3 else 2]
            orient(next,bx,by,ix,iy,.3f)
            triangle(canvas,bx,by,jx,jy,ix,iy,next,alpha)
            val table=facets[if(i%3==0)1 else 4]
            orient(table,ix,iy,.04f,-.07f,.3f)
            triangle(canvas,ix,iy,jx,jy,.04f,-.07f,table,alpha)
            paint.color=pale;paint.alpha=(alpha*.35f).toInt()
            paint.strokeWidth=.009f;paint.style=Paint.Style.STROKE
            canvas.drawLine(ax,ay,bx,by,paint)
        }
        specular(canvas,-.32f,-.54f,.36f,.23f,alpha)
        specular(canvas,.43f,.39f,.24f,.16f,(alpha*.83f).toInt())
        canvas.restoreToCount(saved)
    }

    /** Faceted jewel for the switch/slider thumb. No icon or camera motif. */
    fun drawKnob(canvas: Canvas,bounds: RectF,material: StudioMaterial,checked: Boolean) {
        palette(material)
        val short = minOf(bounds.width(),bounds.height())
        if (short < 1f) return
        val saved = canvas.save()
        canvas.clipRect(bounds)
        val cx=bounds.centerX();val cy=bounds.centerY()
        paint.style=Paint.Style.FILL
        paint.shader=null
        paint.color=if(checked) mid else deep
        paint.alpha=255
        canvas.drawCircle(cx,cy,short*.5f,paint)
        drawGem(canvas,cx,cy,short*.53f,-12f,if(checked)255 else 100)
        canvas.restoreToCount(saved)
    }

    private fun specular(canvas: Canvas,x: Float,y: Float,rx: Float,ry: Float,alpha: Int) {
        val saved=canvas.save()
        canvas.translate(x,y);canvas.scale(rx,ry)
        paint.style=Paint.Style.FILL;paint.shader=caustic;paint.alpha=alpha.coerceIn(0,255)
        canvas.drawCircle(0f,0f,1f,paint)
        paint.shader=null;paint.color=Color.WHITE;paint.alpha=(alpha*.76f).toInt()
        canvas.drawOval(-.42f,-.075f,.42f,.075f,paint)
        canvas.restoreToCount(saved)
    }
}
