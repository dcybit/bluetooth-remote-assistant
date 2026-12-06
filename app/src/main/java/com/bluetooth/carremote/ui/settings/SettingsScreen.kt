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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bluetooth.carremote.BuildConfig
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.Macro
import com.bluetooth.carremote.data.MacroStep
import com.bluetooth.carremote.data.ModulePreset
import com.bluetooth.carremote.data.NewLineMode
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.data.TextEncoding
import com.bluetooth.carremote.data.UpdateRepository
import com.bluetooth.carremote.service.ConnectionService
import com.bluetooth.carremote.ui.common.SectionCard
import com.bluetooth.carremote.viewmodel.SettingsViewModel
import java.io.IOException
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
    val clipboard = LocalClipboardManager.current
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
            try {
                val info = withContext(Dispatchers.IO) { UpdateRepository.checkForUpdate() }
                if (info == null) {
                    Toast.makeText(context, L10n.text("set_latest", language), Toast.LENGTH_SHORT).show()
                } else {
                    updateInfo = info
                }
            } catch (e: IOException) {
                Toast.makeText(context, L10n.text("set_network_error", language), Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, L10n.text("set_check_fail", language) + (e.message ?: ""), Toast.LENGTH_LONG).show()
            } finally {
                checkingUpdate = false
            }
        }
    }

    fun downloadUpdate(info: UpdateRepository.Info) {
        val url = info.apkUrl ?: return
        scope.launch {
            val result = runCatching {
                // 下载在 IO 线程；install 内部 startActivity 必须在主线程执行
                val file = withContext(Dispatchers.IO) { UpdateRepository.download(context, url) }
                UpdateRepository.install(context, file)
            }
            result.fold(
                onSuccess = { installed ->
                    // install 返回 false：多半是未开启「安装未知应用」权限，已跳转系统设置
                    if (!installed) {
                        Toast.makeText(context, L10n.text("set_install_permission", language), Toast.LENGTH_LONG).show()
                    }
                },
                onFailure = {
                    Toast.makeText(context, L10n.text("set_download_fail", language) + (it.message ?: ""), Toast.LENGTH_LONG).show()
                },
            )
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null, tint = Color(0xFFCCCCCC)) }
            Text(L10n.text("title_settings", language), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        // 模块适配
        SectionCard(title = L10n.text("set_bt_module", language)) {
            ClickableRow(L10n.text("set_module_type", language), L10n.modulePresetLabel(modulePreset, language)) { showModuleDialog = true }
            ClickableRow(L10n.text("set_mtu", language), if (bleMtu == 0) L10n.text("set_mtu_default", language) else "$bleMtu ${L10n.text("unit_bytes", language)}") { showMtuDialog = true }
            ToggleRow(L10n.text("set_custom_uuid", language), customUuidEnabled) { enable ->
                if (enable && (!isValidUuid(customServiceUuid) || !isValidUuid(customWriteUuid))) {
                    Toast.makeText(context, L10n.text("set_uuid_invalid", language), Toast.LENGTH_SHORT).show()
                } else {
                    vm.setCustomUuid(enable, customServiceUuid, customWriteUuid, customNotifyUuid)
                }
            }
            ClickableRow(L10n.text("set_service_uuid", language), customServiceUuid.ifEmpty { L10n.text("set_not_set", language) }) { showUuidDialog = true }
        }
        Spacer(Modifier.height(10.dp))

        // 通讯
        SectionCard(title = L10n.text("set_comm", language)) {
            ClickableRow(L10n.text("set_newline", language), newLine.label) { showNewLineDialog = true }
            ClickableRow(L10n.text("set_encoding", language), L10n.encodingLabel(encoding, language)) { showEncodingDialog = true }
            ClickableRow(
                L10n.text("set_loop", language),
                "$loopIntervalMs ms · ${if (loopTimes == 0) L10n.text("set_unlimited", language) else "$loopTimes ${L10n.text("unit_times", language)}"}",
            ) { showLoopDialog = true }
            ToggleRow(L10n.text("set_auto_reconnect", language), autoReconnect) { vm.setAutoReconnect(it) }
            ToggleRow(L10n.text("set_hex_display", language), showHex) { vm.setShowHex(it) }
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = L10n.text("set_general", language)) {
            ClickableRow(
                L10n.text("set_language", language),
                when (language) { "zh" -> "中文"; "en" -> "English"; else -> L10n.text("set_follow_system", language) },
            ) { showLanguageDialog = true }
            ToggleRow(L10n.text("set_keepalive", language), keepAlive) {
                vm.setKeepAlive(it)
                if (it) runCatching { ConnectionService.start(context) } else ConnectionService.stop(context)
            }
        }
        Spacer(Modifier.height(10.dp))

        // 更新
        SectionCard(title = L10n.text("set_update", language)) {
            ClickableRow(L10n.text("set_check_update", language), if (checkingUpdate) L10n.text("set_checking", language) else "GitHub") { checkUpdate() }
            ToggleRow(L10n.text("set_auto_update", language), autoUpdate) { vm.setAutoUpdate(it) }
            Text(
                L10n.text("set_auto_update_hint", language),
                color = Color(0xFF666666), fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(10.dp))

        // 帮助
        SectionCard(title = L10n.text("set_help", language)) {
            ClickableRow(L10n.text("set_icons", language), "") { nav.navigate("help") }
        }
        Spacer(Modifier.height(10.dp))

        // 说明
        SectionCard(title = L10n.text("set_info", language)) {
            Text("${L10n.text("set_author", language)}：${UpdateRepository.AUTHOR}", color = Color(0xFFD0D0D0), fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    UpdateRepository.REPO_URL,
                    color = Color(0xFF66B6FF),
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(UpdateRepository.REPO_URL))
                    Toast.makeText(context, L10n.text("debug_copied", language), Toast.LENGTH_SHORT).show()
                }) {
                    Text(L10n.text("set_copy", language), color = Color(0xFF3DDC84), fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // 宏管理
        SectionCard(title = L10n.text("set_macros_title", language)) {
            if (macros.isEmpty()) {
                Text(L10n.text("set_no_macro", language), color = Color(0xFF666666), fontSize = 12.sp)
            }
            macros.forEach { m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, color = Color(0xFFE0E0E0), fontSize = 13.sp)
                        Text("${m.steps.size}${L10n.text("remote_steps", language)}", color = Color(0xFF777777), fontSize = 11.sp)
                    }
                    IconButton(onClick = { renamingMacro = m }) { Icon(Icons.Outlined.Edit, null, tint = Color(0xFF888888)) }
                    IconButton(onClick = { editingMacro = m }) { Icon(Icons.Filled.Menu, L10n.text("cd_edit_steps", language), tint = Color(0xFF66B6FF)) }
                    IconButton(onClick = { vm.deleteMacro(m.id) }) { Icon(Icons.Outlined.Delete, null, tint = Color(0xFFE57373)) }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "${L10n.text("title_home", language)} v${BuildConfig.VERSION_NAME} · ${L10n.text("set_about", language)}",
            color = Color(0xFF444444), fontSize = 11.sp,
        )
        Spacer(Modifier.height(20.dp))
    }

    // 模块选择
    if (showModuleDialog) {
        SingleChoiceDialog(
            title = L10n.text("set_choose_module", language),
            options = ModulePreset.entries.map { L10n.modulePresetLabel(it, language) },
            selected = modulePreset.ordinal,
            onSelect = { vm.setModulePreset(ModulePreset.entries[it]); showModuleDialog = false },
            onDismiss = { showModuleDialog = false },
        )
    }
    // 换行符
    if (showNewLineDialog) {
        SingleChoiceDialog(
            title = L10n.text("set_choose_newline", language),
            options = NewLineMode.entries.map { it.label },
            selected = newLine.ordinal,
            onSelect = { vm.setNewLineMode(NewLineMode.entries[it]); showNewLineDialog = false },
            onDismiss = { showNewLineDialog = false },
        )
    }
    // 中文编码
    if (showEncodingDialog) {
        SingleChoiceDialog(
            title = L10n.text("set_choose_encoding", language),
            options = TextEncoding.entries.map { L10n.encodingLabel(it, language) },
            selected = encoding.ordinal,
            onSelect = { vm.setTextEncoding(TextEncoding.entries[it]); showEncodingDialog = false },
            onDismiss = { showEncodingDialog = false },
        )
    }
    // 重命名宏
    renamingMacro?.let { m ->
        var name by remember(m.id) { mutableStateOf(m.name) }
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { renamingMacro = null },
            title = { Text(L10n.text("set_rename_macro", language), color = Color.White) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.renameMacro(m.id, name); renamingMacro = null }) { Text(L10n.text("btn_ok", language), color = Color(0xFF3DDC84)) } },
            dismissButton = { TextButton(onClick = { renamingMacro = null }) { Text(L10n.text("btn_cancel", language), color = Color(0xFFAAAAAA)) } },
        )
    }

    if (showLanguageDialog) {
        val options = listOf("system" to L10n.text("set_follow_system", language), "zh" to "中文", "en" to "English")
        SingleChoiceDialog(
            title = L10n.text("set_language_title", language),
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
            title = { Text(L10n.text("set_loop_defaults", language), color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(value = interval, onValueChange = { interval = it }, label = { Text(L10n.text("debug_interval_ms", language)) }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = times, onValueChange = { times = it }, label = { Text(L10n.text("debug_times", language)) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setLoopConfig(interval.toLongOrNull() ?: 1000L, times.toIntOrNull() ?: 0)
                    showLoopDialog = false
                }) { Text(L10n.text("btn_ok", language), color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { showLoopDialog = false }) { Text(L10n.text("btn_cancel", language), color = Color(0xFFAAAAAA)) } },
        )
    }

    if (showMtuDialog) {
        var mtu by remember(showMtuDialog) { mutableStateOf(if (bleMtu == 0) "" else bleMtu.toString()) }
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showMtuDialog = false },
            title = { Text(L10n.text("set_mtu_title", language), color = Color.White) },
            text = {
                Column {
                    Text(L10n.text("set_mtu_range", language), color = Color(0xFF888888), fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = mtu, onValueChange = { mtu = it }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setBleMtu(mtu.toIntOrNull() ?: 0)
                    showMtuDialog = false
                }) { Text(L10n.text("btn_ok", language), color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { showMtuDialog = false }) { Text(L10n.text("btn_cancel", language), color = Color(0xFFAAAAAA)) } },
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
            title = { Text(L10n.text("set_uuid_title", language), color = Color.White) },
            text = {
                Column {
                    ToggleRow(L10n.text("set_uuid_enable", language), enabled) { enabled = it }
                    OutlinedTextField(value = svc, onValueChange = { svc = it }, label = { Text(L10n.text("set_service_uuid", language)) }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = wr, onValueChange = { wr = it }, label = { Text(L10n.text("set_uuid_write", language)) }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = nt, onValueChange = { nt = it }, label = { Text(L10n.text("set_uuid_notify", language)) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (enabled && (!isValidUuid(svc) || !isValidUuid(wr))) {
                        Toast.makeText(context, L10n.text("set_uuid_invalid", language), Toast.LENGTH_SHORT).show()
                    } else {
                        vm.setCustomUuid(enabled, svc, wr, nt)
                        showUuidDialog = false
                    }
                }) { Text(L10n.text("btn_ok", language), color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { showUuidDialog = false }) { Text(L10n.text("btn_cancel", language), color = Color(0xFFAAAAAA)) } },
        )
    }

    editingMacro?.let { m ->
        var drafts by remember(m.id) { mutableStateOf(m.steps.map { it.delayMs.toString() to it.data }) }
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { editingMacro = null },
            title = { Text(L10n.text("set_edit_macro", language) + m.name, color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    drafts.forEachIndexed { index, step ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = step.first,
                                onValueChange = { v -> drafts = drafts.toMutableList().also { it[index] = v to step.second } },
                                label = { Text(L10n.text("set_delay_ms", language)) },
                                modifier = Modifier.weight(0.35f),
                                singleLine = true,
                            )
                            Spacer(Modifier.width(6.dp))
                            OutlinedTextField(
                                value = step.second,
                                onValueChange = { v -> drafts = drafts.toMutableList().also { it[index] = step.first to v } },
                                label = { Text(L10n.text("set_cmd", language)) },
                                modifier = Modifier.weight(0.65f),
                                singleLine = true,
                            )
                        }
                    }
                    TextButton(onClick = { drafts = drafts + ("0" to "") }) { Text(L10n.text("set_add_step", language), color = Color(0xFF3DDC84)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveMacro(m.copy(steps = drafts.map { MacroStep(it.first.toLongOrNull() ?: 0L, it.second) }))
                    editingMacro = null
                }) { Text(L10n.text("btn_save", language), color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { editingMacro = null }) { Text(L10n.text("btn_cancel", language), color = Color(0xFFAAAAAA)) } },
        )
    }
    // 更新提示
    updateInfo?.let { info ->
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { updateInfo = null },
            title = { Text(L10n.text("set_new_version", language), color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("${L10n.text("set_new_version", language)} ${info.version} · ${info.date}", color = Color(0xFF888888), fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    if (info.name.isNotBlank()) {
                        Text(info.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                    }
                    if (info.body.isNotBlank()) {
                        Text(info.body, color = Color(0xFFDDDDDD), fontSize = 13.sp)
                    }
                    if (info.apkUrl == null) {
                        Spacer(Modifier.height(8.dp))
                        Text(L10n.text("set_no_apk", language), color = Color(0xFFFFC107), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                if (info.apkUrl != null) {
                    TextButton(onClick = { downloadUpdate(info); updateInfo = null }) { Text(L10n.text("set_download_install", language), color = Color(0xFF3DDC84)) }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { UpdateRepository.openRepo(context); updateInfo = null }) { Text(L10n.text("set_repo", language), color = Color(0xFFAAAAAA)) }
                    TextButton(onClick = { updateInfo = null }) { Text(L10n.text("btn_close", language), color = Color(0xFFAAAAAA)) }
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
    val lang by SettingsRepo.language.collectAsState()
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
        dismissButton = { TextButton(onClick = onDismiss) { Text(L10n.text("btn_close", lang), color = Color(0xFFAAAAAA)) } },
    )
}

/** 校验用户输入的 BLE UUID：支持 4 位十六进制（如 FFE0）或标准 128 位 UUID */
private fun isValidUuid(text: String): Boolean {
    val v = text.trim().removePrefix("0x").removePrefix("0X")
    if (v.isEmpty()) return false
    if (v.length == 4) return v.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    return runCatching { java.util.UUID.fromString(v) }.isSuccess
}
