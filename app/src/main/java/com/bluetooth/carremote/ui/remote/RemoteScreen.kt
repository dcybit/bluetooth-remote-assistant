package com.bluetooth.carremote.ui.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.bluetooth.carremote.data.AxisRole
import com.bluetooth.carremote.data.ButtonRole
import com.bluetooth.carremote.data.ControlComponent
import com.bluetooth.carremote.data.ControlKind
import com.bluetooth.carremote.data.GamepadAxis
import com.bluetooth.carremote.data.GamepadAxisBinding
import com.bluetooth.carremote.data.GamepadButton
import com.bluetooth.carremote.data.GamepadButtonBinding
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.MacroRepo
import com.bluetooth.carremote.data.ProfileRepo
import com.bluetooth.carremote.data.RemoteProfile
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.gamepad.GamepadManager
import com.bluetooth.carremote.ui.AppUiState
import com.bluetooth.carremote.ui.common.ConnectionBadge
import com.bluetooth.carremote.ui.common.DarkButton
import com.bluetooth.carremote.viewmodel.RemoteViewModel
import kotlinx.coroutines.delay

private enum class RemotePage { LIST, CONTROL, EDITOR }

private val ACCENT = Color(0xFF3DDC84)
private val CARD_BG = Color(0xFF161616)
private val CARD_BG2 = Color(0xFF1E1E1E)

/** 组件显示名称上限：总有效字符 16，按奇偶均分两行显示，每行最多 8 字符 */
private const val MAX_LABEL_LENGTH = 16

