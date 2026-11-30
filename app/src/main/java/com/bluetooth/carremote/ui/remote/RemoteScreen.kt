package com.bluetooth.carremote.ui.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.bluetooth.carremote.data.ControlComponent
import com.bluetooth.carremote.data.ControlKind
import com.bluetooth.carremote.data.ProfileRepo
import com.bluetooth.carremote.data.RemoteProfile
import com.bluetooth.carremote.ui.AppUiState
import com.bluetooth.carremote.ui.common.ConnectionBadge
import com.bluetooth.carremote.ui.common.DarkButton
import com.bluetooth.carremote.viewmodel.RemoteViewModel
import kotlinx.coroutines.delay

private enum class RemotePage { LIST, CONTROL, EDITOR }

private val ACCENT = Color(0xFF3DDC84)
private val CARD_BG = Color(0xFF161616)
private val CARD_BG2 = Color(0xFF1E1E1E)

@Composable
fun RemoteScreen(nav: NavController) {
    val vm: RemoteViewModel = viewModel()
    val state by vm.state.collectAsState()
    val connectedName by vm.connectedName.collectAsState()
    val profiles by ProfileRepo.profiles.collectAsState()
    val recording by vm.recording.collectAsState()
    val recordCount by vm.recordCount.collectAsState()
    val toast by vm.toast.collectAsState()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var page by remember { mutableStateOf(RemotePage.LIST) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<RemoteProfile?>(null) }

    var showMacroDialog by remember { mutableStateOf(false) }
    var macroName by remember { mutableStateOf("") }
    var menuTarget by remember { mutableStateOf<RemoteProfile?>(null) }
    var renameTarget by remember { mutableStateOf<RemoteProfile?>(null) }
    var renameText by remember { mutableStateOf("") }

    val active = profiles.firstOrNull { it.id == activeId }

    fun applyOrientation(landscape: Boolean) {
        activity?.requestedOrientation = if (landscape)
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        AppUiState.immersive = landscape
        setSystemBars(activity, hidden = landscape)
    }

    fun exitAll() {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        AppUiState.immersive = false
        setSystemBars(activity, hidden = false)
    }

    LaunchedEffect(page, active?.landscape, editing?.landscape) {
        when (page) {
            RemotePage.LIST -> exitAll()
            RemotePage.CONTROL -> applyOrientation(active?.landscape == true)
            RemotePage.EDITOR -> applyOrientation(editing?.landscape == true)
        }
    }

    DisposableEffect(Unit) {
        onDispose { exitAll() }
    }

    LaunchedEffect(toast) {
        if (toast != null) { delay(1600); vm.consumeToast() }
    }

    BackHandler(enabled = page != RemotePage.LIST) {
        page = RemotePage.LIST
        activeId = null
        editing = null
    }

    Box(Modifier.fillMaxSize()) {
        when (page) {
            RemotePage.LIST -> RemoteListPage(
                profiles = profiles,
                state = state,
                connectedName = connectedName,
                onOpen = { p -> activeId = p.id; page = RemotePage.CONTROL },
                onCustom = { landscape ->
                    val p = RemoteProfile(
                        id = ProfileRepo.newId(),
                        name = if (landscape) "自定义横屏" else "自定义竖屏",
                        landscape = landscape,
                    )
                    ProfileRepo.save(p)
                    editing = p
                    page = RemotePage.EDITOR
                },
                onEdit = { p -> editing = p; page = RemotePage.EDITOR },
                onLongPress = { p -> menuTarget = p },
            )

            RemotePage.CONTROL -> {
                if (active != null) {
                    ControlPage(
                        profile = active,
                        state = state,
                        connectedName = connectedName,
                        recording = recording,
                        recordCount = recordCount,
                        toast = toast,
                        onSend = { vm.sendCommand(it) },
                        onExit = { page = RemotePage.LIST; activeId = null },
                        onEdit = { editing = active; page = RemotePage.EDITOR },
                        onRecordToggle = {
                            if (recording) showMacroDialog = true else vm.startRecording()
                        },
                        onCancelRecord = { vm.cancelRecording() },
                    )
                } else {
                    LaunchedEffect(Unit) { page = RemotePage.LIST }
                }
            }

            RemotePage.EDITOR -> {
                val current = editing
                if (current != null) {
                    EditorPage(
                        profile = current,
                        onChange = { editing = it },
                        onExit = {
                            page = if (activeId == current.id) RemotePage.CONTROL else RemotePage.LIST
                        },
                        onSave = {
                            ProfileRepo.save(current)
                            page = if (activeId == current.id) RemotePage.CONTROL else RemotePage.LIST
                        },
                    )
                } else {
                    LaunchedEffect(Unit) { page = RemotePage.LIST }
                }
            }
        }
    }

    if (showMacroDialog) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showMacroDialog = false },
            title = { Text("保存宏", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = macroName,
                    onValueChange = { macroName = it },
                    label = { Text("宏名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.stopRecording(macroName)
                    showMacroDialog = false
                    macroName = ""
                }) { Text("保存", color = ACCENT) }
            },
            dismissButton = { TextButton(onClick = { showMacroDialog = false }) { Text("取消", color = Color(0xFF888888)) } },
        )
    }

    menuTarget?.let { p ->
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { menuTarget = null },
            title = { Text(p.name, color = Color.White) },
            text = { Text("选择要执行的操作", color = Color(0xFFAAAAAA), fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { menuTarget = null; editing = p; page = RemotePage.EDITOR }) {
                    Text("编辑", color = ACCENT)
                }
            },
            dismissButton = {
                Row {
                    if (!p.builtin) {
                        TextButton(onClick = { ProfileRepo.delete(p.id); menuTarget = null }) {
                            Text("删除", color = Color(0xFFE57373))
                        }
                    }
                    TextButton(onClick = {
                        renameText = p.name
                        renameTarget = p
                        menuTarget = null
                    }) { Text("重命名", color = Color(0xFFCCCCCC)) }
                }
            },
        )
    }

    renameTarget?.let { p ->
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { renameTarget = null },
            title = { Text("重命名配置", color = Color.White) },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameText.trim().ifEmpty { p.name }
                    ProfileRepo.save(p.copy(name = name))
                    if (editing?.id == p.id) editing = p.copy(name = name)
                    renameTarget = null
                }) { Text("确定", color = ACCENT) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("取消", color = Color(0xFF888888)) } },
        )
    }
}

