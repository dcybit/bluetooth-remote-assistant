package com.bluetooth.carremote.ui.debug

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.LogFileRepo
import com.bluetooth.carremote.data.NewLineMode
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.ui.common.ConnectionBadge
import com.bluetooth.carremote.viewmodel.DebugConsole
import com.bluetooth.carremote.viewmodel.DebugDir
import com.bluetooth.carremote.viewmodel.DebugEntry
import com.bluetooth.carremote.viewmodel.DebugStats
import com.bluetooth.carremote.viewmodel.LogFilter
import com.bluetooth.carremote.viewmodel.parseHexInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.zip.CRC32

/** 主色 */
private val Accent = Color(0xFF3DDC84)

/** 文件发送大小上限（5MB），避免误选大文件导致 OOM/ANR */
private const val MAX_FILE_BYTES = 5L * 1024 * 1024

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebugScreen(nav: NavController) {
    val entries by DebugConsole.entries.collectAsStateWithLifecycle()
    val stats by DebugConsole.stats.collectAsStateWithLifecycle()
    val filter by DebugConsole.filter.collectAsStateWithLifecycle()
    val autoScroll by DebugConsole.autoScroll.collectAsStateWithLifecycle()
    val showHex by DebugConsole.showHex.collectAsStateWithLifecycle()
    val input by DebugConsole.input.collectAsStateWithLifecycle()
    val hexSend by DebugConsole.hexSend.collectAsStateWithLifecycle()
    val newLine by DebugConsole.newLineMode.collectAsStateWithLifecycle()
    val quickCommands by DebugConsole.quickCommands.collectAsStateWithLifecycle()
    val repeatInterval by DebugConsole.repeatInterval.collectAsStateWithLifecycle()
    val history by DebugConsole.history.collectAsStateWithLifecycle()
    val state by DebugConsole.state.collectAsStateWithLifecycle()
    val connectedName by DebugConsole.connectedName.collectAsStateWithLifecycle()
    val keyword by DebugConsole.keyword.collectAsStateWithLifecycle()
    val language by SettingsRepo.language.collectAsStateWithLifecycle()

    val visible = remember(entries, filter, keyword, showHex) {
        val dir = filter.dir
        val kw = keyword.trim()
        entries.filter { entry ->
            (dir == null || entry.dir == dir) &&
                (kw.isEmpty() || entry.display(showHex).contains(kw, true) || entry.timeText.contains(kw))
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showQuickManager by remember { mutableStateOf(false) }
    var showLoopDialog by remember { mutableStateOf(false) }
    var showScriptDialog by remember { mutableStateOf(false) }
    var loopDraft by remember(showLoopDialog) { mutableStateOf(SettingsRepo.loopIntervalMs.value.toString()) }
    var timesDraft by remember(showLoopDialog) { mutableStateOf(SettingsRepo.loopTimes.value.toString()) }
    var scriptDraft by remember { mutableStateOf("") }
    var scriptInterval by remember { mutableStateOf("200") }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        // 文件读取放到 IO 线程，避免大文件造成主线程 ANR；并限制大小防止 OOM
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.size > MAX_FILE_BYTES) {
                        throw java.io.IOException("file too large")
                    }
                    bytes
                }
            }
                .onSuccess { bytes -> if (bytes != null) DebugConsole.sendRawBytes(bytes) }
                .onFailure { Toast.makeText(context, L10n.text("debug_file_read_fail", language) + (it.message ?: ""), Toast.LENGTH_LONG).show() }
        }
    }

    // 自动滚动：仅在“跟随”开启时贴底，避免查看历史时被新数据拽走。
    // keyword 也纳入 key：搜索词变化但结果条数不变时，闭包需引用最新 visible 列表
    LaunchedEffect(autoScroll, filter, keyword, visible.size) {
        if (!autoScroll || visible.isEmpty()) return@LaunchedEffect
        listState.scrollToItem(visible.lastIndex)
        // 键盘收起/展开会改变可视高度，此时也需要重新贴底
        snapshotFlow { listState.layoutInfo.viewportSize.height }.collect {
            if (visible.isNotEmpty()) listState.scrollToItem(visible.lastIndex)
        }
    }
    // 手指上滑时暂停跟随
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.lastScrolledBackward }
            .collect { (scrolling, backward) ->
                if (scrolling && backward) DebugConsole.pauseAutoScroll()
            }
    }
    fun copyText(text: String, tip: String = L10n.text("debug_copied", language)) {
        if (text.isEmpty()) {
            Toast.makeText(context, L10n.text("debug_no_content", language), Toast.LENGTH_SHORT).show()
            return
        }
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, tip, Toast.LENGTH_SHORT).show()
    }

    Column(
        Modifier
            .fillMaxSize()
            .consumeWindowInsets(WindowInsets.navigationBars)
            .imePadding(),
    ) {
        HeaderRow(
            state = state,
            name = connectedName,
            onOpenDevices = { nav.navigate("devices") },
            onOpenSettings = { nav.navigate("settings") },
            language = language,
        )

        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = keyword,
                onValueChange = { DebugConsole.setKeyword(it) },
                modifier = Modifier.weight(1f),
                placeholder = { Text(L10n.text("debug_search_logs", language), color = Color(0xFF555555), fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = Color(0xFF888888), modifier = Modifier.size(16.dp)) },
                singleLine = true,
            )
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = {
                val text = DebugConsole.snapshot()
                if (text.isEmpty()) {
                    Toast.makeText(context, L10n.text("debug_no_log_save", language), Toast.LENGTH_SHORT).show()
                } else {
                    // 磁盘写入放到 IO 线程，避免主线程卡顿
                    scope.launch {
                        val file = withContext(Dispatchers.IO) { LogFileRepo.save(context, text) }
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, L10n.text("debug_save_chooser", language)))
                        }
                    }
                }
            }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Save, "保存日志", tint = Color(0xFFCCCCCC), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { nav.navigate("wave") }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.ShowChart, "波形显示", tint = Color(0xFFCCCCCC), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { filePicker.launch("*/*") }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.AttachFile, "发送文件", tint = Color(0xFFCCCCCC), modifier = Modifier.size(18.dp))
            }
        }

        ConsoleCard(
            visible = visible,
            hasEntries = entries.isNotEmpty(),
            filter = filter,
            stats = stats,
            showHex = showHex,
            autoScroll = autoScroll,
            listState = listState,
            onFilter = { DebugConsole.setFilter(it) },
            onToggleHex = { DebugConsole.setHexDisplay(!showHex) },
            onToggleAutoScroll = {
                if (autoScroll) {
                    DebugConsole.pauseAutoScroll()
                } else {
                    DebugConsole.resumeAutoScroll()
                    if (visible.isNotEmpty()) scope.launch { listState.scrollToItem(visible.lastIndex) }
                }
            },
            onCopyAll = { copyText(DebugConsole.snapshot(), L10n.text("debug_all_copied", language)) },
            onShare = {
                val text = DebugConsole.snapshot()
                if (text.isEmpty()) {
                    Toast.makeText(context, L10n.text("debug_no_log_share", language), Toast.LENGTH_SHORT).show()
                } else {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, L10n.text("debug_share_subject", language))
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(send, L10n.text("debug_share_chooser", language)))
                }
            },
            onClear = { DebugConsole.clear() },
            onCopyEntry = { entry -> copyText(entry.display(showHex)) },
            onJumpLatest = {
                DebugConsole.resumeAutoScroll()
                if (visible.isNotEmpty()) scope.launch { listState.scrollToItem(visible.lastIndex) }
            },
            modifier = Modifier.weight(1f),
        )

        QuickBar(
            commands = quickCommands,
            onSend = { DebugConsole.sendQuick(it) },
            onManage = { showQuickManager = true },
            visible = !WindowInsets.isImeVisible,
        )

        InputDock(
            input = input,
            hexSend = hexSend,
            newLine = newLine,
            repeatInterval = repeatInterval,
            history = history,
            onInputChange = { DebugConsole.onInputChange(it) },
            onSend = { DebugConsole.send() },
            onHexSend = { DebugConsole.setHexSend(it) },
            onNewLine = { DebugConsole.setNewLine(it) },
            onRepeat = { DebugConsole.setRepeatInterval(it) },
            onCustomLoop = { showLoopDialog = true },
            onScript = { showScriptDialog = true },
            onCrc = {
                val bytes = if (hexSend) parseHexInput(input) else input.toByteArray(SettingsRepo.textEncoding.value.charset)
                if (bytes == null) {
                    Toast.makeText(context, L10n.text("debug_hex_invalid", language), Toast.LENGTH_SHORT).show()
                } else {
                    val crc = CRC32().apply { update(bytes) }.value
                    val base = input.replace(Regex("\\s*CRC32=[0-9A-Fa-f]{8}\\s*$"), "").trimEnd()
                    DebugConsole.onInputChange("$base  CRC32=%08X".format(crc))
                }
            },
            onUseHistory = { DebugConsole.recallCommand(it) },
        )
    }

    if (showQuickManager) {
        QuickCommandDialog(
            commands = quickCommands,
            onAdd = { DebugConsole.addQuickCommand(it) },
            onRemove = { DebugConsole.removeQuickCommand(it) },
            onReset = { DebugConsole.resetQuickCommands() },
            onDismiss = { showQuickManager = false },
        )
    }

    if (showLoopDialog) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showLoopDialog = false },
            title = { Text(L10n.text("debug_custom_loop_title", language), color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(value = loopDraft, onValueChange = { loopDraft = it }, label = { Text(L10n.text("debug_interval_ms", language)) }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = timesDraft, onValueChange = { timesDraft = it }, label = { Text(L10n.text("debug_times", language)) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // 与 SettingsRepo 保持一致的范围约束，避免出现“持久化 50ms 但实际按 10ms 循环”的不一致
                    val interval = (loopDraft.toLongOrNull() ?: 1000L).coerceIn(50L, 3_600_000L)
                    val times = (timesDraft.toIntOrNull() ?: 0).coerceAtLeast(0)
                    SettingsRepo.setLoopConfig(interval, times)
                    DebugConsole.setRepeatInterval(interval, times)
                    showLoopDialog = false
                }) { Text(L10n.text("btn_start", language), color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { showLoopDialog = false }) { Text(L10n.text("btn_cancel", language), color = Color(0xFFAAAAAA)) } },
        )
    }

    if (showScriptDialog) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1C),
            onDismissRequest = { showScriptDialog = false },
            title = { Text(L10n.text("debug_script_title", language), color = Color.White) },
            text = {
                Column {
                    Text(L10n.text("debug_script_hint", language), color = Color(0xFF888888), fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = scriptDraft, onValueChange = { scriptDraft = it }, minLines = 4, maxLines = 8)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = scriptInterval, onValueChange = { scriptInterval = it }, label = { Text(L10n.text("debug_script_interval", language)) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    DebugConsole.sendScript(scriptDraft, (scriptInterval.toLongOrNull() ?: 200L).coerceAtLeast(0L))
                    showScriptDialog = false
                }) { Text(L10n.text("debug_script_exec", language), color = Color(0xFF3DDC84)) }
            },
            dismissButton = { TextButton(onClick = { showScriptDialog = false }) { Text(L10n.text("btn_cancel", language), color = Color(0xFFAAAAAA)) } },
        )
    }
}