@Composable
fun RemoteScreen(nav: NavController) {
    val vm: RemoteViewModel = viewModel()
    val state by vm.state.collectAsState()
    val connectedName by vm.connectedName.collectAsState()
    val profiles by ProfileRepo.profiles.collectAsState()
    val macros by MacroRepo.macros.collectAsState()
    val recording by vm.recording.collectAsState()
    val recordCount by vm.recordCount.collectAsState()
    val toast by vm.toast.collectAsState()
    val language by SettingsRepo.language.collectAsState()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var page by remember { mutableStateOf(RemotePage.LIST) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<RemoteProfile?>(null) }

    var showMacroDialog by remember { mutableStateOf(false) }
    var macroName by remember { mutableStateOf("") }
    var macroAddTarget by remember { mutableStateOf<RemoteProfile?>(null) }
    var menuTarget by remember { mutableStateOf<RemoteProfile?>(null) }
    var renameTarget by remember { mutableStateOf<RemoteProfile?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importDraft by remember { mutableStateOf("") }
    var manageMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    val active = profiles.firstOrNull { it.id == activeId }

    fun applyImmersive(landscape: Boolean) {
        activity?.requestedOrientation = if (landscape)
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // 统一沉浸式：隐藏底部导航栏 + 系统栏
        AppUiState.immersive = true
        setSystemBars(activity, hidden = true)
    }

    fun exitAll() {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        AppUiState.immersive = false
        setSystemBars(activity, hidden = false)
    }

    val openSettings = {
        exitAll()
        nav.navigate("settings")
    }

    LaunchedEffect(page, active?.landscape, editing?.landscape) {
        when (page) {
            RemotePage.LIST -> exitAll()
            RemotePage.CONTROL -> applyImmersive(active?.landscape == true)
            RemotePage.EDITOR -> applyImmersive(editing?.landscape == true)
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
                        name = if (landscape) L10n.text("remote_custom_h", language) else L10n.text("remote_custom_v", language),
                        landscape = landscape,
                    )
                    ProfileRepo.save(p)
                    editing = p
                    page = RemotePage.EDITOR
                },
                onEdit = { p -> editing = p; page = RemotePage.EDITOR },
                onLongPress = { p -> menuTarget = p },
                onOpenSettings = openSettings,
                onExport = {
                    val ids = selectedIds.takeIf { it.isNotEmpty() }
                    val count = ids?.size ?: profiles.size
                    clipboard.setText(AnnotatedString(ProfileRepo.exportJson(ids)))
                    Toast.makeText(context, String.format(L10n.text("remote_exported", language), count), Toast.LENGTH_SHORT).show()
                },
                onImport = {
                    importDraft = clipboard.getText()?.toString().orEmpty()
                    showImportDialog = true
                },
                manageMode = manageMode,
                selectedIds = selectedIds,
                onToggleManage = {
                    manageMode = !manageMode
                    selectedIds = emptySet()
                },
                onToggleSelect = { id ->
                    selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                },
                onSelectAll = {
                    selectedIds = if (selectedIds.size == profiles.size) emptySet() else profiles.map { it.id }.toSet()
                },
                onDeleteSelected = { showDeleteConfirm = true },
            )

            RemotePage.CONTROL -> {
                if (active != null) {
                    ControlPage(
                        profile = active,
                        state = state,
                        connectedName = connectedName,
                        macros = macros,
                        recording = recording,
                        recordCount = recordCount,
                        toast = toast,
                        onSend = { vm.sendCommand(it) },
                        onRunMacro = { vm.runMacro(it) },
                        onExit = { page = RemotePage.LIST; activeId = null },
                        onEdit = { editing = active; page = RemotePage.EDITOR },
                        onRecordToggle = {
                            if (recording) {
                                // 录制结束 —— 让用户选一个 profile 把宏加进去
                                macroAddTarget = active
                                showMacroDialog = true
                            } else vm.startRecording()
                        },
                        onCancelRecord = { vm.cancelRecording() },
                        onOpenSettings = openSettings,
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
                        macros = macros,
                        onChange = { editing = it },
                        onExit = {
                            page = if (activeId == current.id) RemotePage.CONTROL else RemotePage.LIST
                        },
                        onSave = {
                            ProfileRepo.save(current)
                            page = if (activeId == current.id) RemotePage.CONTROL else RemotePage.LIST
                        },
                        onRename = {
                            renameText = current.name
                            renameTarget = current
                        },
                        onOpenSettings = openSettings,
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
            onDismissRequest = { showMacroDialog = false; macroAddTarget = null },
            title = { Text(L10n.text("remote_save_macro", language), color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = macroName,
                        onValueChange = { macroName = it },
                        label = { Text(L10n.text("remote_macro_name", language)) },
                        singleLine = true,
                    )
                    Text(L10n.text("remote_macro_hint", language), color = Color(0xFF888888), fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = macroName.trim().ifEmpty { "宏 ${System.currentTimeMillis() % 10000}" }
                    val saved = vm.stopRecording(name)
                    // 自动把宏按钮加到目标 profile（仅在确实录制到步骤、成功创建宏时）
                    val target = macroAddTarget
                    if (saved != null && target != null) {
                        val newBtn = ControlComponent(
                            id = ProfileRepo.newIdForComponent(),
                            kind = ControlKind.MACRO,
                            label = name,
                            x = 0.5f, y = 0.8f, size = 100,
                            macroId = saved.id,
                        )
                        ProfileRepo.save(target.copy(components = target.components + newBtn))
                    }
                    showMacroDialog = false
                    macroName = ""
                    macroAddTarget = null
                }) { Text(L10n.text("remote_save", language), color = ACCENT) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        vm.cancelRecording()
                        showMacroDialog = false
                        macroName = ""
                        macroAddTarget = null
                    }) { Text(L10n.text("remote_not_save", language), color = Color(0xFFFF6E6E)) }
                    TextButton(onClick = {
                        vm.cancelRecording()
                        showMacroDialog = false
                        macroName = ""
                        macroAddTarget = null
                    }) {
                        Text(L10n.text("btn_cancel", language), color = Color(0xFF888888))
                    }
                }
            },
        )
    }

    menuTarget?.let { p ->
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { menuTarget = null },
            title = { Text(p.name, color = Color.White) },
            text = { Text(L10n.text("remote_choose_op", language), color = Color(0xFFAAAAAA), fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { menuTarget = null; editing = p; page = RemotePage.EDITOR }) {
                    Text(L10n.text("btn_edit", language), color = ACCENT)
                }
            },
            dismissButton = {
                Row {
                    if (!p.builtin) {
                        TextButton(onClick = { ProfileRepo.delete(p.id); menuTarget = null }) {
                            Text(L10n.text("btn_delete", language), color = Color(0xFFE57373))
                        }
                    }
                    TextButton(onClick = {
                        renameText = p.name
                        renameTarget = p
                        menuTarget = null
                    }) { Text(L10n.text("btn_rename", language), color = Color(0xFFCCCCCC)) }
                }
            },
        )
    }

    renameTarget?.let { p ->
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { renameTarget = null },
            title = { Text(L10n.text("remote_rename_cfg", language), color = Color.White) },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameText.trim().ifEmpty { p.name }
                    ProfileRepo.save(p.copy(name = name))
                    if (editing?.id == p.id) editing = p.copy(name = name)
                    renameTarget = null
                }) { Text(L10n.text("btn_ok", language), color = ACCENT) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(L10n.text("btn_cancel", language), color = Color(0xFF888888)) } },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showImportDialog = false },
            title = { Text(L10n.text("remote_import_title", language), color = Color.White) },
            text = {
                Column {
                    val previewCount = ProfileRepo.countImport(importDraft)
                    Text(
                        if (previewCount > 0) L10n.text("remote_import_preview", language) + " $previewCount" + L10n.text("remote_import_preview2", language)
                        else L10n.text("remote_import_empty", language),
                        color = if (previewCount > 0) ACCENT else Color(0xFF888888),
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = importDraft, onValueChange = { importDraft = it }, minLines = 5, maxLines = 10)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val count = runCatching { ProfileRepo.importJson(importDraft) }.getOrDefault(0)
                    Toast.makeText(context, if (count > 0) String.format(L10n.text("remote_imported_toast", language), count) else L10n.text("remote_import_fail", language), Toast.LENGTH_SHORT).show()
                    showImportDialog = false
                }) { Text(L10n.text("btn_import", language), color = ACCENT) }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text(L10n.text("btn_cancel", language), color = Color(0xFF888888)) } },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(L10n.text("remote_delete_cfg", language), color = Color.White) },
            text = { Text(L10n.text("remote_delete_confirm", language) + " ${selectedIds.size} " + L10n.text("remote_delete_confirm2", language), color = Color(0xFFCCCCCC)) },
            confirmButton = {
                TextButton(onClick = {
                    ProfileRepo.deleteMany(selectedIds)
                    if (activeId in selectedIds) activeId = null
                    if (editing?.id in selectedIds) editing = null
                    Toast.makeText(context, String.format(L10n.text("remote_deleted_toast", language), selectedIds.size), Toast.LENGTH_SHORT).show()
                    manageMode = false
                    selectedIds = emptySet()
                    showDeleteConfirm = false
                }) { Text(L10n.text("btn_delete", language), color = Color(0xFFFF6E6E)) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(L10n.text("btn_cancel", language), color = Color(0xFF888888)) } },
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
    onOpenSettings: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    manageMode: Boolean,
    selectedIds: Set<String>,
    onToggleManage: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
) {
    val language by SettingsRepo.language.collectAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(L10n.text("title_remote", language), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            ConnectionBadge(state, connectedName)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onToggleManage) {
                Text(if (manageMode) L10n.text("btn_done", language) else L10n.text("btn_manage", language), color = if (manageMode) ACCENT else Color(0xFFAAAAAA))
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "设置", tint = Color(0xFFCCCCCC))
            }
        }
        if (manageMode) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CARD_BG2),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onSelectAll) {
                            Text(
                                if (selectedIds.size == profiles.size) "取消全选" else "全选",
                                color = ACCENT,
                                fontSize = 13.sp,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text("已选 ${selectedIds.size} 套", color = Color(0xFF888888), fontSize = 12.sp)
                        Spacer(Modifier.width(4.dp))
                        TextButton(onClick = onDeleteSelected, enabled = selectedIds.isNotEmpty()) {
                            Text("删除", color = if (selectedIds.isEmpty()) Color(0xFF555555) else Color(0xFFFF6E6E))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF2C2C2C)))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onExport) {
                            Text(L10n.text("remote_export", language), color = ACCENT, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (selectedIds.isEmpty()) L10n.text("remote_export_all", language) else "${L10n.text("remote_export", language)} ${selectedIds.size} ${L10n.text("unit_profiles", language)}",
                            color = Color(0xFF777777),
                            fontSize = 11.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onImport) {
                            Text(L10n.text("remote_import", language), color = ACCENT, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { ModeTitle(L10n.text("remote_vertical", language), L10n.text("remote_vertical_desc", language)) }
            items(profiles.filter { !it.landscape }, key = { it.id }) { p ->
                ProfileRow(p, onOpen, onEdit, onLongPress, manageMode, selectedIds.contains(p.id), onToggleSelect)
            }
            item { AddRow(L10n.text("remote_new_v", language), L10n.text("remote_new_v_desc", language)) { onCustom(false) } }

            item { Spacer(Modifier.height(10.dp)); ModeTitle(L10n.text("remote_landscape", language), L10n.text("remote_landscape_desc", language)) }
            items(profiles.filter { it.landscape }, key = { it.id }) { p ->
                ProfileRow(p, onOpen, onEdit, onLongPress, manageMode, selectedIds.contains(p.id), onToggleSelect)
            }
            item { AddRow(L10n.text("remote_new_h", language), L10n.text("remote_new_h_desc", language)) { onCustom(true) } }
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

@Composable
private fun ProfileRow(
    p: RemoteProfile,
    onOpen: (RemoteProfile) -> Unit,
    onEdit: (RemoteProfile) -> Unit,
    onLongPress: (RemoteProfile) -> Unit,
    manageMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: (String) -> Unit = {},
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CARD_BG2),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                Modifier.clickable {
                    if (manageMode) onToggleSelect(p.id) else onOpen(p)
                },
            ),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SportsEsports, null, tint = ACCENT, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    "${p.components.size} 个组件",
                    color = Color(0xFF777777), fontSize = 11.sp,
                )
            }
            if (manageMode) {
                Checkbox(checked = selected, onCheckedChange = null)
            } else {
                IconButton(onClick = { onEdit(p) }) {
                    Icon(Icons.Filled.Edit, "编辑", tint = Color(0xFF888888), modifier = Modifier.size(18.dp))
                }
                Text("›", color = Color(0xFF555555), fontSize = 20.sp)
            }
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
    macros: List<com.bluetooth.carremote.data.Macro>,
    recording: Boolean,
    recordCount: Int,
    toast: String?,
    onSend: (String) -> Unit,
    onRunMacro: (String) -> Unit,
    onExit: () -> Unit,
    onEdit: () -> Unit,
    onRecordToggle: () -> Unit,
    onCancelRecord: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    // 进入控制页时挂载手柄映射，退出时卸载；退出同时取消进行中的宏录制，
    // 避免录制状态跨页面残留，导致后续操作被误记入宏
    DisposableEffect(profile.id) {
        GamepadManager.attach(profile, onSend, onRunMacro)
        onDispose {
            GamepadManager.detach()
            onCancelRecord()
        }
    }

    // 手柄连接时拦截返回键：手柄 B 键常被系统映射为返回，避免误触退出控制页；
    // 退出请使用左上角返回按钮。
    val gamepadConnected by GamepadManager.connected.collectAsState()
    BackHandler(enabled = gamepadConnected) { }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onExit) {
                Icon(Icons.Filled.ArrowBack, "退出", tint = Color(0xFFCCCCCC))
            }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    profile.name,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                ConnectionBadge(state, connectedName)
            }
            if (recording) {
                Icon(Icons.Filled.FiberManualRecord, null, tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                Text(" $recordCount 步 ", color = Color(0xFFFFAB91), fontSize = 12.sp)
            }
            DarkButton(if (recording) "停止录制" else "宏录制", onClick = onRecordToggle, compact = true)
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Edit, "编辑布局", tint = Color(0xFF888888), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Settings, contentDescription = "设置", tint = Color(0xFFCCCCCC))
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
                onRunMacro = onRunMacro,
            )
        }
    }
}

