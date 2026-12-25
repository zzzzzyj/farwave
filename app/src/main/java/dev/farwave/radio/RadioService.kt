package dev.farwave.radio

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class RadioService : MediaSessionService() {
    private lateinit var session: MediaSession
    private val timer = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("farwave", MODE_PRIVATE) }
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "sleep") scheduleSleep()
    }
    private fun scheduleSleep() {
        timer.removeCallbacksAndMessages(null)
        val end = prefs.getLong("sleep", 0)
        if (end > 0L) timer.postDelayed({
            session.player.pause()
            session.player.clearMediaItems()
            prefs.edit().remove("sleep").apply()
        }, (end - System.currentTimeMillis()).coerceAtLeast(0))
    }
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        session = MediaSession.Builder(this, player).build()
        prefs.registerOnSharedPreferenceChangeListener(listener)
        scheduleSleep()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        if (!session.player.playWhenReady || session.player.playbackState == Player.STATE_IDLE) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        timer.removeCallbacksAndMessages(null)
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
        session.player.release()
        session.release()
        super.onDestroy()
    }
}
