package dev.farwave.radio

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

enum class Finish { CARBON, IVORY }

internal class ReceiverSkin(val deck: Deck, finish: Finish) {
    private val ivory = finish == Finish.IVORY
    val roller = Thumbwheel(ivory)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val regular = Typeface.create("sans-serif",Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium",Typeface.NORMAL)
    private val print = if (ivory) 0xff665c51.toInt() else 0xffb5aea4.toInt()
    private val orange = 0xffed8c49.toInt()
    private val noise = BitmapShader(Bitmap.createBitmap(IntArray(192*192) {
        val a = Random.nextInt(if (ivory) 12 else 9)
        (a shl 24) or if (Random.nextBoolean()) 0xffffff else 0
    },192,192,Bitmap.Config.ARGB_8888),Shader.TileMode.REPEAT,Shader.TileMode.REPEAT).apply {
        setLocalMatrix(Matrix().apply { setScale(.46f,.46f) })
    }

    private fun vertical(y0: Float,y1: Float,vararg colors: Long) =
        LinearGradient(0f,y0,0f,y1,colors.map { it.toInt() }.toIntArray(),null,Shader.TileMode.CLAMP)

    private fun Canvas.round(x: Float,y: Float,w: Float,h: Float,r: Float, color: Long) {
        p.color = color.toInt()
        drawRoundRect(x,y,x+w,y+h,r,r,p)
    }
    private fun Canvas.round(x: Float,y: Float,w: Float,h: Float,r: Float, shader: Shader) {
        p.color = Color.WHITE
        p.shader = shader
        drawRoundRect(x,y,x+w,y+h,r,r,p)
        p.shader = null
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
        val h = deck.height
        val body = if (ivory) intArrayOf(0xfffff9ef.toInt(),0xfff2ece1.toInt(),0xffded6ca.toInt())
            else intArrayOf(0xff434345.toInt(),0xff303033.toInt(),0xff252527.toInt())
        round(0f,0f,deck.width,h,0f,RadialGradient(4f,20f,max(h,deck.width)*1.14f,body,null,Shader.TileMode.CLAMP))
        round(0f,0f,deck.width,h,0f,noise)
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
        save()
        translate(deck.wheelX,deck.wheelY)
        if (deck.landscape) rotate(-90f)
        val gap = 25f*deck.wheelScale+6f
        val pointer = Path().apply {
            moveTo(-4f,-gap-6f); lineTo(4f,-gap-6f); lineTo(0f,-gap); close()
        }
        p.color = orange
        drawPath(pointer,p)
        restore()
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

    private val needle = RadialGradient(0f,0f,1f,
        intArrayOf(0x99ff942a.toInt(),0x38ff8025,0x00ff8c37),
        floatArrayOf(0f,.35f,1f),Shader.TileMode.CLAMP)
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
        val h = gh*.21f
        save()
        translate(200f,base)
        scale(12f,.79f*h)
        round(-1f,-1f,2f,2f,1f,needle)
        restore()
        round(199f,base-h*.5f,2f,h,1f,0xffffa243)
        round(199.45f,base-h*.49f,.95f,h*.98f,.5f,0xffffd397)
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
        clipRect(x-18f,center-half,x+53f,center+half)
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
        save()
        scale(25f,10f)
        round(-1f,-1f,2f,2f,1f,needle)
        restore()
        round(-14f,-1f,30f,2f,1f,0xffffa243)
        round(-14f,-.48f,30f,.96f,.48f,0xffffd397)
        restore()
    }

    fun station(c: Canvas,name: String, line: String, sleep: Boolean) = with(c) {
        val gh = deck.glassHeight
        val y = deck.glassTop
        if (deck.landscape) {
            val usable = deck.glassWidth-96f
            val x = deck.glassLeft+16f+usable/2
            label(name,x,y+gh*.45f,26f,0xffffb262.toInt(),.035f,usable,true)
            label(line,x,y+gh*.61f,14f,0xffc6b9a8.toInt(),.025f,usable)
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
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.45f
        p.strokeJoin = Paint.Join.ROUND
        p.color = print
        p.alpha = if (pressed) 245 else 164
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
    }

    // The cap travels between the two ends of a recessed, stationary switch plate.
    fun powerSwitch(c: Canvas, position: Float, pressed: Boolean) = with(c) {
        round(-33f,-14.5f,66f,29f,7f,vertical(-14f,14f,
            if (ivory) 0xff9e9384 else 0xff171719,if (ivory) 0xfffffcf7 else 0xff626264))
        round(-32f,-13.5f,64f,27f,6f,vertical(-13f,13f,0xff0b0b0b,0xff282625,0xff171616))
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.45f
        p.strokeCap = Paint.Cap.ROUND
        p.color = 0xffa19b90.toInt()
        drawCircle(17f,0f,3.9f,p)
        p.color = 0xffffb265.toInt()
        drawLine(-17f,-4f,-17f,4f,p)
        p.style = Paint.Style.FILL
        save()
        translate(-15f+30f*position,if (pressed) .75f else 0f)
        round(-16.7f,-11.8f,34f,25f,5f,0x99000000)
        round(-16f,-12.1f,32f,24f,4.6f,if (ivory) vertical(-12f,12f,0xffffffff,0xffc8bba7,0xff756a59)
            else vertical(-12f,12f,0xff999899,0xff454446,0xff161516))
        round(-15.5f,-11.4f,31f,21.8f,4f,if (ivory) vertical(-11f,10f,0xfff3ede3,0xffddd2c1)
            else vertical(-11f,10f,0xff565658,0xff363639))
        round(-15.5f,-11.4f,31f,21.8f,4f,noise)
        for (i in -2..2) {
            round(i*3.4f,-6f,1.3f,11f,.65f,if(ivory) 0xaaffffff else 0x40ffffff)
            round(i*3.4f-.65f,-6.5f,1.2f,11f,.6f,if(ivory) 0xffb8aa96 else 0xff222223)
        }
        restore()
    }
}
