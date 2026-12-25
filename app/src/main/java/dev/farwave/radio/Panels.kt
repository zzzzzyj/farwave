package dev.farwave.radio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.interaction.MutableInteractionSource
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.InputStream


private fun InputStream.playlistText(): String {
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream()
    while (true) {
        val n = read(buffer)
        if (n == -1) break
        require(out.size() + n <= Catalog.MAX_BYTES) { "文件过大，请选择 2 MB 以内的列表" }
        out.write(buffer,0,n)
    }
    return out.toString("UTF-8")
}

@Composable
fun Panels(panel: Panel, radio: RadioState, prefs: Preferences, show: (Panel) -> Unit) {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    var editing by remember { mutableStateOf<Station?>(null) }
    var query by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val incoming = withContext(Dispatchers.IO) {
                    val input = resolver.openInputStream(uri) ?: error("文件无法读取")
                    Catalog.parse(input.use { it.playlistText() })
                }
                val merged = Catalog.merge(radio.stations,incoming)
                val added = merged.size - radio.stations.size
                if (radio.update(merged)) {
                    query = ""
                    radio.message("新增 $added 个电台，合并 ${incoming.size-added} 个重复地址")
                }
            } catch (e: IllegalArgumentException) {
                radio.message(e.message ?: "文件格式有误")
            } catch (_: Exception) {
                radio.message("无法读取列表，请检查文件格式和权限")
            }
        }
    }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val copy = radio.stations
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val output = resolver.openOutputStream(uri,"wt") ?: error("无法保存")
                    output.bufferedWriter().use { it.write(Catalog.encode(copy)) }
                }
            }
            radio.message(if (result.isSuccess) "已备份 ${copy.size} 个电台" else "备份失败，请更换保存位置")
        }
    }
    var last by remember { mutableStateOf(Panel.NONE) }
    LaunchedEffect(panel) { if (panel != Panel.NONE) last=panel }
    var listFromSettings by remember { mutableStateOf(false) }
    LaunchedEffect(panel) { if (panel == Panel.NONE) listFromSettings = false }
    val openness by animateFloatAsState(if (panel==Panel.NONE) 0f else 1f,tween(215),label="drawer")
    if (panel==Panel.NONE && openness==0f) return
    val page = if (panel==Panel.NONE) last else panel
    val parent = when(page) {
        Panel.DELETE -> Panel.EDIT
        Panel.EDIT -> Panel.LIST
        Panel.LIST -> if (listFromSettings) Panel.SETTINGS else Panel.NONE
        else -> Panel.NONE
    }
    fun back() = show(parent)
    val colors = MaterialTheme.colorScheme
    val amber = colors.primary
    BackHandler(panel!=Panel.NONE) { back() }
    val dragTrigger = with(LocalDensity.current) { 44.dp.toPx() }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.46f*openness))
            .clickable(remember { MutableInteractionSource() },null) { back() })
        Surface(modifier = Modifier.widthIn(max=540.dp).fillMaxWidth().imePadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .heightIn(max=685.dp).graphicsLayer { translationY=(1f-openness)*size.height },
            shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),color=colors.surface,
            contentColor=colors.onSurface, border=BorderStroke(1.dp,colors.outlineVariant)) {
            Column(Modifier.navigationBarsPadding().padding(start=22.dp,end=22.dp,bottom=22.dp)) {
                Box(Modifier.fillMaxWidth().height(27.dp).pointerInput(page) {
                    var delta=0f
                    detectVerticalDragGestures(onDragStart={delta=0f},
                        onDragEnd={ if (delta>dragTrigger) show(Panel.NONE) }) { _,dy -> delta+=dy }
                },contentAlignment=Alignment.Center) {
                    Box(Modifier.width(34.dp).height(4.dp).background(colors.onSurface.copy(alpha=.26f),RoundedCornerShape(8.dp)))
                }
                Row(verticalAlignment=Alignment.CenterVertically) {
                    val title = when(page) {
                        Panel.LIST -> "电台列表"
                        Panel.SETTINGS -> "收音机设置"
                        Panel.SLEEP -> "定时关闭"
                        Panel.EDIT -> if (editing == null) "添加电台" else "编辑电台"
                        Panel.DELETE -> "删除电台"
                        else -> ""
                    }
                    Text(title, fontSize=20.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                    TextButton(onClick=::back) { Text(if (parent != Panel.NONE) "返回" else "关闭") }
                }
                when(page) {
                    Panel.LIST -> {
                        OutlinedTextField(query,{query=it},label={ Text("搜索名称、城市或分组") },
                            singleLine=true,modifier=Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            TextButton(onClick={ editing=null; show(Panel.EDIT) }) { Text("＋ 添加") }
                            TextButton(onClick={pick.launch(arrayOf("*/*"))}) { Text("导入") }
                            TextButton(onClick={backup.launch("Farwave.json")}) { Text("备份") }
                        }
                        val matches = remember(query,radio.stations) { radio.stations.filter { s ->
                            listOf(s.name,s.city,s.group).any { it.contains(query.trim(),true) }
                        } }
                        if (matches.isEmpty()) Text("未找到匹配的电台",Modifier.padding(vertical=22.dp))
                        LazyColumn(Modifier.weight(1f,fill=false)) {
                            items(matches,key={it.url}) { s ->
                                HorizontalDivider(color=colors.outlineVariant)
                                Row(verticalAlignment=Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable(enabled=!radio.poweredOff) { radio.tune(s); show(Panel.NONE) }
                                        .padding(vertical=14.dp)) {
                                        Text(s.name, maxLines=1,
                                            overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold,
                                            color=if (s.url == radio.currentUrl) amber else colors.onSurface)
                                        Text(listOf(s.group,s.city).filter(String::isNotBlank).distinct()
                                            .joinToString("  ·  ").ifBlank { java.net.URI(s.url).host },
                                            color=colors.onSurfaceVariant,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                    TextButton(onClick={editing=s; show(Panel.EDIT)}) { Text("编辑") }
                                }
                            }
                        }
                        Text(if (radio.poweredOff) "关机时可管理电台，开机后可选台" else "支持 M3U、PLS、JSON 和纯文本地址列表",color=colors.onSurfaceVariant,
                            fontSize=12.sp,modifier=Modifier.padding(top=12.dp))
                    }
                    Panel.SETTINGS -> Settings(radio,prefs) { target ->
                        if (target == Panel.LIST) listFromSettings = true
                        show(target)
                    }
                    Panel.SLEEP -> SleepDrawer(radio,show)
                    Panel.EDIT -> Editor(editing,radio,show)
                    Panel.DELETE -> {
                        Text("确定删除「${editing?.name}」吗？")
                        TextButton(onClick={editing?.let(radio::remove); show(Panel.LIST)}) { Text("确认删除",color=amber) }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun Editor(original: Station?, radio: RadioState, show: (Panel) -> Unit) {
    var name by remember { mutableStateOf(original?.name.orEmpty()) }
    var url by remember { mutableStateOf(original?.url.orEmpty()) }
    var group by remember { mutableStateOf(original?.group.orEmpty()) }
    var city by remember { mutableStateOf(original?.city.orEmpty()) }
    var zone by remember { mutableStateOf(original?.zone.orEmpty()) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(name,{name=it.take(100)},label={Text("电台名称")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(url,{url=it.trim()},label={Text("直播地址 · HTTP / HTTPS")},
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri),maxLines=3,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(group,{group=it.take(40)},label={Text("分组（可选）")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(city,{city=it.take(50)},label={Text("城市（可选）")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(zone,{zone=it.trim()},label={Text("时区，如 Asia/Shanghai")},singleLine=true,
            supportingText={Text("留空使用手机时区")},modifier=Modifier.fillMaxWidth())
        if (error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            if (original != null) TextButton(onClick={show(Panel.DELETE)}) { Text("删除",color=MaterialTheme.colorScheme.error) }
            Button(onClick={
                error = when {
                    name.isBlank() -> "请输入电台名称"
                    !validUrl(url) -> "请输入完整的 HTTP 或 HTTPS 直播地址"
                    !validZone(zone) -> "时区无效，例如 Europe/Berlin"
                    url != original?.url && radio.stations.any { it.url==url } -> "已存在相同的直播地址"
                    else -> ""
                }
                if (error.isEmpty()) {
                    val s = Station(name.trim(),url,city.trim(),zone,group.trim())
                    val list = if (original==null) radio.stations+s else radio.stations.map { if(it==original) s else it }
                    val select = if (original == null) !radio.poweredOff else original.url == radio.currentUrl
                    if (radio.update(list, if (select) s else null)) show(if (select) Panel.NONE else Panel.LIST)
                }
            }) { Text("保存") }
        }
    }
}


@Composable
private fun Settings(radio: RadioState, prefs: Preferences, show: (Panel)->Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min=50.dp).clickable(role=Role.Button) { show(Panel.LIST) },
            verticalAlignment=Alignment.CenterVertically) {
            Text("电台列表",Modifier.weight(1f))
            Text("${radio.stations.size} 个电台",fontSize=13.sp,color=colors.onSurfaceVariant)
            Text("›",Modifier.padding(start=12.dp,end=6.dp),fontSize=22.sp,color=colors.onSurfaceVariant)
        }
        HorizontalDivider()
        Text("屏幕方向",color=colors.onSurfaceVariant,fontSize=13.sp)
        Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            for (wide in listOf(true,false)) {
                val selected = prefs.landscape == wide
                Surface(modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp),
                    border=BorderStroke(if (selected) 2.dp else 1.dp,
                        if (selected) colors.primary else colors.outlineVariant)) {
                    Row(Modifier.selectable(selected,role=Role.RadioButton,
                        onClick={ prefs.changeOrientation(wide) })
                        .heightIn(min=50.dp).padding(horizontal=16.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Text(if (wide) "横屏" else "竖屏",Modifier.weight(1f))
                        RadioButton(selected=selected,onClick=null)
                    }
                }
            }
        }
        Text("外观",color=colors.onSurfaceVariant,fontSize=13.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            for (skin in Finish.entries) {
                val selected = skin==prefs.finish
                val ivory = skin==Finish.IVORY
                Surface(onClick={prefs.changeFinish(skin)},modifier=Modifier.weight(1f),
                    shape=RoundedCornerShape(14.dp),color=if(ivory) Color(0xFFEFE9DE) else Color(0xFF363638),
                    contentColor=if(ivory) Color(0xFF463D34) else Color(0xFFE4DBD0),
                    border=BorderStroke(if(selected) 2.dp else 1.dp,if (selected) colors.primary else colors.outlineVariant)) {
                    Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(if (ivory) "象牙白" else "炭黑",Modifier.weight(1f))
                        if (selected) Text("✓")
                    }
                }
            }
        }
        @Composable fun setting(title: String, checked: Boolean, change: (Boolean)->Unit) {
            Row(Modifier.fillMaxWidth().heightIn(min=50.dp).clickable(role=Role.Switch) { change(!checked) },
                verticalAlignment=Alignment.CenterVertically) {
                Text(title,Modifier.weight(1f))
                Switch(checked,onCheckedChange=change)
            }
        }
        setting("沉浸式全屏",prefs.full,prefs::fullscreen)
        setting("播放时保持屏幕常亮",prefs.awake,prefs::stayAwake)
        setting("机械音效",prefs.sounds,prefs::mechanicalSounds)
        Text("触觉反馈",color=colors.onSurfaceVariant,fontSize=13.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            listOf("关闭","轻柔","明显").forEachIndexed { i,label ->
                FilterChip(selected=prefs.touch==i,onClick={prefs.feedback(i)},label={Text(label)})
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(enabled=!radio.poweredOff,onClick={show(Panel.SLEEP)}) { Text("定时关闭") }
            TextButton(onClick={
                if (radio.update(Catalog.merge(radio.stations,Station.presets)))
                    radio.message("已补回缺少的预设电台")
            }) { Text("补回内置电台") }
        }
        Text("开机后，竖屏左右拨动、横屏上下拨动滚轮换台。关机时滚轮可以转动，选台保持不变。轻点或左右拨动右上角开关可开关机，开机后长按开关可定时。点齿轮进入设置，播放时也可点玻璃面板打开电台列表。",
            color=colors.onSurfaceVariant,fontSize=13.sp,lineHeight=21.sp)
        Text("FARWAVE    ·    ${BuildConfig.VERSION_NAME}",Modifier.padding(top=10.dp),fontSize=12.sp,color=colors.primary)
    }
}

@Composable
private fun SleepDrawer(radio: RadioState, show: (Panel)->Unit) {
    val remaining = (radio.prefs.getLong("sleep",0)-System.currentTimeMillis()+59999)/60000
    var minutes by remember { mutableFloatStateOf(if (remaining>0) remaining.toFloat().coerceIn(5f,90f) else 30f) }
    val duration = (minutes/5).roundToInt()*5
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(if(remaining>0) "当前定时剩余约 $remaining 分钟" else "尚未设置",color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text("$duration 分钟",fontSize=28.sp,color=MaterialTheme.colorScheme.primary)
        Slider(value=minutes,onValueChange={minutes=it},valueRange=5f..90f,steps=16)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick={radio.setSleep(0);show(Panel.NONE)}) { Text("取消定时") }
            Button(onClick={radio.setSleep(duration); show(Panel.NONE)}) { Text("设定") }
        }
    }
}
