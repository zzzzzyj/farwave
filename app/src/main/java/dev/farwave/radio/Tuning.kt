package dev.farwave.radio

import kotlin.math.*

/** One channel is one detent. Positive travel advances the dial and moves the metal left. */
object Tuning {
    const val pitch = 71f
    const val radius = 143f
    const val flutes = 132
    const val step = 2 * PI / flutes

    fun angularTravel(detents: Float) = -detents.toDouble() * pitch / radius
    fun project(angle: Double) = (radius * sin(angle)).toFloat()

    // A short stroke from rest is a single step, even when released quickly.
    // Settle a reversal to the nearest station. Longer pulls retain inertia.
    fun shortStroke(shift: Float, velocity: Float): Int? = when {
        abs(shift) >= 1f -> null
        abs(shift) < .28f -> 0
        shift * velocity < 0 && abs(velocity) > 1f -> shift.roundToInt()
        else -> sign(shift).toInt()
    }

    // Integrate a release down to the next detent with no jump in position or end velocity.
    // A cubic Hermite segment lets slow pulls return against the spring without overshoot.
    class Coast(val from: Float, velocity: Float, forced: Int? = null) {
        private val v = if (forced == null) velocity.coerceIn(-21f,21f) else 0f
        val target = forced ?: (from + v * (.052f + .005f * abs(v))).roundToInt()
        private val distance = target - from
        val seconds = when {
            forced != null -> .215f
            abs(v) < 1.8f || distance * v <= 0f -> .19f
            else -> (2.5f * distance / v).coerceIn(.18f,.54f)
        }
        private val tangent = when {
            v * distance <= 0f -> 0f
            else -> sign(v) * min(abs(v) * seconds, 3f * abs(distance))
        }
        fun at(progress: Float): Float {
            val t = progress.coerceIn(0f,1f)
            if (t == 1f) return target.toFloat()
            return from + distance*t*t*(3f-2f*t) + tangent*t*(1f-t)*(1f-t)
        }
    }
}
