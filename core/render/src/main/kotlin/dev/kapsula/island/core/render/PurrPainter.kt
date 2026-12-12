@file:Suppress("MagicNumber")
package dev.kapsula.island.core.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.LightingColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.kapsula.island.core.model.PurrMotion
import dev.kapsula.island.core.model.SceneMotion
import kotlin.math.sin

/** Original cats from the approved concept. Feathered once, shared across all cards. */
object PurrArtwork {
    @Volatile internal var sleeping: Bitmap? = null
        private set
    @Volatile internal var peeking: Bitmap? = null
        private set
    @Volatile internal var calico: Bitmap? = null
        private set
    @Volatile internal var white: Bitmap? = null
        private set

    @Volatile internal var whiteSleeping: Bitmap? = null
        private set
    @Volatile internal var gingerSleeping: Bitmap? = null
        private set

    @Volatile internal var butterfly: Bitmap? = null
        private set
    @Volatile internal var stretching: Bitmap? = null
        private set

    @Volatile internal var seated: Bitmap? = null
        private set

    @Synchronized
    fun release() {
        sleeping = null
        peeking = null
        calico = null
        white = null
        whiteSleeping = null
        gingerSleeping = null
        butterfly = null
        stretching = null
        seated = null
    }

    fun install(context: Context) {
        val poses = sleeping != null && peeking != null && calico != null
        val sleepingPoses = white != null && whiteSleeping != null && gingerSleeping != null
        val extras = butterfly != null && stretching != null && seated != null
        if (poses && sleepingPoses && extras) return
        synchronized(this) { loadPoses(context) }
    }

    /** Decodes only the poses that are still missing, so a warm cache costs nothing. */
    private fun loadPoses(context: Context) {
        if (sleeping == null) sleeping = decode(context, "sleeping-hd.webp") ?: load(context,"sleeping.jpg",true)
        if (peeking == null) peeking = decode(context, "black-peek.webp") ?: load(context,"peeking.jpg",false)
        if (calico == null) calico = decode(context, "calico-perch.webp")
        if (white == null) white = decode(context, "white-peek.webp")
        if (whiteSleeping == null) whiteSleeping = decode(context, "white-sleep.webp")
        if (gingerSleeping == null) gingerSleeping = decode(context, "ginger-sleep.webp")
        if (butterfly == null) butterfly = load(context, "butterfly-reference.webp", true)
        if (stretching == null) stretching = decode(context, "stretching-v2.webp")
        if (seated == null) seated = decode(context, "seated-tabby.webp")
    }