/* ---------------- 遥控器列表页 ---------------- */

@Composable
private fun RemoteListPage(
    profiles: List<RemoteProfile>,
    state: com.bluetooth.carremote.data.ConnectionState,
    connectedName: String,
    onOpen: (RemoteProfile) -> Unit,
    onCustom: (Boolean) -> Unit,
    onEdit: (RemoteProfile) -> Unit,
    onLongPress: (RemoteProfile) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("遥控器", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            ConnectionBadge(state, connectedName)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { ModeTitle("竖屏模式", "默认竖屏，显示底部导航栏") }
            items(profiles.filter { !it.landscape }, key = { it.id }) { p ->
                ProfileRow(p, onOpen, onEdit, onLongPress)
            }
            item { AddRow("自定义 +", "新建竖屏遥控配置") { onCustom(false) } }

            item { Spacer(Modifier.height(10.dp)); ModeTitle("横屏模式", "进入后自动横屏，隐藏导航栏（沉浸式）") }
            items(profiles.filter { it.landscape }, key = { it.id }) { p ->
                ProfileRow(p, onOpen, onEdit, onLongPress)
            }
            item { AddRow("自定义 +", "新建横屏遥控配置") { onCustom(true) } }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ModeTitle(title: String, desc: String) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 16.dp).clip(RoundedCornerShape(2.dp)).background(ACCENT))
        Spacer(Modifier.width(8.dp))
        Text(title, color = Color(0xFFE0E0E0), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(10.dp))
        Text(desc, color = Color(0xFF666666), fontSize = 11.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileRow(
    p: RemoteProfile,
    onOpen: (RemoteProfile) -> Unit,
    onEdit: (RemoteProfile) -> Unit,
    onLongPress: (RemoteProfile) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CARD_BG2),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = { onOpen(p) }, onLongClick = { onLongPress(p) }),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SportsEsports, null, tint = ACCENT, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    "${p.components.size} 个组件" + if (p.builtin) " · 内置" else "",
                    color = Color(0xFF777777), fontSize = 11.sp,
                )
            }
            IconButton(onClick = { onEdit(p) }) {
                Icon(Icons.Filled.Edit, "编辑", tint = Color(0xFF888888), modifier = Modifier.size(18.dp))
            }
            Text("›", color = Color(0xFF555555), fontSize = 20.sp)
        }
    }
}

