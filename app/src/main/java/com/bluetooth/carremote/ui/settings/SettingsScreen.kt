package com.bluetooth.carremote.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bluetooth.carremote.data.DpadConfig
import com.bluetooth.carremote.data.ExtraButton
import com.bluetooth.carremote.data.Macro
import com.bluetooth.carremote.data.ModulePreset
import com.bluetooth.carremote.data.NewLineMode
import com.bluetooth.carremote.ui.common.SectionCard
import com.bluetooth.carremote.viewmodel.SettingsViewModel
import java.util.UUID

@Composable
fun SettingsScreen(nav: androidx.navigation.NavController) {
    val vm: SettingsViewModel = viewModel()
    val modulePreset by vm.modulePreset.collectAsState()
    val newLine by vm.newLineMode.collectAsState()
    val j1 by vm.j1Template.collectAsState()
    val j2 by vm.j2Template.collectAsState()
    val deadzone by vm.deadzone.collectAsState()
    val rateMs by vm.rateMs.collectAsState()
    val autoReconnect by vm.autoReconnect.collectAsState()
    val showHex by vm.showHex.collectAsState()
    val dpad1 by vm.dpad1.collectAsState()
    val dpad2 by vm.dpad2.collectAsState()
    val extras by vm.extraButtons.collectAsState()
    val macros by vm.macros.collectAsState()

    var showModuleDialog by remember { mutableStateOf(false) }
    var showNewLineDialog by remember { mutableStateOf(false) }
    var editingDpad by remember { mutableStateOf<Int?>(null) }
    var editingExtra by remember { mutableStateOf<ExtraButton?>(null) }
    var addingExtra by remember { mutableStateOf(false) }
    var renamingMacro by remember { mutableStateOf<Macro?>(null) }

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
        }
        Spacer(Modifier.height(10.dp))

        // 通讯
        SectionCard(title = "通讯") {
            ClickableRow("换行符", newLine.label) { showNewLineDialog = true }
            ToggleRow("自动重连", autoReconnect) { vm.setAutoReconnect(it) }
            ToggleRow("十六进制显示(预留)", showHex) { vm.setShowHex(it) }
        }
        Spacer(Modifier.height(10.dp))

        // 摇杆
        SectionCard(title = "摇杆（模板可用 {x} {y} 占位，范围 -100~100）") {
            FieldRow("摇杆1模板", j1) { vm.setJ1Template(it) }
            FieldRow("摇杆2模板", j2) { vm.setJ2Template(it) }
            FieldRow("死区(0-50)", deadzone.toString()) { vm.setDeadzone(it.toIntOrNull() ?: 8) }
            FieldRow("发送间隔(ms)", rateMs.toString()) { vm.setRateMs(it.toLongOrNull() ?: 80L) }
        }
        Spacer(Modifier.height(10.dp))

        // 按键组
        SectionCard(title = "按键配置（也可在遥控页长按编辑）") {
            ClickableRow("按键组 1", summary(dpad1)) { editingDpad = 1 }
            ClickableRow("按键组 2", summary(dpad2)) { editingDpad = 2 }
        }
        Spacer(Modifier.height(10.dp))

        // 额外按钮
        SectionCard(title = "额外可配置按钮（遥控页可展开执行）") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("共 ${extras.size} 个", color = Color(0xFF888888), fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { addingExtra = true }) { Icon(Icons.Filled.Add, null, tint = Color(0xFF3DDC84)) }
            }
            extras.forEach { btn ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(btn.label, color = Color(0xFFE0E0E0), fontSize = 13.sp)
                        val sub = if (!btn.macroId.isNullOrEmpty()) "绑定宏" else if (btn.data.isNotEmpty()) "发送: ${btn.data}" else "空"
                        Text(sub, color = Color(0xFF777777), fontSize = 11.sp)
                    }
                    IconButton(onClick = { editingExtra = btn }) { Icon(Icons.Filled.Edit, null, tint = Color(0xFF888888)) }
                    IconButton(onClick = { vm.removeExtraButton(btn.id) }) { Icon(Icons.Filled.Delete, null, tint = Color(0xFF888888)) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // 宏管理
        SectionCard(title = "录制的宏") {
            if (macros.isEmpty()) {
                Text("暂无宏，在遥控页使用“开始录制”生成。", color = Color(0xFF666666), fontSize = 12.sp)
            }
            macros.forEach { m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, color = Color(0xFFE0E0E0), fontSize = 13.sp)
                        Text("${m.steps.size} 步", color = Color(0xFF777777), fontSize = 11.sp)
                    }
                    IconButton(onClick = { renamingMacro = m }) { Icon(Icons.Filled.Edit, null, tint = Color(0xFF888888)) }
                    IconButton(onClick = { vm.deleteMacro(m.id) }) { Icon(Icons.Filled.Delete, null, tint = Color(0xFF888888)) }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("蓝牙遥控助手 v2.0 · 支持经典 SPP(HC-05/06) 与多种 BLE 模块自动适配", color = Color(0xFF444444), fontSize = 11.sp)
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
    // 按键编辑
    editingDpad?.let { g ->
        val cfg = if (g == 1) dpad1 else dpad2
        DpadEditorDialog(
            initial = cfg,
            title = "配置按键组 $g",
            onDismiss = { editingDpad = null },
            onSave = { if (g == 1) vm.saveDpad1(it) else vm.saveDpad2(it); editingDpad = null },
        )
    }
    // 新增/编辑额外按钮
    if (addingExtra || editingExtra != null) {
        val target = editingExtra
        ExtraButtonEditorDialog(
            initial = target,
            macros = macros,
            onDismiss = { addingExtra = false; editingExtra = null },
            onSave = { btn ->
                val list = extras.toMutableList()
                if (target == null) list.add(btn) else {
                    val i = list.indexOfFirst { it.id == target.id }
                    if (i >= 0) list[i] = btn
                }
                vm.setExtraButtons(list)
                addingExtra = false; editingExtra = null
            },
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
}

private fun summary(c: DpadConfig): String = listOf(c.up, c.down, c.left, c.right, c.center).filter { it.isNotEmpty() }.joinToString(" ")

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
private fun FieldRow(label: String, value: String, onChange: (String) -> Unit) {
    var local by remember(value) { mutableStateOf(value) }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFAAAAAA), fontSize = 13.sp, modifier = Modifier.width(110.dp))
        OutlinedTextField(value = local, onValueChange = { local = it; onChange(it) }, singleLine = true, modifier = Modifier.fillMaxWidth())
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

@Composable
private fun DpadEditorDialog(initial: DpadConfig, title: String, onDismiss: () -> Unit, onSave: (DpadConfig) -> Unit) {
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
                EditField("上 ↑", up) { up = it }
                EditField("下 ↓", down) { down = it }
                EditField("左 ←", left) { left = it }
                EditField("右 →", right) { right = it }
                EditField("中 ●", center) { center = it }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(DpadConfig(up, down, left, right, center)) }) { Text("保存", color = Color(0xFF3DDC84)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = Color(0xFFAAAAAA)) } },
    )
}