    private fun decode(context: Context, name: String): Bitmap? = runCatching {
        context.assets.open("purr/$name").use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    private fun load(context: Context,name: String,hero: Boolean): Bitmap? = runCatching {
        val source = context.assets.open("purr/$name").use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
        val result = Bitmap.createBitmap(source.width,source.height,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source,0f,0f,paint)
        source.recycle()
        val w=result.width.toFloat();val h=result.height.toFloat()
        paint.xfermode=PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        paint.shader=LinearGradient(0f,0f,w,0f,intArrayOf(Color.TRANSPARENT,Color.WHITE,Color.WHITE,Color.TRANSPARENT),
            if(hero) floatArrayOf(0f,.15f,.92f,1f) else floatArrayOf(0f,.05f,.95f,1f),Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,w,h,paint)
        paint.shader=LinearGradient(0f,0f,0f,h,intArrayOf(Color.TRANSPARENT,Color.WHITE,Color.WHITE,Color.TRANSPARENT),
            if(hero) floatArrayOf(0f,.08f,.87f,1f) else floatArrayOf(0f,.07f,.79f,1f),Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,w,h,paint)
        result
    }.getOrNull()
}

/** Velvet glass, real paw silhouettes, staggered fixed-position steps and softly lit cats. */
@Suppress("TooManyFunctions", "LongParameterList")
class PurrPainter {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val matrix=Matrix()
    private val dest=RectF()
    private val path=Path()
    private val gingerTint = LightingColorFilter(0xFFFFB978.toInt(),0x000B0600)
    private val paw=Path().apply {
        moveTo(0f,-.10f)
        cubicTo(-.20f,-.30f,-.28f,-.08f,-.43f,.10f)
        cubicTo(-.65f,.42f,-.39f,.62f,-.16f,.53f)
        quadTo(0f,.45f,.16f,.53f)
        cubicTo(.39f,.62f,.65f,.42f,.43f,.10f)
        cubicTo(.28f,-.08f,.20f,-.30f,0f,-.10f)
        close()
        addOval(-.67f,-.58f,-.35f,-.10f,Path.Direction.CW)
        addOval(-.31f,-.87f,-.035f,-.29f,Path.Direction.CW)
        addOval(.035f,-.87f,.31f,-.29f,Path.Direction.CW)
        addOval(.35f,-.58f,.67f,-.10f,Path.Direction.CW)
    }
    private val body=LinearGradient(0f,0f,1f,1f,
        intArrayOf(0xFF35264F.toInt(),0xFF1B1737.toInt(),0xFF141229.toInt(),0xFF34203F.toInt()),
        floatArrayOf(0f,.28f,.65f,1f),Shader.TileMode.CLAMP)
    private val glass=LinearGradient(0f,0f,0f,1f,
        intArrayOf(0x65DEC6FF,0x1CB39CE9,0x00FFFFFF,0x00FFFFFF,0x28FFD1A0),
        floatArrayOf(0f,.10f,.32f,.78f,1f),Shader.TileMode.CLAMP)
    private val sky=LinearGradient(0f,0f,1f,1f,
        intArrayOf(0xFF0B0C21.toInt(),0xFF191330.toInt(),0xFF0E1027.toInt(),0xFF241530.toInt()),
        null,Shader.TileMode.CLAMP)
    private val halo=RadialGradient(0f,0f,1f,
        intArrayOf(0x8AFFD2A3.toInt(),0x28FFB985,0x00FFB985),null,Shader.TileMode.CLAMP)
    private val cyanHalo=RadialGradient(0f,0f,1f,
        intArrayOf(0xBB79E8FF.toInt(),0x3973BFFF,0x0073BFFF),null,Shader.TileMode.CLAMP)
    private val violetHalo=RadialGradient(0f,0f,1f,
        intArrayOf(0xBBD3ACFF.toInt(),0x38AB79FF,0x00AB79FF),null,Shader.TileMode.CLAMP)
    private val shade=LinearGradient(0f,0f,1f,0f,
        intArrayOf(0xF5131028.toInt(),0xD2131028.toInt(),0x00131028),
        floatArrayOf(0f,.35f,1f),Shader.TileMode.CLAMP)

    fun drawGlass(canvas:Canvas,bounds:RectF,alpha:Int,active:Boolean=true) {
        if(bounds.isEmpty || alpha<=0)return
        val saved=canvas.save()
        canvas.translate(bounds.left,bounds.top)
        matrix.setScale(bounds.width(),bounds.height());body.setLocalMatrix(matrix)
        paint.style=Paint.Style.FILL;paint.shader=body;paint.alpha=alpha
        canvas.drawRect(0f,0f,bounds.width(),bounds.height(),paint)
        glass.setLocalMatrix(matrix);paint.shader=glass;paint.alpha=(alpha*if(active).9f else .35f).toInt()
        canvas.drawRect(0f,0f,bounds.width(),bounds.height(),paint)
        paint.shader=null
        if(!active) {
            paint.color=0xFF17152E.toInt();paint.alpha=(alpha*.65f).toInt()
            canvas.drawRect(0f,0f,bounds.width(),bounds.height(),paint)
        }
        canvas.restoreToCount(saved)
    }

    fun drawPaw(canvas:Canvas,x:Float,y:Float,r:Float,angle:Float,color:Int,alpha:Int,glow:Float=0f) {
        if(r<=0f||alpha<=0)return
        val saved=canvas.save()
        canvas.translate(x,y);canvas.rotate(angle);canvas.scale(r,r)
        paint.style=Paint.Style.FILL
        if(glow>.01f) {
            val aura = when {
                Color.blue(color) > Color.red(color) + 45 -> cyanHalo
                Color.blue(color) > Color.red(color) -> violetHalo
                else -> halo
            }
            matrix.setScale(2.0f,2.0f);aura.setLocalMatrix(matrix)
            paint.shader=aura;paint.alpha=(alpha*glow).toInt().coerceIn(0,255)
            canvas.drawCircle(0f,0f,2.0f,paint)
        }
        paint.shader=null;paint.color=color;paint.alpha=alpha.coerceIn(0,255)
        canvas.drawPath(paw,paint)
        canvas.restoreToCount(saved)
    }

