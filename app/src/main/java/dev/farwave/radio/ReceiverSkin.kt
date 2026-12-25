package dev.farwave.radio

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

enum class Finish { CARBON, IVORY }

/** All geometry and hit regions share one 400-unit-wide design space. */
class Deck(val height: Float, topInset: Float, bottomInset: Float) {
    private val room = height - topInset - bottomInset
    private val compact = (room/810f).coerceIn(.77f,1f)
    val header = max(topInset+16f, height*.073f)
    val glassTop = max(header+43f*compact, height*.139f)
    val glassHeight = (room*.205f).coerceIn(132f,194f)
    val wheelY = height - bottomInset - 207f*compact
    val keysY = height - bottomInset - 108f*compact
    val modelY = height - bottomInset - 29f*compact
    val grilleTop = glassTop + glassHeight + 31f*compact
    val grilleBottom = wheelY - 79f*compact
    fun keyX(i: Int) = 65f+90f*i
}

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
        round(0f,0f,400f,h,0f,RadialGradient(4f,20f,h*1.14f,body,null,Shader.TileMode.CLAMP))
        round(0f,0f,400f,h,0f,noise)
        label("FARWAVE",75f,deck.header,11.8f,print,.51f,130f,true)
        label("R-03",200f,deck.modelY,10.2f,print,.26f,90f,true)
        val top = deck.glassTop
        val gh = deck.glassHeight
        round(19f,top-2f,362f,gh+5f,22f,vertical(top,top+gh,
            if(ivory) 0xffa99a8a else 0xff121213,if(ivory) 0xfffffef9 else 0xff616164))
        round(20f,top,360f,gh+1f,21f,0xff070708)
        round(21.5f,top+2.2f,357f,gh-2.5f,20f,LinearGradient(24f,top,302f,top+gh,
            if(ivory) 0xff312c27.toInt() else 0xff252321.toInt(),0xff101010.toInt(),Shader.TileMode.CLAMP))
        round(22f,top+2f,356f,gh-3f,20f,vertical(top,top+gh,0x44000000,0x01000000,0x04000000,0x0bffefda))
        grille(this)
        val y = deck.wheelY
        val pointer = Path().apply {
            moveTo(194.5f,y-39f); lineTo(205.5f,y-39f); lineTo(200f,y-30.5f); close()
        }
        p.color = orange
        drawPath(pointer,p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.7f
        p.strokeCap = Paint.Cap.ROUND
        p.color = print
        for (dir in listOf(-1f,1f)) {
            val x = 200f+dir*153f
            drawLine(x,y-7f,x+dir*6.7f,y,p)
            drawLine(x,y+7f,x+dir*6.7f,y,p)
        }
        p.style = Paint.Style.FILL
    }

    private fun grille(c: Canvas) {
        val space = deck.grilleBottom - deck.grilleTop
        val step = 10f
        val rows = floor(space / 8.66f).toInt()
        if (rows < 1) return
        val y0 = deck.grilleTop+(space-rows*8.66f)/2f
        val xs = ArrayList<Float>()
        for (row in 0..rows) {
            val y = row * 8.66f
            val dy = (26f-min(y,rows*8.66f-y)).coerceAtLeast(0f)
            val half = 149f+sqrt(676f-dy*dy)
            for (col in -18..18) {
                val x = col*step+(row%2)*5f
                if (abs(x) <= half) { xs.add(200f+x); xs.add(y0+y) }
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
        val x = 369f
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
        val base = deck.glassTop + gh*.39f
        save()
        clipRect(35f,deck.glassTop,365f,base+gh*.17f)
        for (tick in -24..24) {
            val value = channel+tick/8f
            if (count < 5 && value !in 1f..count.toFloat()) continue
            val x = 200f + (tick/8f-offset)*Tuning.pitch
            val major = tick%8 == 0
            val long = tick%4 == 0
            val alpha = ((165f-abs(x-200f)*.36f) * ((165-abs(x-200f))/16f).coerceIn(0f,1f)).roundToInt().coerceIn(0,255)
            if (major) {
                val num = wrapped(value.toInt()-1,count)+1
                val color = if (abs(x-200f)<26f) 0xffffd6a3.toInt() else Color.argb((alpha*1.75f).toInt().coerceAtMost(238),210,195,177)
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
    }

    fun station(c: Canvas,name: String, line: String, sleep: Boolean) = with(c) {
        val gh = deck.glassHeight
        val y = deck.glassTop
        label(name,200f,y+gh*.65f,26f,0xffffb262.toInt(),.035f,319f,true)
        label(line,200f,y+gh*.818f,14f,0xffc6b9a8.toInt(),.035f,if (sleep) 275f else 319f)
        if (sleep) {
            p.color = orange
            val cy = y+gh*.82f
            drawCircle(351f,cy,5.4f,p)
            p.color = 0xff161514.toInt()
            drawCircle(353.5f,cy-1.8f,5f,p)
        }
    }

    // Coordinates relative to a key's centre. Keep the deck shadow separate from key travel.
    fun key(c: Canvas,index: Int,down: Float,favorite: Boolean) = with(c) {
        val power = index == 0
        val lift = 1f-down
        for (n in 14 downTo 1) {
            val spread = n*.72f*lift
            round(-32f-spread*.85f, -31f-spread+lift*5f,64f+2*spread,63f+2*spread,14f+spread,
                Color.argb((15-n)*(if (ivory) 1 else 2),if(ivory) 63 else 0,if(ivory) 35 else 0,15).toLong())
        }
        round(-33f,-31f,66f,65f,14.5f,if(ivory) 0xff918572 else 0xff0e0d0d)
        save()
        translate(0f,down*2.7f)
        scale(1-down*.018f,1-down*.018f)
        round(-32.1f,-32.5f,64.2f,65f,14f,when {
            power -> vertical(-32f,32f,0xffffbd82,0xffd46c33,0xff823916)
            ivory -> vertical(-32f,32f,0xffffffff,0xffeee9e1,0xffb7a990)
            else -> vertical(-32f,32f,0xff858382,0xff444446,0xff1e1d1d)
        })
        round(-31.6f,-31.7f,63.2f,62.2f,13.6f,when {
            power -> vertical(-32f,31f,0xffed965c,0xffda7942,0xffcb6833)
            ivory -> vertical(-32f,31f,0xfffaf6ee,0xfff2ebdf,0xffe4dacb)
            else -> vertical(-32f,31f,0xff535355,0xff464648,0xff3c3c3e)
        })
        round(-31.6f,-31.7f,63.2f,62.2f,13.6f,noise)
        round(-32f,-32f,64f,64f,14f,Color.argb((down*32).toInt(),0,0,0).toLong())
        val ink = if (power) 0xff52230f.toInt() else if (ivory) 0xff554d43.toInt() else 0xffd0ccc5.toInt()
        p.style = Paint.Style.STROKE
        p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = 1.85f
        p.strokeCap = Paint.Cap.ROUND
        p.color = ink
        when(index) {
            0 -> {
                drawArc(-10f,-9f,10f,11f,-56f,292f,false,p)
                drawLine(0f,-12f,0f,-1f,p)
            }
            1 -> {
                for (r in listOf(8f,14f)) for (start in listOf(-40f,140f))
                    drawArc(-r,-r,r,r,start,80f,false,p)
                p.style = Paint.Style.FILL
                drawCircle(0f,0f,2.8f,p)
            }
            2 -> {
                if (favorite) {
                    p.color = if (ivory) 0xffba5019.toInt() else 0xffffa25d.toInt()
                    p.style = Paint.Style.FILL_AND_STROKE
                }
                val star = Path()
                for (i in 0..9) {
                    val angle = i*PI/5
                    val radius = if (i%2==0) 12f else 6.4f
                    val x = sin(angle).toFloat()*radius
                    val y = -cos(angle).toFloat()*radius
                    if (i==0) star.moveTo(x,y) else star.lineTo(x,y)
                }
                star.close()
                drawPath(star,p)
            }
            3 -> for (y in listOf(-8f,0f,8f)) {
                drawLine(-4f,y,11f,y,p)
                drawCircle(-10f,y,.65f,p)
            }
        }
        p.style = Paint.Style.FILL
        restore()
    }
}
