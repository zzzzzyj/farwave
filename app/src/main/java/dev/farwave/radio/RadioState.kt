package dev.farwave.radio

import android.content.ComponentName
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.media3.common.*
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Signal { READY, CONNECTING, LIVE, ERROR }

class RadioState(private val context: Context) : Player.Listener {
    val prefs = context.getSharedPreferences("farwave", Context.MODE_PRIVATE)
    private fun loadStations(): List<Station> {
        val raw = prefs.getString("stations", null)
        val version = prefs.getInt("catalogVersion", 0)
        if (raw == null) {
            prefs.edit().putInt("catalogVersion", Catalog.VERSION).apply()
            return Station.presets
        }
        val saved = runCatching { Catalog.parse(raw) }.getOrNull() ?: return Station.presets
        if (version >= Catalog.VERSION) return saved
        val upgraded = Catalog.upgrade(saved, version)
        val data = Catalog.encode(upgraded)
        if (data.toByteArray().size > Catalog.MAX_BYTES) {
            message("电台库空间不足，清理后可在设置中补回内置电台")
            return saved
        }
        prefs.edit().putString("stations", data).putInt("catalogVersion", Catalog.VERSION).apply()
        return upgraded
    }

    var stations by mutableStateOf(loadStations())
        private set
    var currentUrl by mutableStateOf(prefs.getString("current", null) ?: stations.first().url)
        private set
    var signal by mutableStateOf(Signal.READY)
        private set
    var poweredOff by mutableStateOf(true)
        private set
    private var controller: MediaController? = null
    private var released = false
    private val connection = MediaController.Builder(context, SessionToken(context,
        ComponentName(context, RadioService::class.java))).buildAsync()

    val active get() = signal == Signal.LIVE || signal == Signal.CONNECTING
    val index get() = stations.indexOfFirst { it.url == currentUrl }.coerceAtLeast(0)
    val current get() = stations[index]

    init {
        if (stations.none { it.url == currentUrl }) currentUrl = stations.first().url
        connection.addListener({
            if (released || connection.isCancelled) return@addListener
            runCatching { connection.get() }.onSuccess { player ->
                controller = player
                player.addListener(this)
                val playing = stations.find { it.id == player.currentMediaItem?.mediaId }
                if (player.playWhenReady && playing != null) {
                    currentUrl = playing.url
                }
                updateSignal(player)
            }.onFailure { message("播放器启动失败，请重新打开应用") }
        }, ContextCompat.getMainExecutor(context))
    }

    override fun onEvents(player: Player, events: Player.Events) = updateSignal(player)
    private fun updateSignal(player: Player) {
        signal = when {
            player.currentMediaItem?.mediaId != current.id -> Signal.READY
            player.playerError != null || player.playbackState == Player.STATE_ENDED -> Signal.ERROR
            player.isPlaying -> Signal.LIVE
            player.playWhenReady && player.playbackState != Player.STATE_IDLE -> Signal.CONNECTING
            else -> Signal.READY
        }
        if (active) poweredOff = false
        else if (player.currentMediaItem == null) poweredOff = true
    }

    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun tune(s: Station) {
        val changed = s.url != currentUrl
        currentUrl = s.url
        prefs.edit().putString("current", currentUrl).apply()
        if (!changed) return
        if (!poweredOff) play()
    }

    fun power() {
        if (!poweredOff) {
            controller?.run { pause(); stop(); clearMediaItems() }
            signal = Signal.READY
            poweredOff = true
            setSleep(0)
        } else play()
    }

    private fun play() {
        val player = controller ?: return message("播放器正在启动，请稍候重试")
        val s = current
        poweredOff = false
        signal = Signal.CONNECTING
        val item = MediaItem.Builder().setMediaId(s.id).setUri(s.url)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(s.name)
                .setArtist(s.city.ifBlank { "FARWAVE" }).build()).build()
        player.setMediaItem(item)
        player.prepare()
        player.play()
    }

    fun update(list: List<Station>, selected: Station? = null): Boolean {
        val ordered = Catalog.chinaFirst(list)
        val serialized = Catalog.encode(ordered)
        if (serialized.toByteArray().size > Catalog.MAX_BYTES) {
            message("电台库超过 2 MB，请分批整理")
            return false
        }
        stations = ordered
        prefs.edit().putString("stations", serialized).apply()
        if (selected != null) tune(selected)
        return true
    }

    fun remove(s: Station) {
        val rest = stations.filterNot { it.url == s.url }
        if (rest.isEmpty()) return message("请至少保留一个电台")
        if (s.url == currentUrl && !poweredOff) power()
        update(rest, if (s.url == currentUrl) rest.first() else null)
    }

    fun setSleep(minutes: Int) {
        val end = if (minutes == 0) 0L else System.currentTimeMillis() + minutes * 60000L
        prefs.edit().putLong("sleep", end).apply()
    }

    fun release() {
        released = true
        controller?.removeListener(this)
        MediaController.releaseFuture(connection)
    }
}

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
fun Station.clock(): String = ZonedDateTime.now(if (zone.isBlank()) ZoneId.systemDefault() else ZoneId.of(zone)).format(clockFormat)