    fun drawPrints(canvas:Canvas,bounds:RectF,density:Float,time:Long,mode:SceneMotion,
        alpha:Int,seed:Int=0,backdrop:Boolean=false,dense:Boolean=false) {
        val w=bounds.width();val h=bounds.height()
        if(w<4f||h<4f)return
        if(density<=0f||alpha<=0)return
        val saved=canvas.save();canvas.clipRect(bounds);canvas.translate(bounds.left,bounds.top)
        val compact=w<70f*density || h<28f*density
        val expanded = dense && h>=60f*density && w>=100f*density
        val r=printRadius(backdrop,dense,density,h,w)
        if(mode==SceneMotion.STATIC) {
            stampPrints(canvas,w,h,r,alpha,seed,if(backdrop)5 else 1,backdrop,dense)
        } else {
            drawAnimatedTrails(canvas,w,h,r,time,seed,alpha,compact,backdrop,dense,expanded,mode)
        }
        if(!compact) drawGlints(canvas,w,h,density,time,mode,alpha,seed,if(backdrop)24 else if(expanded)14 else 7)
        canvas.restoreToCount(saved)
    }

    /** One or three paw routes depending on the surface: never on a static surface. */
    private fun drawAnimatedTrails(canvas:Canvas,w:Float,h:Float,r:Float,time:Long,seed:Int,alpha:Int,
        compact:Boolean,backdrop:Boolean,dense:Boolean,expanded:Boolean,mode:SceneMotion) {
        drawSteps(canvas,w,h,r,time,seed,alpha,compact,backdrop,dense,mode,false)
        val reverseTrack = !compact && (backdrop || expanded || mode==SceneMotion.FULL)
        if(reverseTrack)
            drawSteps(canvas,w,h,r*.82f,time+1900L,seed+23,alpha,false,backdrop,dense,mode,true)
        if(backdrop && mode==SceneMotion.FULL)
            drawSteps(canvas,w,h,r*.75f,time+3500L,seed+61,alpha,false,true,false,mode,false)
    }

    /** Print size shrinks on dense surfaces and grows on full-bleed backdrops. */
    private fun printRadius(backdrop:Boolean,dense:Boolean,density:Float,h:Float,w:Float):Float =
        minOf(if(backdrop) 9f*density else if(dense) 6.8f*density else 5.8f*density,h*.22f,w*.08f)

    /** Stamps the background paw pattern in four cycling bioluminescent tints. */
    private fun stampPrints(canvas:Canvas,w:Float,h:Float,r:Float,alpha:Int,seed:Int,count:Int,
        backdrop:Boolean,dense:Boolean) {
        val offset=(seed and 0x7fffffff)%97
        repeat(count) { i ->
            val x=w*(.08f+((i*47+offset)%97)/97f*.84f)
            val y=h*(.10f+((i*29+offset+7)%89)/89f*.80f)
            val brightness=if(backdrop).30f else if(dense).34f else .23f
            val glow=if(i%4==0) .38f else 0f
            drawPaw(canvas,x,y,r*(.76f+i%3*.12f),-24f+i%5*12f,printColor(i),
                (alpha*brightness).toInt(),glow)
        }
    }

    private fun printColor(i:Int):Int = when(i%4) {
        0 -> 0xFF74DFFF.toInt()
        1 -> 0xFFC19AE9.toInt()
        2 -> 0xFFE4A5F8.toInt()
        else -> 0xFFFFD2A3.toInt()
    }

