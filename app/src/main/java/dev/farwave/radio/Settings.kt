package dev.farwave.radio

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
private fun SettingSwitch(label: String, on: Boolean, change: (Boolean)->Unit) {
    val colors = MaterialTheme.colorScheme
    var preview by remember(on) { mutableStateOf(on) }
    Row(Modifier.fillMaxWidth().heightIn(min=54.dp)
        .toggleable(on,role=Role.Switch,onValueChange=change),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=15.sp)
        Switch(checked=preview,onCheckedChange=null,modifier=Modifier.pointerInput(on) {
            detectHorizontalDragGestures(
                onDragCancel={ preview=on },
                onDragEnd={ if (preview!=on) change(preview) }
            ) { event,_ ->
                event.consume()
                preview = event.position.x >= size.width/2f
            }
        }.scale(.8f),
            colors=SwitchDefaults.colors(
                checkedTrackColor=colors.primary,checkedThumbColor=colors.onPrimary,
                uncheckedTrackColor=colors.onSurface.copy(alpha=.13f),
                uncheckedBorderColor=Color.Transparent,
                uncheckedThumbColor=colors.onSurface.copy(alpha=.64f)))
    }
}

@Composable
private fun Selector(label: String, labels: List<String>, index: Int, select: (Int)->Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=15.sp)
        Row(Modifier.widthIn(max=240.dp).fillMaxWidth(.6f).selectableGroup()) {
            labels.forEachIndexed { i,name ->
                val selected = i == index
                Box(Modifier.weight(1f).heightIn(min=48.dp)
                    .selectable(selected,role=Role.RadioButton,onClick={ select(i) }),
                    contentAlignment=Alignment.Center) {
                    val tint = if (selected) colors.primary.copy(alpha=.13f) else Color.Transparent
                    Box(Modifier.fillMaxWidth().background(tint,RoundedCornerShape(9.dp))
                        .padding(vertical=7.dp),contentAlignment=Alignment.Center) {
                        Text(name,fontSize=14.sp,fontWeight=if (selected) FontWeight.Medium else FontWeight.Normal,
                            color=if(selected) colors.primary else colors.onSurface.copy(alpha=.68f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Settings(radio: RadioState, prefs: Preferences, show: (Panel)->Unit) {
    val colors = MaterialTheme.colorScheme
    val divider = colors.onSurface.copy(alpha=.12f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 560.dp
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().heightIn(min=52.dp)
                .clickable(role=Role.Button) { show(Panel.LIST) },
                verticalAlignment=Alignment.CenterVertically) {
                Text("电台列表",Modifier.weight(1f),fontSize=15.sp)
                Text("${radio.stations.size} 个电台",fontSize=13.sp,color=colors.onSurface.copy(alpha=.7f))
                Text("›",Modifier.padding(start=12.dp,end=6.dp),fontSize=22.sp,color=colors.onSurface.copy(alpha=.6f))
            }
            HorizontalDivider(color=divider)
            @Composable fun switches() {
                SettingSwitch("屏幕常亮",prefs.awake,prefs::stayAwake)
                SettingSwitch("沉浸式全屏",prefs.full,prefs::fullscreen)
            }
            @Composable fun selectors() {
                Selector("屏幕方向",listOf("横屏","竖屏"),if(prefs.landscape) 0 else 1) {
                    prefs.changeOrientation(it==0)
                }
                Selector("外观",listOf("炭黑","象牙白"),prefs.finish.ordinal) {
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
                        VerticalDivider(color=divider)
                    }
                }
            } else {
                switches()
                selectors()
            }
            HorizontalDivider(color=divider)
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