/* ---------------- 自定义编辑页 ---------------- */

@Composable
private fun EditorPage(
    profile: RemoteProfile,
    macros: List<com.bluetooth.carremote.data.Macro>,
    onChange: (RemoteProfile) -> Unit,
    onExit: () -> Unit,
    onSave: () -> Unit,
    onRename: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var drawer by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var configTarget by remember { mutableStateOf<ControlComponent?>(null) }
    var pendingPos by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var showKindPicker by remember { mutableStateOf(false) }
    val language by SettingsRepo.language.collectAsState()

    fun addComponent(kind: ControlKind, x: Float, y: Float) {
        val c = ControlComponent(
            id = ProfileRepo.newIdForComponent(),
            kind = kind,
            label = L10n.controlKindLabel(kind, language),
            cmd = when (kind) {
                ControlKind.BUTTON -> "F"
                ControlKind.TOGGLE -> "ON"
                ControlKind.JOYSTICK -> "J,{x},{y}"
                ControlKind.SLIDER_H, ControlKind.SLIDER_V -> "V,{v}"
                ControlKind.SPRING_H, ControlKind.SPRING_V -> "S,{v}"
                ControlKind.MACRO -> ""
            },
            x = x, y = y,
            size = if (kind == ControlKind.JOYSTICK) 140 else if (kind == ControlKind.MACRO) 100 else 84,
        )
        onChange(profile.copy(components = profile.components + c))
        selectedId = c.id
        // 如果加的是宏按钮，弹出配置对话框让用户绑定宏
        if (kind == ControlKind.MACRO) {
            configTarget = c
        }
    }

    fun moveComponent(id: String, x: Float, y: Float) {
        val updated = profile.components.map {
            if (it.id == id) it.copy(x = x, y = y) else it
        }
        onChange(profile.copy(components = updated))
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onExit) { Icon(Icons.Filled.ArrowBack, "退出", tint = Color(0xFFCCCCCC)) }
            Column(Modifier.weight(1f)) {
                Text(
                    profile.name + " · 自定义",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onRename() },
                )
                Text(L10n.text("remote_editor_hint", language), color = Color(0xFF666666), fontSize = 11.sp)
            }
            // 组件菜单放进工具栏，避免悬浮按钮遮挡画布左上角、拦截该区域组件的拖动
            IconButton(onClick = { drawer = !drawer }) {
                Icon(Icons.Filled.Menu, "组件菜单", tint = Color(0xFFAAAAAA))
            }
            DarkButton(L10n.text("btn_save", language), onClick = onSave)
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "设置", tint = Color(0xFFCCCCCC))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ControlCanvas(
                components = profile.components,
                editable = true,
                onSend = {},
                selectedId = selectedId,
                onTapComponent = { c -> configTarget = c; selectedId = c.id },
                onTapBlank = { x, y ->
                    pendingPos = x to y
                    showKindPicker = true
                },
                onMoveComponent = { id, x, y -> moveComponent(id, x, y) },
            )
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
                            Text(L10n.text("remote_components_drawer", language), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { drawer = false }) { Text(L10n.text("btn_collapse", language), color = ACCENT) }
                        }
                        HorizontalDivider(color = Color(0xFF262626))
                        Spacer(Modifier.height(6.dp))
                        Text(L10n.text("remote_add_component", language), color = Color(0xFF888888), fontSize = 11.sp)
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
                                Text(L10n.controlKindLabel(k, language), color = Color(0xFFDDDDDD), fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = Color(0xFF262626))
                        Spacer(Modifier.height(6.dp))
                        Text(L10n.text("remote_existing", language) + " (${profile.components.size})", color = Color(0xFF888888), fontSize = 11.sp)
                        profile.components.forEach { c ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { configTarget = c; selectedId = c.id; drawer = false }
                                    .padding(vertical = 6.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    c.label.ifEmpty { L10n.controlKindLabel(c.kind, language) },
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
            title = { Text(L10n.text("remote_add_component_title", language), color = Color.White) },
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
                            Text(L10n.controlKindLabel(k, language), color = Color(0xFFDDDDDD), fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKindPicker = false }) { Text(L10n.text("btn_cancel", language), color = Color(0xFF888888)) }
            },
        )
    }

    configTarget?.let { c ->
        ComponentConfigDialog(
            c = c,
            macros = macros,
            onDismiss = { configTarget = null },
            onSave = { updated ->
                // 位置以当前 profile 为准：配置框里的快照可能落后于拖动后的最新坐标，
                // 直接整体替换会把组件弹回拖动前的位置
                onChange(profile.copy(components = profile.components.map {
                    if (it.id == updated.id) {
                        updated.copy(x = it.x, y = it.y, label = updated.label.take(MAX_LABEL_LENGTH))
                    } else it
                }))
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
    macros: List<com.bluetooth.carremote.data.Macro>,
    onDismiss: () -> Unit,
    onSave: (ControlComponent) -> Unit,
    onDelete: () -> Unit,
) {
    var label by remember { mutableStateOf(c.label) }
    var cmd by remember { mutableStateOf(c.cmd) }
    var cmdLong by remember { mutableStateOf(c.cmdLong) }
    var size by remember { mutableStateOf(c.size.toFloat()) }
    var macroId by remember { mutableStateOf(c.macroId) }
    var deadzone by remember { mutableStateOf(c.deadzone.toFloat()) }
    var rateMs by remember { mutableStateOf(c.rateMs.toFloat()) }
    var fixed by remember { mutableStateOf(c.fixed) }
    var gamepadButtons by remember { mutableStateOf(c.gamepadButtons) }
    var gamepadAxes by remember { mutableStateOf(c.gamepadAxes) }
    val language by SettingsRepo.language.collectAsState()

    AlertDialog(
        containerColor = Color(0xFF1C1C1C),
        onDismissRequest = onDismiss,
        title = { Text(String.format(L10n.text("cfg_config", language), L10n.controlKindLabel(c.kind, language)), color = Color.White) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {

                // ── 组件规格说明 ──
                ComponentSpecCard(c.kind)

                OutlinedTextField(value = label, onValueChange = { label = it.take(MAX_LABEL_LENGTH) },
                    label = { Text(L10n.text("cmp_label", language), color = Color(0xFFAAAAAA)) },
                    supportingText = { Text(String.format(L10n.text("cfg_label_hint", language), label.length, MAX_LABEL_LENGTH), color = Color(0xFF777777), fontSize = 11.sp) },
                    singleLine = true)

                if (c.kind == ControlKind.MACRO) {
                    // 宏组件
                    Text(L10n.text("cmp_bind_macro", language), color = Color(0xFFAAAAAA), fontSize = 12.sp)
                    if (macros.isEmpty()) {
                        Text(L10n.text("cmp_no_macro", language), color = Color(0xFF666666), fontSize = 12.sp)
                    } else {
                        macros.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                    .clickable { macroId = m.id }.padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val selected = macroId == m.id
                                Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp))
                                    .background(if (selected) ACCENT else Color(0xFF444444)))
                                Spacer(Modifier.width(10.dp))
                                Text(m.name, color = if (selected) Color.White else Color(0xFFCCCCCC),
                                    fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Text("${m.steps.size}${L10n.text("remote_steps", language)}", color = Color(0xFF777777), fontSize = 11.sp)
                            }
                        }
                        if (macroId != null) Row(Modifier.fillMaxWidth()) {
                            TextButton(onClick = { macroId = null }) {
                                Text(L10n.text("cmp_unbind", language), color = Color(0xFFE57373))
                            }
                        }
                    }
                } else {
                    // 指令输入
                    OutlinedTextField(
                        value = cmd, onValueChange = { cmd = it }, singleLine = true,
                        label = { Text(L10n.text("cmp_cmd_template", language), color = Color(0xFFAAAAAA)) },
                        supportingText = { Text(cmdHintFor(c.kind, language), color = Color(0xFF777777), fontSize = 11.sp) },
                    )
                    if (c.kind == ControlKind.BUTTON || c.kind == ControlKind.TOGGLE) {
                        OutlinedTextField(
                            value = cmdLong, onValueChange = { cmdLong = it }, singleLine = true,
                            label = { Text(if (c.kind == ControlKind.BUTTON) L10n.text("cmp_long_cmd", language) else L10n.text("cmp_toggle_off_cmd", language), color = Color(0xFFAAAAAA)) },
                        )
                    }
                }

                // ── 手柄输入配置 ──
                GamepadBindingSection(
                    kind = c.kind,
                    buttons = gamepadButtons,
                    axes = gamepadAxes,
                    onChangeButtons = { gamepadButtons = it },
                    onChangeAxes = { gamepadAxes = it },
                )

                // 摇杆死区 + 固定模式（仅 360° 摇杆）
                if (c.kind == ControlKind.JOYSTICK) {
                    Text(String.format(L10n.text("cfg_deadzone", language), deadzone.toInt()),
                        color = Color(0xFFAAAAAA), fontSize = 12.sp)
                    androidx.compose.material3.Slider(value = deadzone,
                        onValueChange = { deadzone = it }, valueRange = 0f..40f, steps = 8)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Switch(
                            checked = fixed,
                            onCheckedChange = { fixed = it },
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(L10n.text("cfg_fixed", language), color = Color.White, fontSize = 13.sp)
                            Text(
                                if (fixed) L10n.text("cfg_fixed_on", language)
                                else L10n.text("cfg_fixed_off", language),
                                color = Color(0xFF777777), fontSize = 11.sp
                            )
                        }
                    }
                }

                // 节流间隔（摇杆/拖动条/回中摇杆的连续发送；按钮长按的重复发送间隔）
                if (c.kind == ControlKind.BUTTON ||
                    c.kind == ControlKind.JOYSTICK ||
                    c.kind == ControlKind.SLIDER_H || c.kind == ControlKind.SLIDER_V ||
                    c.kind == ControlKind.SPRING_H || c.kind == ControlKind.SPRING_V) {
                    Text(String.format(L10n.text("cfg_rate", language), rateMs.toInt()),
                        color = Color(0xFFAAAAAA), fontSize = 12.sp)
                    androidx.compose.material3.Slider(value = rateMs,
                        onValueChange = { rateMs = it }, valueRange = 20f..300f, steps = 13)
                }

                Text(String.format(L10n.text("cfg_size", language), size.toInt()), color = Color(0xFFAAAAAA), fontSize = 12.sp)
                androidx.compose.material3.Slider(value = size,
                    onValueChange = { size = it }, valueRange = 48f..260f)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    c.copy(
                        label = label, cmd = cmd, cmdLong = cmdLong,
                        size = size.toInt(), macroId = macroId,
                        deadzone = deadzone.toInt().coerceIn(0, 60),
                        rateMs = rateMs.toLong().coerceIn(10L, 1000L),
                        fixed = fixed,
                        gamepadButtons = gamepadButtons,
                        gamepadAxes = gamepadAxes,
                    )
                )
            }) { Text(L10n.text("btn_save", language), color = ACCENT) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text(L10n.text("btn_delete", language), color = Color(0xFFE57373)) }
                TextButton(onClick = onDismiss) { Text(L10n.text("btn_cancel", language), color = Color(0xFF888888)) }
            }
        },
    )
}

