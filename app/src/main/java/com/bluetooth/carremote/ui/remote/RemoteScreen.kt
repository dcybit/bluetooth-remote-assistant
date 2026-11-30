package com.bluetooth.carremote.ui.remote

import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.data.DpadConfig
import com.bluetooth.carremote.data.DpadKey
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.ui.common.ConnectionBadge
import com.bluetooth.carremote.ui.common.DarkButton
import com.bluetooth.carremote.ui.common.SectionCard
import com.bluetooth.carremote.viewmodel.RemoteViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RemoteScreen(nav: androidx.navigation.NavController) {
    val vm: RemoteViewModel = viewModel()
    val mode by vm.mode.collectAsState()
    val state by vm.state.collectAsState()
    val connectedName by vm.connectedName.collectAsState()
    val recording by vm.recording.collectAsState()
    val recordCount by vm.recordCount.collectAsState()
    val toast by vm.toast.collectAsState()
    val extraButtons by SettingsRepo.extraButtons.collectAsState()
    val dpad1 by SettingsRepo.dpad1.collectAsState()
    val dpad2 by SettingsRepo.dpad2.collectAsState()
    val deadzone by SettingsRepo.joystickDeadzone.collectAsState()

    var extraExpanded by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var macroName by remember { mutableStateOf("") }
    var editingGroup by remember { mutableStateOf<Int?>(null) }

    // 进入遥控页强制横屏，离开时还原
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        onDispose {
            activity?.requestedOrientation =
                previous ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var visibleToast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) {
        if (toast != null) {
            visibleToast = toast
            vm.consumeToast()
            delay(2000)
            visibleToast = null
        }
    }

    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        // 横屏时连接状态已在顶栏展示，提示条会挤占摇杆空间，故仅竖屏显示
        if (!isLandscape) {
            visibleToast?.let { msg ->
                Box(Modifier.fillMaxWidth().background(Color(0xFF1F3A24)).padding(vertical = 6.dp)) {
                    Text(msg, color = Color(0xFFA5FFC0), fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        // 顶栏
        Row(Modifier.fillMaxWidth().padding(vertical = if (isLandscape) 4.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "退出", tint = Color(0xFFCCCCCC))
            }
            Text("遥控器", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (isLandscape) {
                Spacer(Modifier.width(16.dp))
                ConnectionBadge(state, connectedName)
            }
            Spacer(Modifier.weight(1f))
            DarkButton(if (mode == RemoteViewModel.Mode.JOYSTICK) "摇杆" else "按键", onClick = {
                vm.switchMode(if (mode == RemoteViewModel.Mode.JOYSTICK) RemoteViewModel.Mode.BUTTON else RemoteViewModel.Mode.JOYSTICK)
            })
        }

        // 连接状态（横屏时已合并到顶栏，节省高度）
        if (!isLandscape) {
            SectionCard(title = "连接") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ConnectionBadge(state, connectedName)
                    Spacer(Modifier.weight(1f))
                    if (state != ConnectionState.CONNECTED) {
                        TextButton(onClick = { nav.navigate("devices") }) { Text("去连接 ›", color = Color(0xFF3DDC84)) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // 额外可配置按钮（可展开）
        val extrasCard: @Composable () -> Unit = {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161616)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = if (isLandscape) 2.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("额外按钮（${extraButtons.size}）", color = Color(0xFFB0B0B0), fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { extraExpanded = !extraExpanded }) {
                        Icon(if (extraExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = Color(0xFFAAAAAA))
                    }
                }
                if (extraExpanded) {
                    if (extraButtons.isEmpty()) {
                        Text(
                            "暂无额外按钮，可在“设置”中添加，或使用录制功能自动生成。",
                            color = Color(0xFF666666), fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp),
                        )
                    } else {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 4.dp).padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            extraButtons.forEach { btn ->
                                Card(
                                    onClick = { vm.executeExtra(btn) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF242424)),
                                    modifier = Modifier.height(64.dp).width(110.dp),
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(btn.label, color = Color(0xFFE0E0E0), fontSize = 13.sp, textAlign = TextAlign.Center)
                                            if (!btn.macroId.isNullOrEmpty()) {
                                                Text("宏", color = Color(0xFF3DDC84), fontSize = 10.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 录制条
        val recordCard: @Composable () -> Unit = {
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = if (recording) Color(0xFF2A1414) else Color(0xFF161616)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(if (isLandscape) 4.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.FiberManualRecord,
                        null,
                        tint = if (recording) Color(0xFFFF5252) else Color(0xFF777777),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (recording) "录制中… 已记录 $recordCount 步" else "指令录制（操作将被记录）",
                        color = if (recording) Color(0xFFFFAB91) else Color(0xFFAAAAAA), fontSize = 13.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    if (recording) {
                        DarkButton("取消", onClick = { vm.cancelRecording() })
                        Spacer(Modifier.size(8.dp))
                        DarkButton("停止", onClick = { showNameDialog = true })
                    } else {
                        DarkButton("开始录制", onClick = { vm.startRecording() })
                    }
                }
            }
        }

        // 横屏时两张卡片并排，为摇杆/十字键腾出垂直空间
        if (isLandscape) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { extrasCard() }
                Box(Modifier.weight(1f)) { recordCard() }
            }
        } else {
            extrasCard()
            Spacer(Modifier.height(10.dp))
            recordCard()
        }
        Spacer(Modifier.height(if (isLandscape) 4.dp else 12.dp))

        // 控制区
        if (mode == RemoteViewModel.Mode.JOYSTICK) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val j1 by vm.joy1.collectAsState()
                    Joystick(size = if (isLandscape) 120.dp else 170.dp, deadzone = deadzone, onMove = { x, y -> vm.onJoystick1(x, y) })
                    if (!isLandscape) Text("摇杆1  ${j1.first},${j1.second}", color = Color(0xFF888888), fontSize = 11.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val j2 by vm.joy2.collectAsState()
                    Joystick(size = if (isLandscape) 120.dp else 170.dp, deadzone = deadzone, onMove = { x, y -> vm.onJoystick2(x, y) })
                    if (!isLandscape) Text("摇杆2  ${j2.first},${j2.second}", color = Color(0xFF888888), fontSize = 11.sp)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                DpadPad(1, dpad1, onPress = { vm.pressDpad(1, it) }, compact = isLandscape) { editingGroup = 1 }
                DpadPad(2, dpad2, onPress = { vm.pressDpad(2, it) }, compact = isLandscape) { editingGroup = 2 }
            }
            Spacer(Modifier.height(8.dp))
            Text("长按按键可配置指令", color = Color(0xFF666666), fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(if (isLandscape) 4.dp else 16.dp))
    }

    // 命名对话框
    if (showNameDialog) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showNameDialog = false; vm.cancelRecording() },
            title = { Text("保存宏", color = Color.White) },
            text = {
                Column {
                    Text("为本次录制命名：", color = Color(0xFFB0B0B0), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = macroName,
                        onValueChange = { macroName = it },
                        placeholder = { Text("例如：前进右转", color = Color(0xFF666666)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.stopRecording(macroName)
                    macroName = ""
                    showNameDialog = false
                }) { Text("保存", color = Color(0xFF3DDC84)) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false; vm.cancelRecording() }) { Text("取消", color = Color(0xFFAAAAAA)) }
            },
        )
    }

    // 按键配置对话框
    editingGroup?.let { group ->
        val cfg = if (group == 1) dpad1 else dpad2
        DpadEditorDialog(
            initial = cfg,
            title = if (group == 1) "配置按键组 1" else "配置按键组 2",
            onDismiss = { editingGroup = null },
            onSave = { newCfg ->
                if (group == 1) SettingsRepo.setDpad1(newCfg) else SettingsRepo.setDpad2(newCfg)
                editingGroup = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DpadPad(group: Int, config: DpadConfig, onPress: (DpadKey) -> Unit, compact: Boolean = false, onLongPress: () -> Unit) {
    val keySize = if (compact) 46.dp else 62.dp
    val gap = if (compact) 3.dp else 6.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap)) {
        KeyBtn("↑", onPress = { onPress(DpadKey.UP) }, onLongPress = onLongPress, label = config.up, size = keySize)
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            KeyBtn("←", onPress = { onPress(DpadKey.LEFT) }, onLongPress = onLongPress, label = config.left, size = keySize)
            KeyBtn("●", onPress = { onPress(DpadKey.CENTER) }, onLongPress = onLongPress, label = config.center, size = keySize - 8.dp)
            KeyBtn("→", onPress = { onPress(DpadKey.RIGHT) }, onLongPress = onLongPress, label = config.right, size = keySize)
        }
        KeyBtn("↓", onPress = { onPress(DpadKey.DOWN) }, onLongPress = onLongPress, label = config.down, size = keySize)
        Spacer(Modifier.height(2.dp))
        Text("组$group", color = Color(0xFF666666), fontSize = 11.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeyBtn(
    text: String,
    onPress: () -> Unit,
    onLongPress: () -> Unit,
    label: String = "",
    size: androidx.compose.ui.unit.Dp = 62.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF222222))
            .combinedClickable(onClick = onPress, onLongClick = onLongPress),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, color = Color(0xFFE0E0E0), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (label.isNotEmpty()) Text(label, color = Color(0xFF3DDC84), fontSize = 9.sp)
        }
    }
}

@Composable
private fun DpadEditorDialog(
    initial: DpadConfig,
    title: String,
    onDismiss: () -> Unit,
    onSave: (DpadConfig) -> Unit,
) {
    var up by remember { mutableStateOf(initial.up) }
    var down by remember { mutableStateOf(initial.down) }
    var left by remember { mutableStateOf(initial.left) }
    var right by remember { mutableStateOf(initial.right) }
    var center by remember { mutableStateOf(initial.center) }
    AlertDialog(
        containerColor = Color(0xFF1C1C1C),
        onDismissRequest = onDismiss,
        title = { Text(title, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("上 ↑", up) { up = it }
                Field("下 ↓", down) { down = it }
                Field("左 ←", left) { left = it }
                Field("右 →", right) { right = it }
                Field("中 ●", center) { center = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(DpadConfig(up, down, left, right, center)) }) { Text("保存", color = Color(0xFF3DDC84)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = Color(0xFFAAAAAA)) } },
    )
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFAAAAAA), fontSize = 13.sp, modifier = Modifier.width(54.dp))
        OutlinedTextField(value = value, onValueChange = onChange, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

/** 从任意 Context 向上查找宿主 Activity */
private fun android.content.Context.findActivity(): android.app.Activity? {
    var ctx: android.content.Context? = this
    while (ctx is android.content.ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
