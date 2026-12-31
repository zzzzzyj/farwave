package dev.farwave.radio

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

enum class Finish { CARBON, IVORY }

internal open class Cabinet(finish: Finish) {
    protected val ivory = finish == Finish.IVORY
    protected val p = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val noise = BitmapShader(Bitmap.createBitmap(IntArray(192*192) {
        val a = Random.nextInt(if (ivory) 12 else 9)
        (a shl 24) or if (Random.nextBoolean()) 0xffffff else 0
    },192,192,Bitmap.Config.ARGB_8888),Shader.TileMode.REPEAT,Shader.TileMode.REPEAT).apply {
        setLocalMatrix(Matrix().apply { setScale(.46f,.46f) })
    }

    protected fun vertical(y0: Float,y1: Float,vararg colors: Long) =
        LinearGradient(0f,y0,0f,y1,colors.map { it.toInt() }.toIntArray(),null,Shader.TileMode.CLAMP)

    protected fun Canvas.round(x: Float,y: Float,w: Float,h: Float,r: Float, color: Long) {
        p.color = color.toInt()
        drawRoundRect(x,y,x+w,y+h,r,r,p)
    }
    protected fun Canvas.round(x: Float,y: Float,w: Float,h: Float,r: Float, shader: Shader) {
        p.color = Color.WHITE
        p.shader = shader
        drawRoundRect(x,y,x+w,y+h,r,r,p)
        p.shader = null
    }
    fun surface(c: Canvas, width: Float, height: Float) = with(c) {
        val body = if (ivory) intArrayOf(0xfffff9ef.toInt(),0xfff2ece1.toInt(),0xffded6ca.toInt())
            else intArrayOf(0xff434345.toInt(),0xff303033.toInt(),0xff252527.toInt())
        round(0f,0f,width,height,0f,RadialGradient(4f,20f,max(height,width)*1.14f,body,null,Shader.TileMode.CLAMP))
        round(0f,0f,width,height,0f,noise)
    }
}

