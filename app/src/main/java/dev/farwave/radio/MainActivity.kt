package dev.farwave.radio

import android.content.SharedPreferences
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.*
import kotlin.math.*

class Preferences(private val storage: SharedPreferences) {
    var finish by mutableStateOf(if (storage.getBoolean("ivory",false)) Finish.IVORY else Finish.CARBON)
        private set
    var full by mutableStateOf(storage.getBoolean("immersive",true))
        private set
    var awake by mutableStateOf(storage.getBoolean("awake",false))
        private set
    var touch by mutableIntStateOf(storage.getInt("touch",1))
        private set

    fun changeFinish(value: Finish) {
        finish = value
        storage.edit().putBoolean("ivory",value==Finish.IVORY).apply()
    }
    fun fullscreen(value: Boolean) {
        full = value
        storage.edit().putBoolean("immersive",value).apply()
    }
    fun stayAwake(value: Boolean) {
        awake = value
        storage.edit().putBoolean("awake",value).apply()
    }
    fun feedback(value: Int) {
        touch = value
        storage.edit().putInt("touch",value).apply()
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var radio: RadioState
    private lateinit var prefs: Preferences
    private fun updateBars() {
        val bars = WindowCompat.getInsetsController(window,window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.isAppearanceLightStatusBars = prefs.finish == Finish.IVORY
        bars.isAppearanceLightNavigationBars = prefs.finish == Finish.IVORY
        if (prefs.full) bars.hide(WindowInsetsCompat.Type.systemBars())
        else bars.show(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::prefs.isInitialized) updateBars()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(0),navigationBarStyle=SystemBarStyle.dark(0))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        volumeControlStream = AudioManager.STREAM_MUSIC
        radio = RadioState(applicationContext)
        prefs = Preferences(radio.prefs)
        setContent {
            LaunchedEffect(prefs.full,prefs.finish) { updateBars() }
            LaunchedEffect(prefs.awake,radio.active) {
                val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                if (prefs.awake && radio.active) window.addFlags(flag) else window.clearFlags(flag)
            }
            val light = prefs.finish == Finish.IVORY
            val palette = if (light) lightColorScheme(
                primary = Color(0xFF9B4619), surface=Color(0xFFF4EFE6),
                secondaryContainer=Color(0xFFE6D7C6),onSecondaryContainer=Color(0xFF532A12),
                onSurface=Color(0xFF332F2B),outlineVariant=Color(0xFFDBD4C9)
            ) else darkColorScheme(
                primary = Color(0xFFFFAF72), onPrimary = Color(0xFF321A00),
                secondaryContainer=Color(0xFF584233),onSecondaryContainer=Color(0xFFFFD8BD),
                surface = Color(0xFF29292B),onSurface=Color(0xFFF4EFE7),outlineVariant=Color(0xFF434345)
            )
            MaterialTheme(colorScheme=palette) {
                var panel by remember { mutableStateOf(Panel.NONE) }
                Box(Modifier.fillMaxSize().background(palette.surface), contentAlignment=Alignment.Center) {
                    Receiver(radio,prefs) { panel = it }
                    Panels(panel,radio,prefs) { panel = it }
                }
            }
        }
    }
    override fun onDestroy() {
        radio.release()
        super.onDestroy()
    }
}

enum class Panel { NONE, LIST, BAND, SETTINGS, SLEEP, EDIT, DELETE }

private class Motion {
    var shift by mutableFloatStateOf(0f)
    var velocity by mutableFloatStateOf(0f)
    var spinning by mutableStateOf(false)
    var angle by mutableDoubleStateOf(0.0)
    var lastTick = 0L
    var job: Job? = null
    fun stop() {
        job?.cancel()
        shift = 0f
        velocity = 0f
        spinning = false
    }
}

@Composable
private fun minuteClock(): Long {
    var time by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            time = System.currentTimeMillis()
            delay(60000 - time%60000)
        }
    }
    return time
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Receiver(radio: RadioState, prefs: Preferences, show: (Panel) -> Unit) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val stations = radio.channels
    val index = radio.index
    val count = stations.size
    val motion = remember { Motion() }
    val position by remember(index,count) { derivedStateOf { wrapped(index+motion.shift.roundToInt(),count) } }
    val selected = stations[position]
    val now = minuteClock()
    val time = remember(selected,now) { selected.clock() }
    var end by remember { mutableLongStateOf(radio.prefs.getLong("sleep",0L)) }
    DisposableEffect(radio) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { store,k ->
            if (k=="sleep") end = store.getLong(k,0L)
        }
        radio.prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { radio.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val signal = if (motion.spinning) Signal.READY else radio.signal
    val visible = !radio.poweredOff || motion.spinning
    val luminance = animateFloatAsState(if (visible) 1f else 0f,tween(390),label="glass")
    val line = when(signal) {
        Signal.CONNECTING -> "正在连接…"
        Signal.ERROR -> "连接失败 · 按电源重试"
        else -> "${selected.location}   ·   $time"
    }
    val light = when(radio.signal) {
        Signal.CONNECTING -> rememberInfiniteTransition(label="indicator").animateFloat(.15f,1f,
            infiniteRepeatable(tween(680),RepeatMode.Reverse),label="pulse")
        else -> animateFloatAsState(when (radio.signal) {
            Signal.LIVE -> 1f
            Signal.ERROR -> .48f
            else -> if (visible) .24f else 0f
        },tween(320),label="light")
    }
    fun haptic(detent: Boolean) {
        if (prefs.touch==0) return
        val type = when {
            detent && prefs.touch==2 -> HapticFeedbackConstants.LONG_PRESS
            detent || prefs.touch==2 -> HapticFeedbackConstants.VIRTUAL_KEY
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(type)
    }
    fun move(to: Float, velocity: Float) {
        val stamp = SystemClock.uptimeMillis()
        if (motion.shift.roundToInt()!=to.roundToInt() && stamp-motion.lastTick>63) {
            motion.lastTick = stamp
            haptic(false)
        }
        motion.angle = (motion.angle + Tuning.angularTravel(to-motion.shift)) % (2*PI)
        motion.shift = to
        motion.velocity = velocity
    }
    fun settle(speed: Float, target: Int? = null) {
        motion.job?.cancel()
        motion.spinning = true
        val coast = Tuning.Coast(motion.shift,speed,target)
        motion.job = scope.launch {
            val start = withFrameNanos { it }
            var prev = start
            do {
                val frame = withFrameNanos { it }
                val elapsed = (frame-start)*1e-9f / coast.seconds
                val v = coast.at(elapsed)
                move(v, (v-motion.shift)*1e9f/(frame-prev).coerceAtLeast(1))
                prev = frame
            } while (elapsed < 1f)
            motion.velocity = 0f
            if (coast.target!=0) haptic(true)
            // Rebase only the station index. The aluminum retains its accumulated angle.
            motion.shift = 0f
            motion.spinning = false
            radio.tune(stations[wrapped(index+coast.target,count)])
        }
    }
    fun step(delta: Int) {
        if (count>1) settle(0f,motion.shift.roundToInt()+delta)
        else radio.message("当前波段只有一个电台")
    }
    fun commit() {
        val chosen = stations[wrapped(index+motion.shift.roundToInt(),count)]
        motion.stop()
        if (radio.currentUrl != chosen.url) radio.tune(chosen)
    }

    val density = LocalDensity.current
    val insets = if (prefs.full) WindowInsets.displayCutout else WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val top = insets.getTop(density)
    val bottom = insets.getBottom(density)
    BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth,(maxHeight-with(density){ (top+bottom).toDp() })/1.52f)
        val unit = width/400f
        val px = with(density) { unit.toPx() }
        val deck = remember(maxHeight,unit,top,bottom) { Deck(maxHeight/unit,top/px,bottom/px) }
        val skin = remember(deck,prefs.finish) { ReceiverSkin(deck,prefs.finish) }
        Box(Modifier.width(width).fillMaxHeight()) {
            // Independent display lists keep static perforations and keys out of the animation loop.
            @Composable fun Layer(mod: Modifier = Modifier, draw: (android.graphics.Canvas)->Unit) {
                Canvas(Modifier.fillMaxSize().then(mod).graphicsLayer()) {
                    val c = drawContext.canvas.nativeCanvas
                    c.save()
                    c.scale(px,px)
                    draw(c)
                    c.restore()
                }
            }
            // Rasterize the perforations and matte finish once. Limit cache memory on tablets.
            val shell = remember(skin,px) {
                val scale = min(px, sqrt(3400000f/(400f*deck.height)))
                android.graphics.Bitmap.createBitmap((400*scale).roundToInt(),(deck.height*scale).roundToInt(),
                    android.graphics.Bitmap.Config.ARGB_8888).also {
                    val canvas = android.graphics.Canvas(it)
                    canvas.scale(scale,scale)
                    skin.housing(canvas)
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                drawContext.canvas.nativeCanvas.drawBitmap(shell,null,
                    android.graphics.RectF(0f,0f,size.width,size.height),null)
            }
            Layer { skin.led(it,light.value) }
            Layer(Modifier.graphicsLayer { alpha=luminance.value }) {
                skin.scale(it,position+1,count,motion.shift-motion.shift.roundToInt())
            }
            Crossfade(selected.name to line,Modifier.fillMaxSize().graphicsLayer { alpha=luminance.value },
                animationSpec=tween(110),label="station") { (title,detail) ->
                Layer { skin.station(it,title,detail,end>now) }
            }
            Canvas(Modifier.offset(unit*75,unit*(deck.wheelY-27)).size(unit*250,unit*54).graphicsLayer()) {
                val c=drawContext.canvas.nativeCanvas
                c.save()
                c.translate(size.width/2,size.height/2)
                c.scale(px,px)
                skin.roller.draw(c,motion.angle,motion.velocity)
                c.restore()
            }
            fun area(x: Float,y: Float,w: Float,h: Float,description: String) =
                Modifier.offset(unit*x,unit*y).size(unit*w,unit*h).semantics { contentDescription=description }
            Box(area(20f,deck.glassTop,360f,deck.glassHeight,
                "${selected.name} $line，打开电台列表").clickable { commit(); show(Panel.LIST) })
            Box(area(12f,deck.wheelY-35f,64f,70f,"上一台").clickable { step(-1) })
            Box(area(324f,deck.wheelY-35f,64f,70f,"下一台").clickable { step(1) })
            Box(area(76f,deck.wheelY-35f,248f,70f,"调台滚轮，左右滑动换台")
                .semantics {
                    customActions=listOf(CustomAccessibilityAction("上一台"){step(-1);true},
                        CustomAccessibilityAction("下一台"){step(1);true})
                }
                .pointerInput(stations,index,px) {
                    val pitch = Tuning.pitch * px
                    awaitEachGesture {
                        val first = awaitFirstDown()
                        // Catch a moving wheel at touch-down, before crossing the drag threshold.
                        val caught = motion.spinning
                        motion.job?.cancel()
                        motion.velocity = 0f
                        val tracker = VelocityTracker()
                        tracker.addPosition(first.uptimeMillis,first.position)
                        var dragging = false
                        var pending = 0f
                        var ended = false
                        while (true) {
                            val e = awaitPointerEvent().changes.find { it.id == first.id } ?: break
                            if (e.isConsumed) break
                            tracker.addPosition(e.uptimeMillis,e.position)
                            if (!e.pressed) { ended = true; break }
                            var dx = e.positionChange().x
                            if (!dragging) {
                                pending += dx
                                if (abs(pending)<viewConfiguration.touchSlop) continue
                                dragging = true
                                motion.spinning = true
                                dx = pending - sign(pending)*viewConfiguration.touchSlop
                            }
                            e.consume()
                            if (count>1) move(motion.shift-dx/pitch,
                                -dx*1000f/pitch/(e.uptimeMillis-e.previousUptimeMillis).coerceAtLeast(1))
                        }
                        if (caught || dragging) {
                            val speed = if (dragging && ended && count>1) -tracker.calculateVelocity().x/pitch else 0f
                            settle(speed)
                        }
                    }
                })
            val descriptions = listOf(if (radio.active) "关闭电源，长按定时" else "打开电源，长按定时",
                "切换波段",if (selected.favorite) "取消收藏" else "收藏电台","电台列表，长按设置")
            repeat(4) { i ->
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val travel = animateFloatAsState(if (pressed) 1f else 0f,tween(if(pressed) 55 else 125),label="key")
                Box(area(deck.keyX(i)-44f,deck.keysY-43f,88f,86f,descriptions[i])
                    .combinedClickable(interactionSource=interaction,indication=null,role=Role.Button,
                        onLongClick=when (i) {
                            0 -> ({commit(); show(Panel.SLEEP)})
                            3 -> ({commit(); show(Panel.SETTINGS)})
                            else -> null
                        },
                        onClick={
                            commit()
                            haptic(i==0)
                            when (i) {
                                0 -> radio.power()
                                1 -> show(Panel.BAND)
                                2 -> radio.favorite(radio.current)
                                3 -> show(Panel.LIST)
                            }
                        })) {
                    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                        val c=drawContext.canvas.nativeCanvas
                        c.save()
                        c.translate(size.width/2,size.height/2)
                        c.scale(px,px)
                        skin.key(c,i,travel.value,selected.favorite)
                        c.restore()
                    }
                }
            }
        }
    }
}