private fun filterLabel(f: LogFilter, language: String): String = when (f) {
    LogFilter.ALL -> L10n.text("filter_all", language)
    LogFilter.TX -> L10n.text("filter_tx", language)
    LogFilter.RX -> L10n.text("filter_rx", language)
    LogFilter.SYS -> L10n.text("filter_sys", language)
}

private fun formatBytes(value: Long): String = when {
    value < 1024L -> "${value}B"
    value < 1024L * 1024L -> "${value / 1024L}KB"
    else -> "${value / (1024L * 1024L)}MB"
}

@Composable
private fun HeaderRow(
    state: ConnectionState,
    name: String,
    onOpenDevices: () -> Unit,
    onOpenSettings: () -> Unit,
    language: String,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(L10n.text("title_debug", language), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(10.dp))
        Row(Modifier.clickable(onClick = onOpenDevices), verticalAlignment = Alignment.CenterVertically) {
            ConnectionBadge(state, name)
            Text(" ›", color = Color(0xFF666666), fontSize = 14.sp)
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Settings, contentDescription = L10n.text("cd_settings", language), tint = Color(0xFFCCCCCC))
        }
    }
}

@Composable
private fun ConsoleCard(
    visible: List<DebugEntry>,
    hasEntries: Boolean,
    filter: LogFilter,
    stats: DebugStats,
    showHex: Boolean,
    autoScroll: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onFilter: (LogFilter) -> Unit,
    onToggleHex: () -> Unit,
    onToggleAutoScroll: () -> Unit,
    onCopyAll: () -> Unit,
    onShare: () -> Unit,
    onClear: () -> Unit,
    onCopyEntry: (DebugEntry) -> Unit,
    onJumpLatest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language by SettingsRepo.language.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B0B0B)),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(L10n.text("debug_logs", language), color = Color(0xFF9AA0A6), fontSize = 12.sp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "TX ${stats.txCount}/${formatBytes(stats.txBytes)} · RX ${stats.rxCount}/${formatBytes(stats.rxBytes)}",
                    color = Color(0xFF5A5A5A),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                SmallChip("HEX", selected = showHex, onClick = onToggleHex)
                IconButton(onClick = onToggleAutoScroll, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Filled.VerticalAlignBottom,
                        contentDescription = if (autoScroll) L10n.text("cd_pause_scroll", language) else L10n.text("cd_resume_scroll", language),
                        tint = if (autoScroll) Accent else Color(0xFF5A5A5A),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = L10n.text("cd_more", language),
                            tint = Color(0xFF9A9A9A),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = Color(0xFF1C1C1C),
                    ) {
                        MenuItem(L10n.text("debug_copy_all", language), Icons.Filled.ContentCopy) {
                            menuOpen = false
                            onCopyAll()
                        }
                        MenuItem(L10n.text("debug_share", language), Icons.Filled.Share) {
                            menuOpen = false
                            onShare()
                        }
                        MenuItem(L10n.text("debug_clear", language), Icons.Filled.Delete, danger = true) {
                            menuOpen = false
                            onClear()
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LogFilter.entries.forEach { f ->
                    FilterPill(label = filterLabel(f, language), selected = filter == f) { onFilter(f) }
                }
            }

            Box(Modifier.fillMaxSize()) {
                if (visible.isEmpty()) {
                    EmptyConsole(hasEntries = hasEntries, filter = filter)
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(visible, key = { it.id }) { entry ->
                            LogRow(entry = entry, showHex = showHex) { onCopyEntry(it) }
                        }
                    }
                }
                if (!autoScroll && visible.isNotEmpty()) {
                    Row(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1B3A27))
                            .clickable(onClick = onJumpLatest)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.VerticalAlignBottom,
                            contentDescription = null,
                            tint = Accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(L10n.text("debug_latest", language), color = Accent, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (danger) Color(0xFFE57373) else Color(0xFFDDDDDD)
    DropdownMenuItem(
        text = { Text(text, color = color, fontSize = 13.sp) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = color.copy(alpha = 0.75f), modifier = Modifier.size(18.dp)) },
        onClick = onClick,
    )
}

@Composable
private fun EmptyConsole(hasEntries: Boolean, filter: LogFilter) {
    val language by SettingsRepo.language.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Terminal, contentDescription = null, tint = Color(0xFF2E2E2E), modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            if (hasEntries && filter != LogFilter.ALL) L10n.text("debug_empty_filter", language) else L10n.text("debug_empty", language),
            color = Color(0xFF5C5C5C),
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(L10n.text("debug_empty_hint", language), color = Color(0xFF3F3F3F), fontSize = 11.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LogRow(entry: DebugEntry, showHex: Boolean, onCopy: (DebugEntry) -> Unit) {
    val tagColor = when (entry.dir) {
        DebugDir.TX -> Color(0xFF66B6FF)
        DebugDir.RX -> Accent
        DebugDir.SYS -> Color(0xFFFFC107)
    }
    val textColor = when (entry.dir) {
        DebugDir.TX -> Color(0xFFCBE4FF)
        DebugDir.RX -> Color(0xFFC9F2D9)
        DebugDir.SYS -> Color(0xFFE4D6A8)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .combinedClickable(onClick = { onCopy(entry) }, onLongClick = { onCopy(entry) })
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            entry.timeText,
            color = Color(0xFF5C5C5C),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            modifier = Modifier.width(88.dp),
        )
        Text(
            entry.dir.tag,
            color = tagColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            modifier = Modifier.width(28.dp),
        )
        Text(
            (if (entry.failed) "✕ " else "") + entry.display(showHex).ifEmpty { " " },
            color = if (entry.failed) Color(0xFFE57373) else textColor,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color(0xFF143520) else Color(0xFF1A1A1A))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Accent else Color(0xFF9A9A9A),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun SmallChip(
    label: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF153B26) else Color(0xFF1E1E1E))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> Color(0xFF4F4F4F)
                selected -> Accent
                else -> Color(0xFFBDBDBD)
            },
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuickBar(
    commands: List<String>,
    onSend: (String) -> Unit,
    onManage: () -> Unit,
    visible: Boolean,
) {
    val language by SettingsRepo.language.collectAsStateWithLifecycle()
    if (!visible) return
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(L10n.text("debug_quick", language), color = Color(0xFF9AA0A6), fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onManage,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp),
            ) {
                Text(L10n.text("btn_manage", language), color = Accent, fontSize = 12.sp)
            }
        }
        LazyRow(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (commands.isEmpty()) {
                item {
                    OutlinedButton(
                        onClick = onManage,
                        modifier = Modifier.height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF2C2C2C)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(L10n.text("debug_add_cmd", language), fontSize = 12.sp)
                    }
                }
            } else {
                items(commands, key = { it }) { cmd ->
                    OutlinedButton(
                        onClick = { onSend(cmd) },
                        modifier = Modifier.height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF2C2C2C)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCFCFCF)),
                    ) {
                        Text(cmd, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InputDock(
    input: String,
    hexSend: Boolean,
    newLine: NewLineMode,
    repeatInterval: Long,
    history: List<String>,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onHexSend: (Boolean) -> Unit,
    onNewLine: (NewLineMode) -> Unit,
    onRepeat: (Long) -> Unit,
    onCustomLoop: () -> Unit,
    onScript: () -> Unit,
    onCrc: () -> Unit,
    onUseHistory: (String) -> Unit,
) {
    val language by SettingsRepo.language.collectAsStateWithLifecycle()
    var newLineMenu by remember { mutableStateOf(false) }
    var repeatMenu by remember { mutableStateOf(false) }
    var historyMenu by remember { mutableStateOf(false) }

    val repeatLabel = when {
        repeatInterval == 0L -> L10n.text("debug_loop_off", language)
        repeatInterval % 1000 == 0L -> "${L10n.text("debug_loop", language)} ${repeatInterval / 1000}s"
        else -> "${L10n.text("debug_loop", language)} ${repeatInterval}ms"
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier.weight(1f),
                    textStyle = LocalTextStyle.current.copy(
                        color = Color(0xFFEDEDED),
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    placeholder = {
                        Text(
                            if (hexSend) L10n.text("debug_input_placeholder_hex", language) else L10n.text("debug_input_placeholder", language),
                            color = Color(0xFF555555),
                            fontSize = 13.sp,
                        )
                    },
                    minLines = 1,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = onSend,
                    enabled = input.isNotEmpty(),
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Accent,
                        contentColor = Color.Black,
                        disabledContainerColor = Color(0xFF1F1F1F),
                        disabledContentColor = Color(0xFF555555),
                    ),
                ) {
                    Icon(Icons.Filled.Send, contentDescription = L10n.text("cd_send", language), modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(6.dp))

            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SmallChip(L10n.text("debug_hex_send", language), selected = hexSend) { onHexSend(!hexSend) }
                Spacer(Modifier.width(6.dp))
                Box {
                    SmallChip("${L10n.text("debug_newline", language)} ${newLine.label}", enabled = !hexSend) { newLineMenu = true }
                    DropdownMenu(
                        expanded = newLineMenu,
                        onDismissRequest = { newLineMenu = false },
                        containerColor = Color(0xFF1C1C1C),
                    ) {
                        NewLineMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${L10n.text("debug_newline", language)} ${mode.label}",
                                        color = if (mode == newLine) Accent else Color(0xFFDDDDDD),
                                        fontSize = 13.sp,
                                    )
                                },
                                onClick = {
                                    newLineMenu = false
                                    onNewLine(mode)
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box {
                    SmallChip(repeatLabel, selected = repeatInterval > 0L) { repeatMenu = true }
                    DropdownMenu(
                        expanded = repeatMenu,
                        onDismissRequest = { repeatMenu = false },
                        containerColor = Color(0xFF1C1C1C),
                    ) {
                        listOf(0L to L10n.text("btn_close", language), 200L to "200ms", 500L to "500ms", 1000L to "1s", 2000L to "2s")
                            .forEach { (interval, text) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (interval == 0L) L10n.text("debug_loop_close", language) else String.format(L10n.text("debug_every", language), text),
                                            color = if (interval == repeatInterval) Accent else Color(0xFFDDDDDD),
                                            fontSize = 13.sp,
                                        )
                                    },
                                    onClick = {
                                        repeatMenu = false
                                        onRepeat(interval)
                                    },
                                )
                            }
                    }
                }
                Spacer(Modifier.width(6.dp))
                SmallChip(L10n.text("debug_custom_loop", language)) { onCustomLoop() }
                Spacer(Modifier.width(6.dp))
                SmallChip(L10n.text("debug_script", language)) { onScript() }
                Spacer(Modifier.width(6.dp))
                SmallChip(L10n.text("debug_crc", language)) { onCrc() }
                Spacer(Modifier.width(8.dp))
                Box {
                    IconButton(onClick = { historyMenu = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Filled.History,
                            contentDescription = L10n.text("cd_history", language),
                            tint = Color(0xFF8A8A8A),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = historyMenu,
                        onDismissRequest = { historyMenu = false },
                        containerColor = Color(0xFF1C1C1C),
                    ) {
                        if (history.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text(L10n.text("debug_no_history", language), color = Color(0xFF777777), fontSize = 12.sp) },
                                onClick = { historyMenu = false },
                            )
                        } else {
                            history.forEach { cmd ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            cmd,
                                            color = Color(0xFFDDDDDD),
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    onClick = {
                                        historyMenu = false
                                        onUseHistory(cmd)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCommandDialog(
    commands: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val language by SettingsRepo.language.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        containerColor = Color(0xFF171717),
        onDismissRequest = onDismiss,
        title = { Text(L10n.text("debug_quick", language), color = Color.White, fontSize = 18.sp) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(L10n.text("debug_quick_add_hint", language), color = Color(0xFF555555), fontSize = 12.sp) },
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                        shape = RoundedCornerShape(10.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            onAdd(draft)
                            draft = ""
                        }),
                    )
                    Spacer(Modifier.width(6.dp))
                    FilledIconButton(
                        onClick = {
                            onAdd(draft)
                            draft = ""
                        },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = L10n.text("cd_add", language), modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (commands.isEmpty()) {
                    Text(
                        L10n.text("debug_quick_empty", language),
                        color = Color(0xFF666666),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        Modifier.heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(commands, key = { it }) { cmd ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    cmd,
                                    color = Color(0xFFD8D8D8),
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { onRemove(cmd) }, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = L10n.text("cd_delete", language),
                                        tint = Color(0xFFE57373),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(L10n.text("btn_done", language), color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onReset) { Text(L10n.text("debug_quick_reset", language), color = Color(0xFFAAAAAA)) }
        },
    )
}
