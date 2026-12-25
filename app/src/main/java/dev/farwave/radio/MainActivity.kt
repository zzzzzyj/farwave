package dev.farwave.radio

import android.content.SharedPreferences
import android.content.pm.ActivityInfo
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.state.ToggleableState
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
    var landscape by mutableStateOf(storage.getBoolean("landscape",true))
        private set
    var finish by mutableStateOf(if (storage.getBoolean("ivory",false)) Finish.IVORY else Finish.CARBON)
        private set
    var full by mutableStateOf(storage.getBoolean("immersive",true))
        private set
    var awake by mutableStateOf(storage.getBoolean("awake",false))
        private set
    var touch by mutableIntStateOf(storage.getInt("touch",1))
        private set
    var sounds by mutableStateOf(storage.getBoolean("sounds",true))
        private set

    fun mechanicalSounds(value: Boolean) {
        sounds = value
        storage.edit().putBoolean("sounds",value).apply()
    }

    fun changeOrientation(wide: Boolean) {
        landscape = wide
        storage.edit().putBoolean("landscape",wide).apply()
    }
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
    private fun applyOrientation() {
        val direction = if (prefs.landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (requestedOrientation != direction) requestedOrientation = direction
    }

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
        applyOrientation()
        setContent {
            LaunchedEffect(prefs.landscape) { applyOrientation() }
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
                LaunchedEffect(radio.poweredOff) { if (radio.poweredOff) panel = Panel.NONE }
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

enum class Panel { NONE, LIST, SETTINGS, SLEEP, EDIT, DELETE }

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
    val sounds = remember(view) { MechanicalSounds(view.context.applicationContext) }
    DisposableEffect(sounds) { onDispose { sounds.release() } }
    val stations = radio.stations
    val index = radio.index
    val count = stations.size
    val visible = !radio.poweredOff
    val motion = remember { Motion() }
    val position by remember(index,count,visible) {
        derivedStateOf { if (visible) wrapped(index+motion.shift.roundToInt(),count) else index }
    }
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
    val luminance = animateFloatAsState(if (visible) 1f else 0f,tween(390),label="glass")
    val line = when(signal) {
        Signal.CONNECTING -> "正在连接…"
        Signal.ERROR -> "连接失败 · 请换台或重开"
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
            if (prefs.sounds) sounds.detent()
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
            if (visible && !radio.poweredOff && coast.target != 0)
                radio.tune(stations[wrapped(index+coast.target,count)])
        }
    }
    fun step(delta: Int) {
        if (count>1) settle(0f,motion.shift.roundToInt()+delta)
        else radio.message("只有一个电台")
    }
    fun commit() {
        val chosen = stations[wrapped(index+motion.shift.roundToInt(),count)]
        motion.stop()
        if (!radio.poweredOff && radio.currentUrl != chosen.url) radio.tune(chosen)
    }

    val density = LocalDensity.current
    val insets = if (prefs.full) WindowInsets.displayCutout else WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val top = insets.getTop(density)
    val bottom = insets.getBottom(density)
    val left = insets.getLeft(density,LocalLayoutDirection.current)
    val right = insets.getRight(density,LocalLayoutDirection.current)
    BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment = Alignment.Center) {
        val wide = maxWidth > maxHeight
        val w = maxWidth - with(density) { (left+right).toDp() }
        val h = maxHeight - with(density) { (top+bottom).toDp() }
        if (w <= 0.dp || h <= 0.dp) return@BoxWithConstraints
        val unit = if (wide) minOf(h/400f,w/600f) else minOf(w/400f,h/608f)
        val px = with(density) { unit.toPx() }
        val deck = remember(maxWidth,maxHeight,px,left,top,right,bottom,wide) {
            Deck(maxWidth/unit,maxHeight/unit,left/px,top/px,right/px,bottom/px,wide)
        }
        DisposableEffect(deck,visible,stations,index) { onDispose { motion.stop() } }
        val skin = remember(deck,prefs.finish) { ReceiverSkin(deck,prefs.finish) }
        Box(Modifier.fillMaxSize()) {
            // Independent display lists keep static perforations out of the animation loop.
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
                val scale = min(px, sqrt(3400000f/(deck.width*deck.height)))
                android.graphics.Bitmap.createBitmap((deck.width*scale).roundToInt(),(deck.height*scale).roundToInt(),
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
            val wheelArea = Modifier.absoluteOffset(unit*(deck.wheelX-deck.wheelHitWidth/2),
                unit*(deck.wheelY-deck.wheelHitHeight/2))
                .size(unit*deck.wheelHitWidth,unit*deck.wheelHitHeight)
            Canvas(wheelArea.graphicsLayer()) {
                val c=drawContext.canvas.nativeCanvas
                c.save()
                c.translate(size.width/2,size.height/2)
                if (wide) c.rotate(90f)
                c.scale(px*deck.wheelScale,px*deck.wheelScale)
                skin.roller.draw(c,motion.angle,motion.velocity)
                c.restore()
            }
            fun area(x: Float,y: Float,w: Float,h: Float,description: String) =
                Modifier.absoluteOffset(unit*x,unit*y).size(unit*w,unit*h).semantics { contentDescription=description }
            if (visible) Box(area(deck.glassLeft,deck.glassTop,deck.glassWidth,deck.glassHeight,
                "${selected.name} $line，打开电台列表").clickable { commit(); show(Panel.LIST) })
            Box(wheelArea
                .semantics {
                    contentDescription=when {
                        !visible -> "调台滚轮，关机时不换台"
                        wide -> "调台滚轮，上下滑动换台"
                        else -> "调台滚轮，左右滑动换台"
                    }
                    if (visible) customActions=listOf(CustomAccessibilityAction("上一台"){step(-1);true},
                        CustomAccessibilityAction("下一台"){step(1);true})
                }
                .pointerInput(stations,index,deck,visible) {
                    val pitch = Tuning.pitch * px * deck.wheelScale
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
                            ended = !e.pressed
                            val delta = e.positionChange()
                            var dx = if (wide) delta.y else delta.x
                            if (!dragging) {
                                pending += dx
                                if (abs(pending)<viewConfiguration.touchSlop) {
                                    if (ended) break
                                    continue
                                }
                                dragging = true
                                motion.spinning = true
                                dx = pending - sign(pending)*viewConfiguration.touchSlop
                            }
                            e.consume()
                            move(motion.shift-dx/pitch,
                                -dx*1000f/pitch/(e.uptimeMillis-e.previousUptimeMillis).coerceAtLeast(1))
                            if (ended) break
                        }
                        if (caught || dragging) {
                            val v = tracker.calculateVelocity()
                            val speed = if (dragging && ended) -(if (wide) v.y else v.x)/pitch else 0f
                            val target = if (ended && dragging && !caught)
                                Tuning.shortStroke(motion.shift,speed) else null
                            settle(speed,target)
                        }
                    }
                })
            val gearInteraction = remember { MutableInteractionSource() }
            val gearPressed by gearInteraction.collectIsPressedAsState()
            Canvas(area(deck.gearX-27f,deck.header-27f,54f,54f,"收音机设置")
                .clickable(interactionSource=gearInteraction,indication=null,role=Role.Button) {
                    commit()
                    show(Panel.SETTINGS)
                }.graphicsLayer()) {
                val c=drawContext.canvas.nativeCanvas
                c.save()
                c.translate(size.width/2,size.height/2)
                c.scale(px,px)
                skin.gear(c,gearPressed)
                c.restore()
            }
            val switchInteraction = remember { MutableInteractionSource() }
            val pressed by switchInteraction.collectIsPressedAsState()
            var drag by remember(visible,deck) { mutableStateOf<Float?>(null) }
            val target = if (visible) 1f else 0f
            val travel = animateFloatAsState(drag ?: target,
                if (drag == null) tween(135) else snap(),label="switch travel")
            fun togglePower() {
                motion.stop()
                haptic(true)
                val wasOff = radio.poweredOff
                radio.power()
                if (prefs.sounds && wasOff != radio.poweredOff) sounds.power(wasOff)
            }
            Canvas(area(deck.switchX-42f,deck.header-27f,84f,54f,
                if (visible) "关闭电源，长按定时" else "打开电源")
                .semantics { toggleableState = ToggleableState(visible) }
                .pointerInput(deck,visible) {
                    detectHorizontalDragGestures(
                        onDragStart={ drag=target },
                        onDragCancel={ drag=null },
                        onDragEnd={
                            val next = (drag ?: target) >= .5f
                            drag=null
                            if (next != visible) togglePower()
                        }
                    ) { change, delta ->
                        change.consume()
                        drag=((drag ?: target)+delta/(30f*px)).coerceIn(0f,1f)
                    }
                }
                .combinedClickable(interactionSource=switchInteraction,indication=null,role=Role.Switch,
                    onLongClick=if (visible) ({ commit(); show(Panel.SLEEP) }) else null,
                    onClick=::togglePower).graphicsLayer()) {
                val c=drawContext.canvas.nativeCanvas
                c.save()
                c.translate(size.width/2,size.height/2)
                c.scale(px,px)
                skin.powerSwitch(c,travel.value,pressed || drag!=null)
                c.restore()
            }
        }
    }
}
