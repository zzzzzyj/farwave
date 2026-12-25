package dev.farwave.radio

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

internal fun Modifier.cabinetSurface(cabinet: Cabinet) = drawBehind {
    val canvas = drawContext.canvas.nativeCanvas
    canvas.save()
    canvas.scale(density,density)
    cabinet.surface(canvas,size.width/density,size.height/density)
    canvas.restore()
}

@Composable
private fun Lever(label: String, on: Boolean, cabinet: Cabinet, change: (Boolean)->Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var drag by remember(on) { mutableStateOf<Float?>(null) }
    val target = if (on) 1f else 0f
    val position by animateFloatAsState(drag ?: target,tween(if (drag==null) 135 else 0),label="lever")
    Row(Modifier.fillMaxWidth().heightIn(min=54.dp)
        .toggleable(on,source,null,role=Role.Switch,onValueChange=change),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=15.sp)
        Canvas(Modifier.size(62.dp,48.dp).pointerInput(on) {
            detectHorizontalDragGestures(
                onDragStart={ drag=target },
                onDragCancel={ drag=null },
                onDragEnd={
                    val next = (drag ?: target) >= .5f
                    drag=null
                    if (next!=on) change(next)
                }
            ) { event,dx ->
                event.consume()
                drag=((drag ?: target)+dx/25.dp.toPx()).coerceIn(0f,1f)
            }
        }) {
            val c = drawContext.canvas.nativeCanvas
            c.save()
            c.translate(size.width/2,size.height/2)
            c.scale(density*.84f,density*.84f)
            cabinet.powerSwitch(c,position,pressed || drag!=null)
            c.restore()
        }
    }
}

@Composable
private fun Selector(label: String, labels: List<String>, index: Int, ivory: Boolean, select: (Int)->Unit) {
    val shape = RoundedCornerShape(7.dp)
    val dark = Color(0xff191818)
    val face = if (ivory) listOf(Color(0xfffaf6ed),Color(0xffe4dbcc))
        else listOf(Color(0xff4b4b4d),Color(0xff353537))
    Row(Modifier.fillMaxWidth().heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=15.sp)
        Row(Modifier.widthIn(max=256.dp).fillMaxWidth(.65f).selectableGroup()
            .clip(shape).background(if(ivory) Color(0xffb9afa2) else Color(0xff191919))
            .padding(2.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
            labels.forEachIndexed { i,name ->
                val selected = i == index
                Box(Modifier.weight(1f).heightIn(min=42.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if(selected) Brush.verticalGradient(listOf(Color(0xff121110),dark))
                        else Brush.verticalGradient(face))
                    .border(.7.dp,if(selected) Color.Black else Color.White.copy(alpha=.18f),RoundedCornerShape(5.dp))
                    .selectable(selected,role=Role.RadioButton,onClick={ select(i) }),
                    contentAlignment=Alignment.Center) {
                    Text(name,fontSize=14.sp,fontWeight=FontWeight.Medium,
                        color=if(selected) Color(0xffffb567) else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
internal fun Settings(radio: RadioState, prefs: Preferences, cabinet: Cabinet, show: (Panel)->Unit) {
    val ivory = prefs.finish == Finish.IVORY
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 560.dp
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            val glass = RoundedCornerShape(11.dp)
            Row(Modifier.fillMaxWidth().padding(vertical=6.dp).heightIn(min=50.dp)
                .clip(glass).background(Brush.linearGradient(listOf(Color(0xff302c27),Color(0xff141313))))
                .border(1.dp,Color(0xff111010),glass)
                .clickable(role=Role.Button) { show(Panel.LIST) }.padding(horizontal=16.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Text("电台列表",Modifier.weight(1f),fontWeight=FontWeight.Medium,color=Color(0xffffb567))
                Text("${radio.stations.size} 个电台",fontSize=13.sp,color=Color(0xffc6b9a8))
                Text("›",Modifier.padding(start=12.dp),fontSize=22.sp,color=Color(0xffffb567))
            }
            @Composable fun switches() {
                Lever("屏幕常亮",prefs.awake,cabinet,prefs::stayAwake)
                Lever("沉浸式全屏",prefs.full,cabinet,prefs::fullscreen)
            }
            @Composable fun selectors() {
                Selector("屏幕方向",listOf("横屏","竖屏"),if(prefs.landscape) 0 else 1,ivory) {
                    prefs.changeOrientation(it==0)
                }
                Selector("外观",listOf("炭黑","象牙白"),prefs.finish.ordinal,ivory) {
                    prefs.changeFinish(Finish.entries[it])
                }
            }
            if (wide) {
                Box {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(40.dp)) {
                        Column(Modifier.weight(1f)) { switches() }
                        Column(Modifier.weight(1f)) { selectors() }
                    }
                    Box(Modifier.matchParentSize().padding(vertical=10.dp),contentAlignment=Alignment.Center) {
                        VerticalDivider(color=colors.onSurface.copy(alpha=.14f))
                    }
                }
            } else {
                switches()
                selectors()
            }
            HorizontalDivider(Modifier.padding(top=7.dp),color=colors.onSurface.copy(alpha=.15f))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
                verticalAlignment=Alignment.CenterVertically) {
                TextButton(enabled=!radio.poweredOff,onClick={show(Panel.SLEEP)}) { Text("定时关闭") }
                if (wide) Text("FARWAVE    ·    ${BuildConfig.VERSION_NAME}",fontSize=11.sp,
                    letterSpacing=1.sp,color=colors.onSurface.copy(alpha=.65f))
                TextButton(onClick={
                    if (radio.update(Catalog.merge(radio.stations,Station.presets)))
                        radio.message("已补回缺少的预设电台")
                }) { Text("补回内置电台") }
            }
            if (!wide) Text("FARWAVE    ·    ${BuildConfig.VERSION_NAME}",Modifier.align(Alignment.CenterHorizontally),
                fontSize=11.sp,letterSpacing=1.sp,color=colors.onSurface.copy(alpha=.65f))
        }
    }
}
