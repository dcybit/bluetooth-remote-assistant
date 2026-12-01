package com.bluetooth.carremote.ui.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bluetooth.carremote.BuildConfig
import com.bluetooth.carremote.data.Macro
import com.bluetooth.carremote.data.MacroStep
import com.bluetooth.carremote.data.ModulePreset
import com.bluetooth.carremote.data.NewLineMode
import com.bluetooth.carremote.data.TextEncoding
import com.bluetooth.carremote.data.UpdateRepository
import com.bluetooth.carremote.service.ConnectionService
import com.bluetooth.carremote.ui.common.SectionCard
import com.bluetooth.carremote.viewmodel.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(nav: androidx.navigation.NavController) {
    val vm: SettingsViewModel = viewModel()
    val modulePreset by vm.modulePreset.collectAsState()
    val newLine by vm.newLineMode.collectAsState()
    val encoding by vm.textEncoding.collectAsState()
    val autoReconnect by vm.autoReconnect.collectAsState()
    val showHex by vm.showHex.collectAsState()
    val autoUpdate by vm.autoUpdate.collectAsState()
    val loopIntervalMs by vm.loopIntervalMs.collectAsState()
    val loopTimes by vm.loopTimes.collectAsState()
    val bleMtu by vm.bleMtu.collectAsState()
    val customUuidEnabled by vm.customUuidEnabled.collectAsState()
    val customServiceUuid by vm.customServiceUuid.collectAsState()
    val customWriteUuid by vm.customWriteUuid.collectAsState()
    val customNotifyUuid by vm.customNotifyUuid.collectAsState()
    val language by vm.language.collectAsState()
    val keepAlive by vm.keepAlive.collectAsState()
    val macros by vm.macros.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showModuleDialog by remember { mutableStateOf(false) }
    var showNewLineDialog by remember { mutableStateOf(false) }
    var showEncodingDialog by remember { mutableStateOf(false) }
    var renamingMacro by remember { mutableStateOf<Macro?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateRepository.Info?>(null) }
    var showLoopDialog by remember { mutableStateOf(false) }
    var showMtuDialog by remember { mutableStateOf(false) }
    var showUuidDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var editingMacro by remember { mutableStateOf<Macro?>(null) }

    fun checkUpdate() {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { UpdateRepository.latest() } }
            checkingUpdate = false
            result.onSuccess { info ->
                if (info.sha == BuildConfig.GIT_COMMIT) {
                    Toast.makeText(context, "已是最新版本", Toast.LENGTH_SHORT).show()
                } else {
                    updateInfo = info
                }
            }.onFailure {
                Toast.makeText(context, "检查更新失败：${it.message ?: "网络错误"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun downloadUpdate(info: UpdateRepository.Info) {
        val url = info.apkUrl ?: return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { UpdateRepository.install(context, UpdateRepository.download(context, url)) }
            }
            if (result.isFailure) {
                Toast.makeText(context, "下载失败：${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null, tint = Color(0xFFCCCCCC)) }
            Text("设置", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        // 模块适配
        SectionCard(title = "蓝牙模块") {
            ClickableRow("模块类型", modulePreset.label) { showModuleDialog = true }
            ClickableRow("BLE MTU", if (bleMtu == 0) "默认（20 字节分包）" else "$bleMtu 字节") { showMtuDialog = true }
            ToggleRow("自定义 UUID", customUuidEnabled) {
                vm.setCustomUuid(it, customServiceUuid, customWriteUuid, customNotifyUuid)
            }
            ClickableRow("服务 UUID", customServiceUuid.ifEmpty { "未设置" }) { showUuidDialog = true }
        }
        Spacer(Modifier.height(10.dp))

        // 通讯
        SectionCard(title = "通讯") {
            ClickableRow("换行符", newLine.label) { showNewLineDialog = true }
            ClickableRow("中文编码", encoding.label) { showEncodingDialog = true }
            ClickableRow(
                "循环发送",
                "$loopIntervalMs ms · ${if (loopTimes == 0) "无限" else "${loopTimes} 次"}",
            ) { showLoopDialog = true }
            ToggleRow("自动重连", autoReconnect) { vm.setAutoReconnect(it) }
            ToggleRow("十六进制显示", showHex) { vm.setShowHex(it) }
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = "通用") {
            ClickableRow(
                "界面语言",
                when (language) { "zh" -> "中文"; "en" -> "English"; else -> "跟随系统" },
            ) { showLanguageDialog = true }
            ToggleRow("后台保活通知", keepAlive) {
                vm.setKeepAlive(it)
                if (it) ConnectionService.start(context) else ConnectionService.stop(context)
            }
        }
        Spacer(Modifier.height(10.dp))

        // 更新
        SectionCard(title = "更新") {
            ClickableRow("检查更新", if (checkingUpdate) "检查中…" else "GitHub 提交") { checkUpdate() }
            ToggleRow("自动更新", autoUpdate) { vm.setAutoUpdate(it) }
            Text(
                "有新提交且最新 Release 含 APK 时，自动下载并提示安装。",
                color = Color(0xFF666666), fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(10.dp))

        // 帮助
        SectionCard(title = "帮助") {
            ClickableRow("图标说明", "查看各页面图标含义") { nav.navigate("help") }
        }
        Spacer(Modifier.height(10.dp))

        // 宏管理
        SectionCard(title = "录制的宏（在遥控器画布中作为宏按钮使用）") {
            if (macros.isEmpty()) {
                Text("暂无宏，在遥控页使用“宏录制”生成后会自动作为宏按钮添加到当前配置。", color = Color(0xFF666666), fontSize = 12.sp)
            }
            macros.forEach { m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, color = Color(0xFFE0E0E0), fontSize = 13.sp)
                        Text("${m.steps.size} 步", color = Color(0xFF777777), fontSize = 11.sp)
                    }
                    IconButton(onClick = { renamingMacro = m }) { Icon(Icons.Outlined.Edit, null, tint = Color(0xFF888888)) }
                    IconButton(onClick = { editingMacro = m }) { Icon(Icons.Filled.Menu, "编辑宏步骤", tint = Color(0xFF66B6FF)) }
                    IconButton(onClick = { vm.deleteMacro(m.id) }) { Icon(Icons.Outlined.Delete, null, tint = Color(0xFFE57373)) }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "蓝牙遥控助手 v${BuildConfig.VERSION_NAME} · 支持经典 SPP(HC-05/06) 与多种 BLE 模块自动适配",
            color = Color(0xFF444444), fontSize = 11.sp,
        )
        Spacer(Modifier.height(20.dp))
    }

    // 模块选择
    if (showModuleDialog) {
        SingleChoiceDialog(
            title = "选择模块类型",
            options = ModulePreset.entries.map { it.label },
            selected = modulePreset.ordinal,
            onSelect = { vm.setModulePreset(ModulePreset.entries[it]); showModuleDialog = false },
            onDismiss = { showModuleDialog = false },
        )
    }
    // 换行符
    if (showNewLineDialog) {
        SingleChoiceDialog(
            title = "选择换行符",
            options = NewLineMode.entries.map { it.label },
            selected = newLine.ordinal,
            onSelect = { vm.setNewLineMode(NewLineMode.entries[it]); showNewLineDialog = false },
            onDismiss = { showNewLineDialog = false },
        )
    }
    // 中文编码
    if (showEncodingDialog) {
        SingleChoiceDialog(
            title = "选择中文编码（收发需与模块一致）",
            options = TextEncoding.entries.map { it.label },
            selected = encoding.ordinal,
            onSelect = { vm.setTextEncoding(TextEncoding.entries[it]); showEncodingDialog = false },
            onDismiss = { showEncodingDialog = false },
        )
    }
    // 重命名宏
    renamingMacro?.let { m ->
        var name by remember { mutableStateOf(m.name) }
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { renamingMacro = null },
            title = { Text("重命名宏", color = Color.White) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.renameMacro(m.id, name); renamingMacro = null }) { Text("确定", color = Color(0xFF3DDC84)) } },
            dismissButton = { TextButton(onClick = { renamingMacro = null }) { Text("取消", color = Color(0xFFAAAAAA)) } },
        )
    }

    if (showLanguageDialog) {
        val options = listOf("system" to "跟随系统", "zh" to "中文", "en" to "English")
        SingleChoiceDialog(
            title = "界面语言（部分界面逐步适配）",
            options = options.map { it.second },
            selected = options.indexOfFirst { it.first == language }.coerceAtLeast(0),
            onSelect = { vm.setLanguage(options[it].first); showLanguageDialog = false },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showLoopDialog) {
        var interval by remember(showLoopDialog) { mutableStateOf(loopIntervalMs.toString()) }
        var times by remember(showLoopDialog) { mutableStateOf(loopTimes.toString()) }
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showLoopDialog = false },
            title = { Text("默认循环发送参数", color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(value = interval, onValueChange = { interval = it }, label = { Text("间隔（毫秒）") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = times, onValueChange = { times = it }, label = { Text("次数（0=无限）") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setLoopConfig(interval.toLongOrNull() ?: 1000L, times.toIntOrNull() ?: 0)
                    showLoopDialog = false
                }) { Text("确定", color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { showLoopDialog = false }) { Text("取消", color = Color(0xFFAAAAAA)) } },
        )
    }

    if (showMtuDialog) {
        var mtu by remember(showMtuDialog) { mutableStateOf(if (bleMtu == 0) "" else bleMtu.toString()) }
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showMtuDialog = false },
            title = { Text("BLE MTU（空 = 不协商）", color = Color.White) },
            text = {
                Column {
                    Text("范围 23–512，协商成功后按 MTU-3 分包。", color = Color(0xFF888888), fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = mtu, onValueChange = { mtu = it }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setBleMtu(mtu.toIntOrNull() ?: 0)
                    showMtuDialog = false
                }) { Text("确定", color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { showMtuDialog = false }) { Text("取消", color = Color(0xFFAAAAAA)) } },
        )
    }

    if (showUuidDialog) {
        var svc by remember(showUuidDialog) { mutableStateOf(customServiceUuid) }
        var wr by remember(showUuidDialog) { mutableStateOf(customWriteUuid) }
        var nt by remember(showUuidDialog) { mutableStateOf(customNotifyUuid) }
        var enabled by remember(showUuidDialog) { mutableStateOf(customUuidEnabled) }
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showUuidDialog = false },
            title = { Text("自定义 BLE UUID", color = Color.White) },
            text = {
                Column {
                    ToggleRow("启用自定义 UUID", enabled) { enabled = it }
                    OutlinedTextField(value = svc, onValueChange = { svc = it }, label = { Text("Service UUID") }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = wr, onValueChange = { wr = it }, label = { Text("Write UUID") }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = nt, onValueChange = { nt = it }, label = { Text("Notify UUID（可空）") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.setCustomUuid(enabled, svc, wr, nt); showUuidDialog = false }) { Text("确定", color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { showUuidDialog = false }) { Text("取消", color = Color(0xFFAAAAAA)) } },
        )
    }

    editingMacro?.let { m ->
        var drafts by remember(m.id) { mutableStateOf(m.steps.map { it.delayMs.toString() to it.data }) }
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { editingMacro = null },
            title = { Text("编辑宏步骤：${m.name}", color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    drafts.forEachIndexed { index, step ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = step.first,
                                onValueChange = { v -> drafts = drafts.toMutableList().also { it[index] = v to step.second } },
                                label = { Text("延时 ms") },
                                modifier = Modifier.weight(0.35f),
                                singleLine = true,
                            )
                            Spacer(Modifier.width(6.dp))
                            OutlinedTextField(
                                value = step.second,
                                onValueChange = { v -> drafts = drafts.toMutableList().also { it[index] = step.first to v } },
                                label = { Text("指令") },
                                modifier = Modifier.weight(0.65f),
                                singleLine = true,
                            )
                        }
                    }
                    TextButton(onClick = { drafts = drafts + ("0" to "") }) { Text("+ 添加步骤", color = Color(0xFF3DDC84)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveMacro(m.copy(steps = drafts.map { MacroStep(it.first.toLongOrNull() ?: 0L, it.second) }))
                    editingMacro = null
                }) { Text("保存", color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { editingMacro = null }) { Text("取消", color = Color(0xFFAAAAAA)) } },
        )
    }
    // 更新提示
    updateInfo?.let { info ->
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { updateInfo = null },
            title = { Text("发现新版本", color = Color.White) },
            text = {
                Column {
                    Text("提交 ${info.sha.take(7)} · ${info.date}", color = Color(0xFF888888), fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(info.message, color = Color(0xFFDDDDDD), fontSize = 13.sp)
                    if (info.apkUrl == null) {
                        Spacer(Modifier.height(8.dp))
                        Text("最新 Release 暂无 APK，可前往仓库查看。", color = Color(0xFFFFC107), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                if (info.apkUrl != null) {
                    TextButton(onClick = { downloadUpdate(info); updateInfo = null }) { Text("下载安装", color = Color(0xFF3DDC84)) }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { UpdateRepository.openRepo(context); updateInfo = null }) { Text("仓库", color = Color(0xFFAAAAAA)) }
                    TextButton(onClick = { updateInfo = null }) { Text("关闭", color = Color(0xFFAAAAAA)) }
                }
            },
        )
    }
}

@Composable
private fun ClickableRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color(0xFFD0D0D0), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color(0xFF3DDC84), fontSize = 13.sp)
        Text("  ›", color = Color(0xFF555555), fontSize = 16.sp)
    }
}
@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFD0D0D0), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF3DDC84), checkedTrackColor = Color(0xFF1B5E20)),
        )
    }
}

@Composable
private fun SingleChoiceDialog(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        containerColor = Color(0xFF1C1C1C),
        onDismissRequest = onDismiss,
        title = { Text(title, color = Color.White) },
        text = {
            Column {
                options.forEachIndexed { i, opt ->
                    TextButton(onClick = { onSelect(i) }, modifier = Modifier.fillMaxWidth()) {
                        Text(opt, color = if (i == selected) Color(0xFF3DDC84) else Color(0xFFCCCCCC), fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭", color = Color(0xFFAAAAAA)) } },
    )
}