    /** Each track lights from amber through lavender to cold bioluminescent cyan. */
    private fun drawSteps(canvas:Canvas,w:Float,h:Float,r:Float,time:Long,seed:Int,alpha:Int,
        compact:Boolean,backdrop:Boolean,dense:Boolean,mode:SceneMotion,reverse:Boolean) {
        val steps=stepCount(compact,dense,backdrop,mode)
        for(i in 0 until steps) {
            val age=PurrMotion.age(time,i,seed)
            val opacity=PurrMotion.opacity(age)
            if(opacity<=0f)continue
            val t=i.toFloat()/maxOf(1,steps-1)
            val x=w*stepX(t,reverse,backdrop,dense)
            val lane = ((seed and 255)%7-3)*.035f
            val y=h*((if(reverse).29f+.35f*t else .76f-.42f*t) + lane + if(i%2==0).06f else -.06f).coerceIn(.10f,.90f)
            val light=PurrMotion.glow(age)
            drawPaw(canvas,x,y,r,if(reverse)35f else 55f,stepColor(i,seed,light),
                (alpha*opacity*(if(dense).97f else .88f)).toInt(),(.25f+light*.75f)*opacity)
        }
    }

    private fun stepCount(compact:Boolean,dense:Boolean,backdrop:Boolean,mode:SceneMotion):Int = when {
        compact && dense -> if(mode==SceneMotion.ECO)4 else 6
        compact -> 3
        backdrop || dense -> if(mode==SceneMotion.ECO)5 else 8
        else -> 6
    }

    /** Trail geometry: reverse tracks run the other way across an expanded backdrop. */
    private fun stepX(t:Float,reverse:Boolean,backdrop:Boolean,dense:Boolean):Float = when {
        reverse -> .87f-.72f*t
        backdrop -> .16f+.68f*t
        dense -> .28f+.64f*t
        else -> .12f+.76f*t
    }

    /** A fresh print is warm amber, then cools through lavender into cyan as it ages. */
    private fun stepColor(i:Int,seed:Int,light:Float):Int {
        val fresh=when ((i+(seed and 7))%3) {
            0 -> 0xFFFFD8AB.toInt()
            1 -> 0xFFE0A6FF.toInt()
            else -> 0xFF88EFFF.toInt()
        }
        val faded=if(i%3==2)0xFF81BFEF.toInt() else 0xFFBA96E5.toInt()
        return blend(faded,fresh,(light*1.5f).coerceIn(0f,1f))
    }

    private fun blend(a:Int,b:Int,t:Float):Int = Color.rgb(
        (Color.red(a)+(Color.red(b)-Color.red(a))*t).toInt(),
        (Color.green(a)+(Color.green(b)-Color.green(a))*t).toInt(),
        (Color.blue(a)+(Color.blue(b)-Color.blue(a))*t).toInt(),
    )

    private fun drawGlints(canvas:Canvas,w:Float,h:Float,density:Float,time:Long,mode:SceneMotion,
        alpha:Int,seed:Int,count:Int) {
        paint.shader=null;paint.style=Paint.Style.FILL
        repeat(if(mode==SceneMotion.ECO)count/2 else count) { i ->
            val shift=(seed and 63)
            val x=w*(.06f+((i*37+shift)%97)/97f*.88f)
            val y=h*(.10f+((i*53+shift)%89)/89f*.80f)
            val pulse=if(mode==SceneMotion.STATIC).55f else .48f+.52f*PurrMotion.breathe(time+i*527L)
            paint.color=if(i%3==0)0xFF92ECFF.toInt() else if(i%3==1)0xFFDCA9FF.toInt() else 0xFFFFD7AE.toInt()
            paint.alpha=(alpha*(.15f+.48f*pulse)).toInt().coerceIn(0,255)
            canvas.drawCircle(x,y,density*(.38f+i%3*.20f),paint)
        }
    }

    fun drawBackdrop(canvas:Canvas,bounds:RectF,density:Float,time:Long,mode:SceneMotion) {
        matrix.setScale(bounds.width(),bounds.height());matrix.postTranslate(bounds.left,bounds.top)
        sky.setLocalMatrix(matrix);paint.style=Paint.Style.FILL;paint.shader=sky;paint.alpha=255
        canvas.drawRect(bounds,paint);paint.shader=null
        drawPrints(canvas,bounds,density,time,mode,205,17,true)
        // Tiny star points, distinct from the paw tracks.
        repeat(26) { i ->
            val x=bounds.left+bounds.width()*((i*37+9)%101)/101f
            val y=bounds.top+bounds.height()*((i*61+7)%103)/103f
            paint.color=0xFFFFDFB7.toInt();paint.alpha=45+i%4*16
            canvas.drawCircle(x,y,density*(.35f+i%3*.2f),paint)
        }
    }