@Composable
private fun AddRow(title: String, desc: String, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF121212)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Add, null, tint = ACCENT, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = ACCENT, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(desc, color = Color(0xFF666666), fontSize = 11.sp)
            }
        }
    }
}

/* ---------------- 控制页 ---------------- */

@Composable
private fun ControlPage(
    profile: RemoteProfile,
    state: com.bluetooth.carremote.data.ConnectionState,
    connectedName: String,
    recording: Boolean,
    recordCount: Int,
    toast: String?,
    onSend: (String) -> Unit,
    onExit: () -> Unit,
    onEdit: () -> Unit,
    onRecordToggle: () -> Unit,
    onCancelRecord: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onExit) {
                Icon(Icons.Filled.ArrowBack, "退出", tint = Color(0xFFCCCCCC))
            }
            Text(profile.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            ConnectionBadge(state, connectedName)
            Spacer(Modifier.weight(1f))
            if (recording) {
                Icon(Icons.Filled.FiberManualRecord, null, tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                Text(" $recordCount 步 ", color = Color(0xFFFFAB91), fontSize = 12.sp)
            }
            DarkButton(if (recording) "停止录制" else "宏录制", onClick = onRecordToggle)
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, "编辑布局", tint = Color(0xFF888888), modifier = Modifier.size(20.dp))
            }
        }
        toast?.let {
            Box(Modifier.fillMaxWidth().background(Color(0xFF1F3A24)).padding(vertical = 4.dp)) {
                Text(it, color = Color(0xFFA5FFC0), fontSize = 12.sp, modifier = Modifier.align(Alignment.Center))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ControlCanvas(
                components = profile.components,
                editable = false,
                onSend = onSend,
            )
        }
    }
}

/* ---------------- 自定义编辑页 ---------------- */

@Composable
private fun EditorPage(
    profile: RemoteProfile,
    onChange: (RemoteProfile) -> Unit,
    onExit: () -> Unit,
    onSave: () -> Unit,
) {
    var drawer by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var configTarget by remember { mutableStateOf<ControlComponent?>(null) }
    var pendingPos by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var showKindPicker by remember { mutableStateOf(false) }

    fun addComponent(kind: ControlKind, x: Float, y: Float) {
        val c = ControlComponent(
            id = ProfileRepo.newIdForComponent(),
            kind = kind,
            label = kind.label,
            cmd = when (kind) {
                ControlKind.BUTTON -> "F"
                ControlKind.TOGGLE -> "ON"
                ControlKind.JOYSTICK -> "J,{x},{y}"
                ControlKind.SLIDER_H, ControlKind.SLIDER_V -> "V,{v}"
                ControlKind.SPRING_H, ControlKind.SPRING_V -> "S,{v}"
            },
            x = x, y = y,
            size = if (kind == ControlKind.JOYSTICK) 140 else 84,
        )
        onChange(profile.copy(components = profile.components + c))
        selectedId = c.id
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onExit) { Icon(Icons.Filled.ArrowBack, "退出", tint = Color(0xFFCCCCCC)) }
            Column(Modifier.weight(1f)) {
                Text(profile.name + " · 自定义", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("点击空白处添加组件，点击组件可配置", color = Color(0xFF666666), fontSize = 11.sp)
            }
            DarkButton("保存", onClick = onSave)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ControlCanvas(
                components = profile.components,
                editable = true,
                onSend = {},
                selectedId = selectedId,
                onTapComponent = { configTarget = it; selectedId = it.id },
                onTapBlank = { x, y ->
                    pendingPos = x to y
                    showKindPicker = true
                },
            )
            if (!drawer) {
                IconButton(
                    onClick = { drawer = true },
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                ) {
                    Icon(Icons.Filled.Menu, "组件菜单", tint = Color(0xFFAAAAAA))
                }
            }
            if (drawer) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .width(224.dp)
                            .fillMaxHeight()
                            .background(Color(0xFF141414))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("组件", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { drawer = false }) { Text("收起", color = ACCENT) }
                        }
                        HorizontalDivider(color = Color(0xFF262626))
                        Spacer(Modifier.height(6.dp))
                        Text("添加组件", color = Color(0xFF888888), fontSize = 11.sp)
                        ControlKind.entries.forEach { k ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { addComponent(k, 0.28f, 0.28f) }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.Add, null, tint = ACCENT, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(k.label, color = Color(0xFFDDDDDD), fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = Color(0xFF262626))
                        Spacer(Modifier.height(6.dp))
                        Text("已有组件（${profile.components.size}）", color = Color(0xFF888888), fontSize = 11.sp)
                        profile.components.forEach { c ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { configTarget = c; selectedId = c.id; drawer = false }
                                    .padding(vertical = 6.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    c.label.ifEmpty { c.kind.label },
                                    color = Color(0xFFDDDDDD), fontSize = 13.sp, modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        onChange(profile.copy(components = profile.components.filterNot { it.id == c.id }))
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Filled.Delete, "删除", tint = Color(0xFFE57373), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(Color(0x66000000))
                            .clickable { drawer = false },
                    )
                }
            }
        }
    }

    if (showKindPicker) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showKindPicker = false },
            title = { Text("添加组件", color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ControlKind.entries.forEach { k ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val pos = pendingPos ?: (0.3f to 0.3f)
                                    addComponent(k, pos.first, pos.second)
                                    showKindPicker = false
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(k.label, color = Color(0xFFDDDDDD), fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKindPicker = false }) { Text("取消", color = Color(0xFF888888)) }
            },
        )
    }

    configTarget?.let { c ->
        ComponentConfigDialog(
            c = c,
            onDismiss = { configTarget = null },
            onSave = { updated ->
                onChange(profile.copy(components = profile.components.map { if (it.id == updated.id) updated else it }))
                configTarget = null
            },
            onDelete = {
                onChange(profile.copy(components = profile.components.filterNot { it.id == c.id }))
                configTarget = null
            },
        )
    }
}