/** 不同组件类型支持的手柄按键绑定角色 */
private fun buttonRolesFor(kind: ControlKind): List<ButtonRole> = when (kind) {
    ControlKind.BUTTON -> listOf(ButtonRole.TRIGGER)
    ControlKind.TOGGLE -> listOf(ButtonRole.TOGGLE, ButtonRole.ON, ButtonRole.OFF)
    ControlKind.MACRO -> listOf(ButtonRole.MACRO)
    // 回中摇杆正向/反向：可绑定手柄所有非线性按键，按下触发对应最大值
    ControlKind.SPRING_H, ControlKind.SPRING_V -> listOf(ButtonRole.POSITIVE, ButtonRole.NEGATIVE)
    else -> emptyList()
}

/** 不同组件类型支持的手柄轴绑定角色 */
private fun axisRolesFor(kind: ControlKind): List<AxisRole> = when (kind) {
    ControlKind.JOYSTICK -> listOf(AxisRole.X, AxisRole.Y)
    // 拖动条不支持手柄绑定（需求：拖动条不能配置手柄相关输入）
    ControlKind.SLIDER_H, ControlKind.SLIDER_V -> emptyList()
    // 回中摇杆：正向/反向（双扳机合成）+ 摇杆单轴（横向读 X、竖向读 Y）
    ControlKind.SPRING_H, ControlKind.SPRING_V -> listOf(AxisRole.POSITIVE, AxisRole.NEGATIVE, AxisRole.STICK)
    // 非线性按键组件可绑定扳机轴（按下=点击/长按），但不得绑定摇杆轴
    ControlKind.BUTTON, ControlKind.TOGGLE, ControlKind.MACRO -> listOf(AxisRole.TRIGGER)
    else -> emptyList()
}

