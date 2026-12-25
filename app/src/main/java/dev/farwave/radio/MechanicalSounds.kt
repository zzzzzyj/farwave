package dev.farwave.radio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock

/** Short local Foley cues. No audio focus request or change to playback volume. */
internal class MechanicalSounds(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(2)
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build())
        .build()
    private val ready = mutableSetOf<Int>()
    init {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready.add(id) }
    }
    private val on = pool.load(context,R.raw.switch_on,1)
    private val off = pool.load(context,R.raw.switch_off,1)
    private val tick = pool.load(context,R.raw.wheel_tick,1)
    private var lastTick = 0L

    fun power(enabled: Boolean) {
        val id = if (enabled) on else off
        if (id in ready) pool.play(id,.64f,.64f,2,0,1f)
    }

    fun detent() {
        val now = SystemClock.uptimeMillis()
        if (now-lastTick < 85L || tick !in ready) return
        lastTick = now
        pool.play(tick,.14f,.14f,1,0,1f)
    }

    fun release() {
        pool.setOnLoadCompleteListener(null)
        pool.release()
    }
}