@Composable
private fun ComponentConfigDialog(
    c: ControlComponent,
    onDismiss: () -> Unit,
    onSave: (ControlComponent) -> Unit,
    onDelete: () -> Unit,
) {
    var label by remember { mutableStateOf(c.label) }
    var cmd by remember { mutableStateOf(c.cmd) }
    var cmdLong by remember { mutableStateOf(c.cmdLong) }
    var size by remember { mutableStateOf(c.size.toFloat()) }

    AlertDialog(
        containerColor = Color(0xFF1C1C1C),
        onDismissRequest = onDismiss,
        title = { Text("${c.kind.label} 配置", color = Color.White) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("名称") }, singleLine = true)
                OutlinedTextField(
                    value = cmd, onValueChange = { cmd = it }, singleLine = true,
                    label = { Text("指令（摇杆用 {x}/{y}，拖动条用 {v}）") },
                )
                if (c.kind == ControlKind.BUTTON || c.kind == ControlKind.TOGGLE) {
                    OutlinedTextField(
                        value = cmdLong, onValueChange = { cmdLong = it }, singleLine = true,
                        label = { Text(if (c.kind == ControlKind.BUTTON) "长按指令（可留空）" else "关闭指令") },
                    )
                }
                Text("尺寸：${size.toInt()} dp", color = Color(0xFFAAAAAA), fontSize = 12.sp)
                androidx.compose.material3.Slider(
                    value = size,
                    onValueChange = { size = it },
                    valueRange = 48f..220f,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(c.copy(label = label, cmd = cmd, cmdLong = cmdLong, size = size.toInt())) }) {
                Text("保存", color = ACCENT)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("删除", color = Color(0xFFE57373)) }
                TextButton(onClick = onDismiss) { Text("取消", color = Color(0xFF888888)) }
            }
        },
    )
}

/* ---------------- 工具 ---------------- */

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun setSystemBars(activity: Activity?, hidden: Boolean) {
    val window = activity?.window ?: return
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    if (hidden) controller.hide(WindowInsetsCompat.Type.systemBars())
    else controller.show(WindowInsetsCompat.Type.systemBars())
}