@Composable
private fun EditField(label: String, value: String, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFAAAAAA), fontSize = 13.sp, modifier = Modifier.width(54.dp))
        OutlinedTextField(value = value, onValueChange = onChange, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ExtraButtonEditorDialog(
    initial: ExtraButton?,
    macros: List<Macro>,
    onDismiss: () -> Unit,
    onSave: (ExtraButton) -> Unit,
) {
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var data by remember { mutableStateOf(initial?.data ?: "") }
    var expanded by remember { mutableStateOf(false) }
    var macroId by remember { mutableStateOf(initial?.macroId) }
    AlertDialog(
        containerColor = Color(0xFF1C1C1C),
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加按钮" else "编辑按钮", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("按钮名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = data, onValueChange = { data = it }, label = { Text("发送内容（选填）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("绑定宏（可选）", color = Color(0xFFAAAAAA), fontSize = 12.sp)
                Box {
                    TextButton(onClick = { expanded = true }) {
                        val name = macros.firstOrNull { it.id == macroId }?.name ?: "无"
                        Text(name, color = Color(0xFF3DDC84))
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text("无") }, onClick = { macroId = null; expanded = false })
                        macros.forEach { m ->
                            DropdownMenuItem(text = { Text(m.name) }, onClick = { macroId = m.id; data = ""; expanded = false })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (label.isNotEmpty()) {
                    onSave(ExtraButton(initial?.id ?: UUID.randomUUID().toString(), label, data, macroId))
                }
            }) { Text("保存", color = Color(0xFF3DDC84)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = Color(0xFFAAAAAA)) } },
    )
}