/** 轴绑定选择弹窗中可选的轴：按组件类型与角色过滤 */
private fun axisChoicesFor(kind: ControlKind, role: AxisRole): List<GamepadAxis> = when {
    // 回中摇杆绑定摇杆轴：横向读 X、竖向读 Y
    role == AxisRole.STICK -> when (kind) {
        ControlKind.SPRING_H -> listOf(GamepadAxis.LEFT_X, GamepadAxis.RIGHT_X)
        ControlKind.SPRING_V -> listOf(GamepadAxis.LEFT_Y, GamepadAxis.RIGHT_Y)
        else -> emptyList()
    }
    // 摇杆组件的 X/Y 轴
    role == AxisRole.X || role == AxisRole.Y ->
        listOf(GamepadAxis.LEFT_X, GamepadAxis.LEFT_Y, GamepadAxis.RIGHT_X, GamepadAxis.RIGHT_Y)
    // 按钮类/回中摇杆的正向反向均绑定扳机轴
    role == AxisRole.TRIGGER || role == AxisRole.POSITIVE || role == AxisRole.NEGATIVE ->
        listOf(GamepadAxis.L_TRIGGER, GamepadAxis.R_TRIGGER)
    else -> emptyList()
}

/** 手柄输入配置区块：展示绑定、提供「弹出选择栏」式绑定入口 */
@Composable
private fun GamepadBindingSection(
    kind: ControlKind,
    buttons: List<GamepadButtonBinding>,
    axes: List<GamepadAxisBinding>,
    onChangeButtons: (List<GamepadButtonBinding>) -> Unit,
    onChangeAxes: (List<GamepadAxisBinding>) -> Unit,
) {
    val language by SettingsRepo.language.collectAsState()
    val connected by GamepadManager.connected.collectAsState()
    val deviceName by GamepadManager.deviceName.collectAsState()
    val context = LocalContext.current
    var pendingButtonRole by remember { mutableStateOf<ButtonRole?>(null) }
    var pendingAxisRole by remember { mutableStateOf<AxisRole?>(null) }

    val buttonRoles = buttonRolesFor(kind)
    val axisRoles = axisRolesFor(kind)
    if (buttonRoles.isEmpty() && axisRoles.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = Color(0xFF262626))
        Text(L10n.text("gp_title", language), color = Color(0xFFAAAAAA), fontSize = 12.sp)
        if (!connected) {
            Text(L10n.text("gp_no_device", language), color = Color(0xFF666666), fontSize = 11.sp)
        } else {
            Text(String.format(L10n.text("gp_device", language), deviceName), color = Color(0xFF777777), fontSize = 11.sp)
        }

        buttons.forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${L10n.gamepadButtonLabel(b.button, language)} · ${L10n.buttonRoleLabel(b.role, language)}", color = Color(0xFFDDDDDD), fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { onChangeButtons(buttons - b) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Delete, "删除", tint = Color(0xFFE57373), modifier = Modifier.size(16.dp))
                }
            }
        }
        axes.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${L10n.gamepadAxisLabel(a.axis, language)} · ${L10n.axisRoleLabel(a.role, language)}", color = Color(0xFFDDDDDD), fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { onChangeAxes(axes - a) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Delete, "删除", tint = Color(0xFFE57373), modifier = Modifier.size(16.dp))
                }
            }
        }

        // 按键绑定：点击后弹出按键选择栏（更显眼）
        buttonRoles.forEach { role ->
            TextButton(onClick = {
                if (!connected) {
                    Toast.makeText(context, L10n.text("gp_no_device_toast", language), Toast.LENGTH_SHORT).show()
                } else {
                    pendingAxisRole = null
                    pendingButtonRole = role
                }
            }) { Text("+ ${L10n.text("gp_bind_button", language)} (${L10n.buttonRoleLabel(role, language)})", color = ACCENT, fontSize = 13.sp) }
        }

        // 轴绑定：点击后弹出轴选择栏
        axisRoles.forEach { role ->
            TextButton(onClick = {
                if (!connected) {
                    Toast.makeText(context, L10n.text("gp_no_device_toast", language), Toast.LENGTH_SHORT).show()
                } else {
                    pendingButtonRole = null
                    pendingAxisRole = role
                }
            }) { Text("+ ${L10n.text("gp_bind_axis", language)} (${L10n.axisRoleLabel(role, language)})", color = ACCENT, fontSize = 13.sp) }
        }
    }

    pendingButtonRole?.let { role ->
        GamepadButtonPickerDialog(
            role = role,
            onSelect = { btn ->
                onChangeButtons(buttons + GamepadButtonBinding(btn, role))
                pendingButtonRole = null
            },
            onDismiss = { pendingButtonRole = null },
        )
    }

    pendingAxisRole?.let { role ->
        GamepadAxisPickerDialog(
            kind = kind,
            role = role,
            onSelect = { axis ->
                onChangeAxes(axes + GamepadAxisBinding(axis, role))
                pendingAxisRole = null
            },
            onDismiss = { pendingAxisRole = null },
        )
    }
}