    fun drawCat(canvas:Canvas,bounds:RectF,hero:Boolean,time:Long,mode:SceneMotion,alpha:Int=255,
        gallery:Boolean=false) {
        val bitmap=if(hero)PurrArtwork.sleeping else PurrArtwork.peeking
        if(bitmap==null||bounds.isEmpty)return
        val w=bounds.width();val h=bounds.height()
        val breath=if(mode==SceneMotion.STATIC)0f else PurrMotion.breathe(time)
        val height=if(hero)h*1.01f else h*.47f
        val width=height*bitmap.width/bitmap.height
        val scale=minOf(1f,w*(if(gallery).97f else if(hero).65f else .28f)/width)
        val rw=width*scale;val rh=height*scale
        val right=bounds.right-w*.015f
        val top=if(hero)bounds.bottom-rh else bounds.top+h*.02f
        dest.set(right-rw,top+breath*h*.012f,right,top+rh+breath*h*.012f)
        paint.shader=null;paint.colorFilter=null;paint.style=Paint.Style.FILL;paint.alpha=alpha.coerceIn(0,255)
        canvas.drawBitmap(bitmap,null,dest,paint)
        if(hero && !gallery) {
            matrix.setScale(w*.54f,h);matrix.postTranslate(bounds.left,bounds.top)
            shade.setLocalMatrix(matrix);paint.shader=shade;paint.alpha=245
            canvas.drawRect(bounds,paint);paint.shader=null
        }
    }

    /** How much of the pose hangs above the rim before the rest of the body shows. */
    private fun poseAnchor(variant:Int,calico:Boolean):Float =
        when {
            calico -> .43f
            variant == 0 -> .84f
            variant == 3 -> .66f
            variant == 4 -> .97f
            variant == 5 -> .78f
            else -> .79f
        }

    /** Sleeping poses fall back to the hero render when the lighter art is missing. */
    private fun perchBitmap(variant:Int):Bitmap? = when(variant) {
        0 -> PurrArtwork.peeking
        1 -> PurrArtwork.calico ?: PurrArtwork.peeking
        2 -> PurrArtwork.whiteSleeping ?: PurrArtwork.sleeping
        3 -> PurrArtwork.gingerSleeping ?: PurrArtwork.whiteSleeping ?: PurrArtwork.sleeping
        4 -> PurrArtwork.stretching
        5 -> PurrArtwork.seated
        else -> null
    }

    /** Transparent, independent poses anchored to the top rim, not laid out as icons. */
    fun drawPerched(canvas:Canvas,centerX:Float,edgeY:Float,maxWidth:Float,time:Long,mode:SceneMotion,
        variant:Int) {
        val bitmap=perchBitmap(variant) ?: return
        if(maxWidth<=0f)return
        val calico=variant==1 && PurrArtwork.calico!=null
        val anchor=poseAnchor(variant,calico)
        val width=minOf(maxWidth * if(variant>=2) 1.18f else 1f,
            edgeY / (bitmap.height.toFloat()/bitmap.width) / anchor)
        val height=width*bitmap.height/bitmap.width
        val breath=if(mode==SceneMotion.STATIC)0f else PurrMotion.breathe(time)*.008f
        val top=edgeY-height*anchor
        val saved=canvas.save()
        canvas.translate(centerX,top)
        canvas.scale(1f,1f+breath,0f,height*anchor)
        dest.set(-width*.5f,0f,width*.5f,height)
        paint.shader=null;paint.style=Paint.Style.FILL;paint.alpha=255
        paint.colorFilter=if(variant==3 && PurrArtwork.gingerSleeping==null)gingerTint else null
        canvas.drawBitmap(bitmap,null,dest,paint)
        paint.colorFilter=null
        canvas.restoreToCount(saved)
    }