internal class ReceiverSkin(val deck: Deck, finish: Finish) : Cabinet(finish) {
    val roller = Thumbwheel(ivory)
    private val regular = Typeface.create("sans-serif",Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium",Typeface.NORMAL)
    private val print = if (ivory) 0xff665c51.toInt() else 0xffb5aea4.toInt()
    private val orange = 0xffed8c49.toInt()

    private val keyRim = if (ivory) vertical(-18f,18f,0xffb3a999,0xfffffdf6)
        else vertical(-18f,18f,0xff161618,0xff555559)
    private val keyEdge = if (ivory) vertical(-17f,17f,0xfffffdf6,0xffd2c9ba)
        else vertical(-17f,17f,0xff555559,0xff2d2d30)
    private val keyFace = if (ivory) vertical(-16f,16f,0xfff4eee3,0xffeae3d7)
        else vertical(-16f,16f,0xff39393c,0xff303033)
    private val innerShade = vertical(-17f,-12f,if (ivory) 0x26160f08 else 0x54000000,0x00000000)
    private val powerMark = Path().apply {
        addArc(-6.1f,-5.45f,6.1f,6.75f,-53f,286f)
        moveTo(0f,-6.9f)
        lineTo(0f,-.3f)
    }

    fun powerKey(c: Canvas, lift: Float, light: Float) = with(c) {
        // Keep the fine seam visible even when the switch is latched.
        val raised = lift.coerceIn(0f,1f)
        val inset = (-lift).coerceIn(0f,1f)
        if (raised > 0f) {
            for (i in 1..3) {
                val spread = i*.55f
                val shade = Color.argb(((if (ivory) 8 else 17)*raised).roundToInt(),10,8,6)
                round(-18f-spread,-18f-spread+1.3f*raised,36f+spread*2,36f+spread*2,
                    7.5f+spread,shade.toLong())
            }
        }
        round(-18.1f,-17.95f,36.2f,36.2f,7.7f,keyRim)
        round(-17.5f,-17.5f,35f,35f,7f,if (ivory) 0xffa79d8f else 0xff17171a)
        save()
        translate(0f,-lift)
        if (raised > 0f) {
            round(-16.65f,-16.65f,33.3f,33.3f+1.15f*raised,6f,if (ivory) 0xffbcb2a3 else 0xff202023)
        }
        round(-16.65f,-16.65f,33.3f,33.3f,6f,keyEdge)
        round(-16.15f,-16f,32.3f,32.3f,5.6f,keyFace)
        round(-16.15f,-16f,32.3f,32.3f,5.6f,noise)
        if (inset > 0f) {
            val shade = Color.argb(((if (ivory) 11 else 28)*inset).roundToInt(),15,12,8)
            round(-16.65f,-16.65f,33.3f,33.3f,6f,shade.toLong())
            p.color = Color.WHITE
            p.alpha = (255*inset).roundToInt()
            p.shader = innerShade
            drawRoundRect(-16.65f,-16.65f,16.65f,16.65f,6f,6f,p)
            p.shader = null
        }
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 1.65f
        p.color = if (ivory) 0xff968d80.toInt() else 0xff777679.toInt()
        drawPath(powerMark,p)
        // Tint the etched mark only, leaving the matte cap unlit.
        p.color = if (ivory) 0xffc57632.toInt() else 0xfff3ac63.toInt()
        p.alpha = (184*light).roundToInt()
        drawPath(powerMark,p)
        p.style = Paint.Style.FILL
        restore()
    }

    private fun Canvas.label(text: String,x: Float,y: Float,size: Float,color: Int,
                             tracking: Float = 0f, maxWidth: Float = 350f, strong: Boolean = false) {
        p.color = color
        p.typeface = if (strong) medium else regular
        p.textSize = size
        p.letterSpacing = tracking
        p.textAlign = Paint.Align.CENTER
        val measured = p.measureText(text)
        if (measured > maxWidth) p.textSize = max(13f, size*maxWidth/measured)
        val value = if (p.measureText(text) <= maxWidth) text else
            text.take(p.breakText(text,true,maxWidth-p.measureText("…"),null))+"…"
        drawText(value,x,y-(p.ascent()+p.descent())*.5f,p)
        p.letterSpacing = 0f
    }

    // This whole layer is recorded once per size/finish, independently of wheel motion.
    fun housing(c: Canvas) = with(c) {
        surface(this,deck.width,deck.height)
        label("FARWAVE",deck.glassLeft+55f,deck.header,11.8f,print,.51f,130f,true)
        val top = deck.glassTop
        val gh = deck.glassHeight
        val w = deck.glassWidth
        save()
        translate(deck.glassLeft,0f)
        round(-1f,top-2f,w+2f,gh+5f,22f,vertical(top,top+gh,
            if(ivory) 0xffa99a8a else 0xff121213,if(ivory) 0xfffffef9 else 0xff616164))
        round(0f,top,w,gh+1f,21f,0xff070708)
        round(1.5f,top+2.2f,w-3f,gh-2.5f,20f,LinearGradient(4f,top,w*.79f,top+gh,
            if(ivory) 0xff312c27.toInt() else 0xff252321.toInt(),0xff101010.toInt(),Shader.TileMode.CLAMP))
        round(2f,top+2f,w-4f,gh-3f,20f,vertical(top,top+gh,0x44000000,0x01000000,0x04000000,0x0bffefda))
        restore()
        grille(this)
    }

    private fun grille(c: Canvas) {
        val space = deck.grilleBottom - deck.grilleTop - 5f
        val step = if (deck.landscape) 9f else 10f
        val rows = (space / (step*.866f)).roundToInt()
        if (rows < 1) return
        val y0 = deck.grilleTop+2.5f
        val cols = ceil(deck.grilleWidth/(2*step)).toInt()
        val xs = ArrayList<Float>()
        for (row in 0..rows) {
            val y = row * space / rows
            val dy = (26f-min(y,space-y)).coerceAtLeast(0f)
            val half = deck.grilleWidth/2-26f+sqrt(676f-dy*dy)
            for (col in -cols..cols) {
                val x = (col+(row%2)*.5f)*step
                if (abs(x) <= half) { xs.add(deck.grilleX+x); xs.add(y0+y) }
            }
        }
        val holes = xs.toFloatArray()
        p.strokeCap = Paint.Cap.ROUND
        fun dots(dy: Float,r: Float,color: Long) {
            c.save()
            c.translate(0f,dy)
            p.strokeWidth = r
            p.color = color.toInt()
            c.drawPoints(holes,p)
            c.restore()
        }
        dots(.63f,4.95f,if(ivory) 0xc5ffffff else 0x33ffffff)
        dots(0f,4.65f,if(ivory) 0xffa29685 else 0xff18181a)
        dots(-.12f,3.85f,if(ivory) 0xff4e463e else 0xff09090a)
        dots(-.48f,2.9f,if(ivory) 0xff39352e else 0xff060606)
    }

    fun led(c: Canvas, level: Float) = with(c) {
        val x = deck.glassLeft+126f
        val y = deck.header
        p.color = if (ivory) 0xffa69580.toInt() else 0xff141312.toInt()
        drawCircle(x,y,3.1f,p)
        if (level > .02f) {
            p.color = Color.WHITE
            p.alpha = (level*255).toInt()
            p.shader = RadialGradient(x,y,13f,0xafff8632.toInt(),0x00ff8532,Shader.TileMode.CLAMP)
            drawCircle(x,y,13f,p)
            p.shader = null
            p.color = Color.argb((level*255).toInt(),255,196,103)
            drawCircle(x,y,2.3f,p)
        }
    }

    private val needle = vertical(-1f,1f,0xffffac50,0xffffd692,0xffff9539)
    private val reflection = RadialGradient(0f,0f,1f,0x61ff8f31,0x00ff8f31,Shader.TileMode.CLAMP)

    private fun Canvas.pointer(length: Float, upright: Boolean) {
        save()
        if (upright) rotate(-90f)
        save()
        scale(length*.78f,8f)
        round(-1f,-1f,2f,2f,1f,reflection)
        restore()
        round(-length/2,-1f,length,2f,1f,needle)
        restore()
    }

    fun scale(c: Canvas, channel: Int, count: Int, offset: Float) = with(c) {
        val gh = deck.glassHeight
        if (deck.landscape) {
            verticalRuler(this,channel,count,offset)
            return@with
        }
        val base = deck.glassTop + gh*.39f
        val half = deck.glassWidth/2-15f
        val pitch = Tuning.pitch
        save()
        translate(deck.glassLeft+deck.glassWidth/2-200f,0f)
        save()
        clipRect(200f-half,deck.glassTop,200f+half,base+gh*.17f)
        for (tick in -24..24) {
            val value = channel+tick/8f
            if (count < 5 && value !in 1f..count.toFloat()) continue
            val x = 200f + (tick/8f-offset)*pitch
            val major = tick%8 == 0
            val long = tick%4 == 0
            val alpha = ((165f-abs(x-200f)*.36f) * ((half-abs(x-200f))/16f).coerceIn(0f,1f)).roundToInt().coerceIn(0,255)
            if (major) {
                val num = wrapped(value.toInt()-1,count)+1
                val color = if (abs(x-200f)<pitch*.38f) 0xffffd6a3.toInt() else Color.argb((alpha*1.75f).toInt().coerceAtMost(238),210,195,177)
                label(num.toString().padStart(2,'0'),x,base-gh*.16f,12.5f,color,.03f,58f)
            }
            p.strokeWidth = if (major) 1.15f else .78f
            p.color = Color.argb(alpha,217,202,183)
            drawLine(x,base,x,base-gh*(if (major) .092f else if (long) .057f else .031f),p)
        }
        translate(200f,base)
        pointer(gh*.21f,upright=true)
        restore()
        restore()
    }

    // Vertical travel follows the right-hand wheel. Tick labels stay upright.
    private fun verticalRuler(c: Canvas, channel: Int, count: Int, offset: Float) = with(c) {
        val half = deck.glassHeight/2-14f
        val center = deck.glassTop+deck.glassHeight/2
        val x = deck.glassLeft+deck.glassWidth-57f
        val pitch = half*.46f
        save()
        clipRect(x-23f,center-half,x+53f,center+half)
        for (tick in -24..24) {
            val value = channel+tick/8f
            if (count < 5 && value !in 1f..count.toFloat()) continue
            val distance = (tick/8f-offset)*pitch
            val y = center+distance
            val fade = ((half-abs(distance))/16f).coerceIn(0f,1f)
            if (fade == 0f) continue
            val major = tick%8 == 0
            if (major) {
                val num = wrapped(value.toInt()-1,count)+1
                val color = if (abs(distance)<pitch*.4f) 0xffffd6a3.toInt()
                    else Color.argb((fade*205).toInt(),210,195,177)
                label(num.toString().padStart(2,'0'),x+32f,y,12f,color,.03f,31f)
            }
            p.strokeWidth = if (major) 1.15f else .78f
            p.color = Color.argb((fade*155).toInt(),217,202,183)
            drawLine(x,y,x+when { major -> 15f; tick%4==0 -> 10f; else -> 5f },y,p)
        }
        translate(x,center)
        pointer(32f,upright=false)
        restore()
    }

    fun station(c: Canvas,name: String, line: String, sleep: Boolean) = with(c) {
        val gh = deck.glassHeight
        val y = deck.glassTop
        if (deck.landscape) {
            // Reserve 80 units for the dial, borrowing from the left inset for six-character names.
            val usable = max(88f,deck.glassWidth-96f)
            val x = deck.glassLeft+deck.glassWidth-80f-usable/2
            label(name,x,y+gh*.45f,26f,0xffffb262.toInt(),.035f,usable,true)
            // Keep the time or recovery hint visible on short landscape displays.
            val detailY = y+gh*.61f
            val detailColor = 0xffc6b9a8.toInt()
            val separator = line.lastIndexOf('·')
            p.typeface = regular
            p.textSize = 13f
            p.letterSpacing = .025f
            if (separator > 0 && p.measureText(line) > usable) {
                label(line.substring(0,separator).trimEnd(),x,detailY,14f,detailColor,.025f,usable)
                label(line.substring(separator+1).trimStart(),x,detailY+17f,14f,detailColor,.025f,usable)
            } else {
                label(line,x,detailY,14f,detailColor,.025f,usable)
            }
            if (sleep) {
                p.color = orange
                drawCircle(x,y+gh*.79f,5.4f,p)
                p.color = 0xff161514.toInt()
                drawCircle(x+2.5f,y+gh*.79f-1f,5f,p)
            }
            return@with
        }
        val x = deck.glassLeft+deck.glassWidth/2
        val usable = deck.glassWidth-36f
        label(name,x,y+gh*.65f,26f,0xffffb262.toInt(),.035f,usable,true)
        label(line,x,y+gh*.818f,14f,0xffc6b9a8.toInt(),.035f,if (sleep) usable-34f else usable)
        if (sleep) {
            p.color = orange
            val cy = y+gh*.82f
            drawCircle(x+usable/2-7f,cy,5.4f,p)
            p.color = 0xff161514.toInt()
            drawCircle(x+usable/2-4.5f,cy-1.8f,5f,p)
        }
    }

    fun gear(c: Canvas, pressed: Boolean) = with(c) {
        save()
        scale(.85f,.85f)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.45f
        p.strokeJoin = Paint.Join.ROUND
        p.color = print
        p.alpha = if (pressed) 210 else 114
        val outline = Path()
        for (i in 0 until 8) {
            for (j in 0..3) {
                val a = (i*4+j)*PI/16
                val r = if (j==1 || j==2) 9.2f else 7.1f
                val x = sin(a).toFloat()*r
                val y = cos(a).toFloat()*r
                if (i+j==0) outline.moveTo(x,y) else outline.lineTo(x,y)
            }
        }
        outline.close()
        drawPath(outline,p)
        drawCircle(0f,0f,3f,p)
        p.style = Paint.Style.FILL
        p.alpha = 255
        restore()
    }
}