/** 按键选择弹窗：以网格展示所有手柄非线性按键 */
@Composable
private fun GamepadButtonPickerDialog(
    role: ButtonRole,
    onSelect: (GamepadButton) -> Unit,
    onDismiss: () -> Unit,
) {
    val language by SettingsRepo.language.collectAsState()
    AlertDialog(
        containerColor = Color(0xFF1C1C1C),
        onDismissRequest = onDismiss,
        title = {
            Text(
                "${L10n.text("gp_choose_button", language)} (${L10n.buttonRoleLabel(role, language)})",
                color = Color.White, fontSize = 16.sp,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                GamepadButton.entries.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { btn ->
                            TextButton(
                                onClick = { onSelect(btn) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            ) {
                                Text(
                                    L10n.gamepadButtonLabel(btn, language),
                                    color = ACCENT,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(L10n.text("btn_cancel", language), color = Color(0xFF888888)) }
        },
    )
}

/** 轴选择弹窗：仅列出该组件类型允许绑定的轴 */
@Composable
private fun GamepadAxisPickerDialog(
    kind: ControlKind,
    role: AxisRole,
    onSelect: (GamepadAxis) -> Unit,
    onDismiss: () -> Unit,
) {
    val language by SettingsRepo.language.collectAsState()
    val choices = axisChoicesFor(kind, role)
    AlertDialog(
        containerColor = Color(0xFF1C1C1C),
        onDismissRequest = onDismiss,
        title = {
            Text(
                "${L10n.text("gp_choose_axis", language)} (${L10n.axisRoleLabel(role, language)})",
                color = Color.White, fontSize = 16.sp,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                choices.forEach { axis ->
                    TextButton(onClick = { onSelect(axis) }, modifier = Modifier.fillMaxWidth()) {
                        Text(L10n.gamepadAxisLabel(axis, language), color = ACCENT, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(L10n.text("btn_cancel", language), color = Color(0xFF888888)) }
        },
    )
}

/** 每种组件的"操作 ↔ 发送信息"关系说明卡片 */
@Composable
private fun ComponentSpecCard(kind: ControlKind) {
    val language by SettingsRepo.language.collectAsState()
    val (title, body) = when (kind) {
        ControlKind.BUTTON -> L10n.text("spec_button_t", language) to L10n.text("spec_button_b", language)
        ControlKind.TOGGLE -> L10n.text("spec_toggle_t", language) to L10n.text("spec_toggle_b", language)
        ControlKind.JOYSTICK -> L10n.text("spec_joystick_t", language) to L10n.text("spec_joystick_b", language)
        ControlKind.SLIDER_H -> L10n.text("spec_sliderh_t", language) to L10n.text("spec_sliderh_b", language)
        ControlKind.SLIDER_V -> L10n.text("spec_sliderv_t", language) to L10n.text("spec_sliderv_b", language)
        ControlKind.SPRING_H -> L10n.text("spec_springh_t", language) to L10n.text("spec_springh_b", language)
        ControlKind.SPRING_V -> L10n.text("spec_springv_t", language) to L10n.text("spec_springv_b", language)
        ControlKind.MACRO -> L10n.text("spec_macro_t", language) to L10n.text("spec_macro_b", language)
    }

    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF222A26))
            .padding(10.dp),
    ) {
        Column {
            Text(title, color = ACCENT, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(body, color = Color(0xFFC5E0CC), fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

private fun cmdHintFor(kind: ControlKind, language: String): String = when (kind) {
    ControlKind.JOYSTICK -> L10n.text("hint_joystick", language)
    ControlKind.SLIDER_H, ControlKind.SLIDER_V -> L10n.text("hint_slider", language)
    ControlKind.SPRING_H, ControlKind.SPRING_V -> L10n.text("hint_spring", language)
    else -> L10n.text("hint_button", language)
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