    /** A compact trail on action buttons, always beneath the text or glyph. */
    fun drawButtonTrail(canvas: Canvas, bounds: RectF, density: Float, time: Long,
        mode: SceneMotion, alpha: Int, selected: Boolean) {
        val w=bounds.width(); val h=bounds.height()
        if(w<12f*density || h<12f*density || alpha<=0) return
        val steps=if(w<48f*density) 2 else if(mode==SceneMotion.ECO) 3 else 4
        val radius=minOf(3.2f*density,h*.13f,w*.085f)
        val seed=(bounds.left.toInt()*13+bounds.top.toInt()*7) and 1023
        for(i in 0 until steps) {
            val age=PurrMotion.buttonAge(time,i,seed)
            val life=buttonLife(i,mode,age)
            if(life<=0f) continue
            val x=bounds.left+w*(.16f+.68f*i/maxOf(1,steps-1))
            val y=bounds.top+h*(if(i%2==0).73f else .29f)
            drawPaw(canvas,x,y,radius,77f,buttonColor(i),
                (alpha*life*if(selected).58f else .38f).toInt(),
                if(mode==SceneMotion.STATIC)0f else PurrMotion.buttonOpacity(age)*.65f)
        }
    }

    /** A static button shows one resting print; otherwise the print fades with its own age. */
    private fun buttonLife(i:Int,mode:SceneMotion,age:Long):Float =
        if(mode==SceneMotion.STATIC) (if(i==0).25f else 0f) else PurrMotion.buttonOpacity(age)

    private fun buttonColor(i:Int):Int = if(i%2==0)0xFF88EFFF.toInt() else 0xFFE0A6FF.toInt()

    /** Quiet luminous cat art, scaled to the available background, never a touch target. */
    fun drawVignette(canvas: Canvas,bounds: RectF,density: Float,time: Long,
        mode: SceneMotion,alpha: Int,featured: Boolean = false,stretch: Boolean = false) {
        val bitmap = (if(stretch) PurrArtwork.stretching else PurrArtwork.butterfly) ?: return
        val maxWidth = minOf(bounds.width()*(if(featured).52f else .44f), (if(featured)130f else 115f)*density)
        val maxHeight = bounds.height()*.96f
        val height = minOf(maxHeight,maxWidth*bitmap.height/bitmap.width)
        val width = height*bitmap.width/bitmap.height
        val visible = !bounds.isEmpty && density>0f && alpha>0 && width>=1f && height>=1f
        if(!visible) return
        val right=bounds.right-2f*density
        val bottom=bounds.bottom-1f*density
        dest.set(right-width,bottom-height,right,bottom)
        val saved=canvas.save()
        canvas.clipRect(bounds)
        paint.shader=null;paint.colorFilter=null;paint.style=Paint.Style.FILL
        paint.alpha=alpha.coerceIn(0,255)
        canvas.drawBitmap(bitmap,null,dest,paint)
        // The actual reference butterfly stays intact. Only its aura breathes.
        if(!stretch && mode!=SceneMotion.STATIC) {
            val pulse=.5f+.5f*PurrMotion.breathe(time)
            val glowRadius=height*.15f
            val x=dest.left+width*.23f
            val y=dest.top+height*.085f
            matrix.setScale(glowRadius,glowRadius);matrix.postTranslate(x,y)
            halo.setLocalMatrix(matrix)
            paint.shader=halo;paint.alpha=(alpha*(.08f+.14f*pulse)).toInt()
            canvas.drawCircle(x,y,glowRadius,paint)
            paint.shader=null
        }
        canvas.restoreToCount(saved)
    }

    /** Ear silhouette remains inside existing safe overlay contour. */
    fun drawEars(canvas:Canvas,bounds:RectF,density:Float,alpha:Int) {
        val h=bounds.height();val w=bounds.width()
        if(w<62f*density||h<18f*density)return
        val d=minOf(h*.24f,7f*density)
        paint.shader=null;paint.style=Paint.Style.STROKE;paint.strokeJoin=Paint.Join.ROUND
        paint.strokeCap=Paint.Cap.ROUND;paint.strokeWidth=maxOf(.8f*density,d*.16f)
        paint.color=0xFFFFD1A5.toInt();paint.alpha=(alpha*.82f).toInt()
        for(i in 0..1) {
            val x=bounds.left+w*(if(i==0).27f else .73f)
            val y=bounds.top+d*1.22f
            path.rewind();path.moveTo(x-d,y);path.quadTo(x-d*.65f,y-d*1.06f,x-d*.40f,y-d)
            path.quadTo(x+d*.14f,y-d*.85f,x+d,y)
            canvas.drawPath(path,paint)
        }
        paint.style=Paint.Style.FILL
    }
}
