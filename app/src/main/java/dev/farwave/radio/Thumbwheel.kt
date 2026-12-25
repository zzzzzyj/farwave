package dev.farwave.radio

import android.graphics.*
import kotlin.math.*

/**
 * Orthographic projection of a fluted aluminum wheel. Positions are projected at
 * each flute edge. Lighting follows the surface normal in the housing's frame.
 * Geometry is identical at rest and in motion. No scrolling bitmap or frame atlas.
 */
internal class Thumbwheel(private val ivory: Boolean) {
    companion object {
        private const val half = 133f
        const val width = 2f * (half + 3f)
        private val edgeAngle = asin(half.toDouble() / Tuning.radius)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val aperture = Path().apply { addRoundRect(-half,-22f,half,22f,8f,8f,Path.Direction.CW) }
    private val rim = LinearGradient(0f,-25f,0f,25f,
        if (ivory) 0xffa19482.toInt() else 0xff151516.toInt(),
        if (ivory) 0xfffffcf1.toInt() else 0xff646362.toInt(),Shader.TileMode.CLAMP)
    private val depth = LinearGradient(0f,-22f,0f,22f,
        intArrayOf(0xda090707.toInt(),0x5e110c08,0x04110b04,0x00ffffff,0x250c0906,0x900a0704.toInt(),0xef0a0807.toInt()),
        floatArrayOf(0f,.07f,.16f,.32f,.78f,.94f,1f),Shader.TileMode.CLAMP)
    private val sides = LinearGradient(-half,0f,half,0f,
        intArrayOf(0xe5060403.toInt(),0x52060403,0x00060403,0x00060403,0x58060403,0xec060403.toInt()),
        floatArrayOf(0f,.07f,.24f,.73f,.93f,1f),Shader.TileMode.CLAMP)
    private val bevel = LinearGradient(0f,-20f,0f,-16f,0x00ffffff,0x7dfff3e7,Shader.TileMode.CLAMP)
    private val fluteVariation = FloatArray(Tuning.flutes) { i ->
        // Each flute carries its own subtle machining variation around the circumference.
        (1 + .093 * cos(2.0 * PI*i / 11) + .035 * sin(i*5.3)
            - if (i%11==0) .25 else 0.0).toFloat()
    }
    private fun metal(luminance: Float): Int {
        val level = luminance.coerceIn(0f,1f)
        val tone = if (ivory) 74f+181f*level else 23f+224f*level
        return Color.rgb(tone.toInt(), (tone * if (ivory) .954f else .985f).toInt(),
            (tone * if (ivory) .883f else .956f).toInt())
    }

    fun draw(c: Canvas, angle: Double, speed: Float) = with(c) {
        paint.shader = rim
        drawRoundRect(-half-3f,-24.5f,half+3f,25f,10f,10f,paint)
        paint.shader = null
        paint.color = Color.rgb(19,17,15)
        drawRoundRect(-half-1f,-23f,half+1f,23f,9f,9f,paint)
        save()
        clipPath(aperture)
        // Interpolate ridge contrast at high speed to avoid temporal aliasing.
        val contrast = (1f / (1f + speed*speed*.036f)).coerceAtLeast(.16f)
        val first = floor((-edgeAngle - angle)/Tuning.step).toInt()
        val end = ceil((edgeAngle - angle)/Tuning.step).toInt()
        for (i in first until end) {
            val a = angle + i*Tuning.step
            val x0 = Tuning.project(a)
            val x1 = Tuning.project(a+Tuning.step)
            val dx = x1 - x0
            val normal = a+Tuning.step*.5
            val ambient = cos(normal).toFloat()
            val key = max(0.0,cos(normal+.31)).pow(8).toFloat()
            val fill = max(0.0,cos(normal-.59)).pow(18).toFloat()
            val polish = fluteVariation[Math.floorMod(i,Tuning.flutes)]
            val average = (.11f + .32f*ambient + .13f*key + .08f*fill)*polish
            val facet = (.9f + .1f*cos(normal+.47).toFloat())*polish
            paint.color = metal(average)
            drawRect(x0-.25f,-20f,x1+.25f,20f,paint)
            // Left bevel, top land, right bevel and recessed valley.
            paint.color = metal(average + contrast*(.16f+.27f*key+.12f*fill)*facet)
            drawRect(x0+.065f*dx,-19.4f,x0+.27f*dx,18f,paint)
            paint.color = metal(average + contrast*(.06f+.1f*fill))
            drawRect(x0+.27f*dx,-19f,x0+.51f*dx,18.7f,paint)
            paint.color = metal(average - contrast*(.12f+.13f*key))
            drawRect(x0+.52f*dx,-19f,x0+.78f*dx,19.2f,paint)
            paint.color = metal(average*(1f-.82f*contrast))
            drawRect(x0+.77f*dx,-20f,x1,20f,paint)
            paint.shader = bevel
            drawRect(x0+.11f*dx,-19.4f,x0+.56f*dx,-17f,paint)
            paint.shader = null
        }
        paint.shader = depth
        drawRect(-half,-22f,half,22f,paint)
        paint.shader = sides
        drawRect(-half,-22f,half,22f,paint)
        paint.shader = null
        restore()
    }
}
