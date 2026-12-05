package com.bluetooth.carremote.viewmodel

import com.bluetooth.carremote.bluetooth.BluetoothManager
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.NewLineMode
import com.bluetooth.carremote.data.SettingsRepo
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 日志方向 */
enum class DebugDir(val tag: String) {
    TX("TX"), RX("RX"), SYS("SYS"),
}

/** 日志筛选 */
enum class LogFilter(val label: String, val dir: DebugDir?) {
    ALL("全部", null),
    TX("发送", DebugDir.TX),
    RX("接收", DebugDir.RX),
    SYS("系统", DebugDir.SYS),
}

/**
 * 一条收发记录。
 * 同时保留原文与原始字节，十六进制显示可对历史记录即时切换。
 */
class DebugEntry(
    val id: Long,
    val dir: DebugDir,
    val timeText: String,
    val text: String,
    val data: ByteArray,
    val failed: Boolean = false,
) {
    fun display(hex: Boolean): String = when {
        hex && data.isNotEmpty() -> data.toHexString()
        else -> text
    }
}

data class DebugStats(
    val txCount: Int = 0,
    val rxCount: Int = 0,
    val txBytes: Long = 0L,
    val rxBytes: Long = 0L,
)

private const val MAX_ENTRIES = 800
private const val RX_FLUSH_MS = 140L
private const val MAX_PARTIAL_BYTES = 4096

private const val HEX_DIGITS = "0123456789ABCDEF"

/** 字节数组转十六进制文本（大写，空格分隔） */
fun ByteArray.toHexString(): String = buildString(size * 3) {
    this@toHexString.forEachIndexed { index, byte ->
        if (index > 0) append(' ')
        val v = byte.toInt() and 0xFF
        append(HEX_DIGITS[v ushr 4])
        append(HEX_DIGITS[v and 0x0F])
    }
}

/** 解析十六进制输入，支持空格/逗号/0x 前缀，格式错误返回 null */
fun parseHexInput(raw: String): ByteArray? {
    val cleaned = raw
        .replace("0x", "", ignoreCase = true)
        .filterNot { it.isWhitespace() || it == ',' || it == ';' || it == ':' || it == '-' || it == '_' }
    if (cleaned.isEmpty() || cleaned.length % 2 != 0) return null
    if (cleaned.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
    return ByteArray(cleaned.length / 2) { i ->
        cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
}

/**
 * 串口调试控制台。
 * 使用进程级单例保存状态：切换底部页签或旋转屏幕时日志、计数、输入内容都不会丢失。
 */
object DebugConsole {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    private val rxBuffer = ByteArrayOutputStream()
    private var flushJob: Job? = null
    private var repeatJob: Job? = null
    private var nextId = 1L

    private val _entries = MutableStateFlow<List<DebugEntry>>(emptyList())
    val entries: StateFlow<List<DebugEntry>> = _entries.asStateFlow()

    private val _stats = MutableStateFlow(DebugStats())
    val stats: StateFlow<DebugStats> = _stats.asStateFlow()

    private val _filter = MutableStateFlow(LogFilter.ALL)
    val filter: StateFlow<LogFilter> = _filter.asStateFlow()

    private val _autoScroll = MutableStateFlow(true)
    val autoScroll: StateFlow<Boolean> = _autoScroll.asStateFlow()

    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()

    private val _history = MutableStateFlow<List<String>>(emptyList())
    val history: StateFlow<List<String>> = _history.asStateFlow()

    private val _keyword = MutableStateFlow("")
    val keyword: StateFlow<String> = _keyword.asStateFlow()

    private val _repeatInterval = MutableStateFlow(0L)
    val repeatInterval: StateFlow<Long> = _repeatInterval.asStateFlow()

    val showHex = SettingsRepo.showHex
    val hexSend = SettingsRepo.debugHexSend
    val newLineMode = SettingsRepo.newLineMode
    val quickCommands = SettingsRepo.debugQuickCommands
    val state = BluetoothManager.state
    val connectedName = BluetoothManager.connectedName

    init {
        scope.launch {
            BluetoothManager.rawData.collect { feed(it) }
        }
        scope.launch {
            // 连接、扫描、错误等系统消息
            BluetoothManager.logs.collect { appendSystem(it) }
        }
    }

    // ---------------- 输入与发送 ----------------

    fun onInputChange(v: String) {
        _input.value = v
    }

    fun send() {
        val text = _input.value
        if (text.isEmpty()) return
        doSend(text)
        rememberCommand(text)
    }

    fun sendQuick(cmd: String) {
        // 快捷指令始终作为文本发送，不受 HEX 发送模式影响
        doSendText(cmd)
        rememberCommand(cmd)
    }

    private fun doSend(text: String) {
        if (SettingsRepo.debugHexSend.value) {
            val bytes = parseHexInput(text)
            if (bytes == null) {
                appendSystem(L10n.text("sys_hex_invalid", SettingsRepo.language.value))
                return
            }
            val ok = BluetoothManager.sendRaw(bytes)
            addEntry(DebugDir.TX, text.trim(), bytes, failed = !ok)
            if (!ok) appendSystem(L10n.text("sys_send_fail", SettingsRepo.language.value))
        } else {
            doSendText(text)
        }
    }

    /** 始终按文本方式发送，忽略 HEX 模式。快捷指令等预设内容走这里 */
    private fun doSendText(text: String) {
        val suffix = SettingsRepo.newLineMode.value.suffix
        val payload = (text + suffix).toByteArray(SettingsRepo.textEncoding.value.charset)
        // 直接用 sendRaw 发送 payload，避免 send(text) 内部再加 suffix 导致双重换行
        val ok = BluetoothManager.sendRaw(payload)
        addEntry(DebugDir.TX, text, payload, failed = !ok)
        if (!ok) appendSystem(L10n.text("sys_send_fail", SettingsRepo.language.value))
    }

    private fun rememberCommand(text: String) {
        if (text.isBlank()) return
        _history.update { old -> (listOf(text) + old.filter { it != text }).take(20) }
    }

    fun recallCommand(cmd: String) {
        _input.value = cmd
    }

    // ---------------- 发送选项 ----------------

    fun setHexDisplay(on: Boolean) = SettingsRepo.setShowHex(on)

    fun setHexSend(on: Boolean) = SettingsRepo.setDebugHexSend(on)

    fun setNewLine(mode: NewLineMode) = SettingsRepo.setNewLineMode(mode)

    /** 循环发送：intervalMs <= 0 表示停止；times = 0 表示无限 */
    fun setRepeatInterval(intervalMs: Long, times: Int = 0) {
        repeatJob?.cancel()
        repeatJob = null
        _repeatInterval.value = 0L
        if (intervalMs <= 0L) return
        if (_input.value.isEmpty()) {
            appendSystem(L10n.text("sys_loop_need_input", SettingsRepo.language.value))
            return
        }
        if (!BluetoothManager.isConnected()) {
            appendSystem(L10n.text("sys_loop_need_connect", SettingsRepo.language.value))
            return
        }
        _repeatInterval.value = intervalMs
        val limit = times.coerceAtLeast(0)
        appendSystem(String.format(L10n.text("sys_loop_start", SettingsRepo.language.value), formatInterval(intervalMs), if (limit > 0) " ×$limit" else ""))
        repeatJob = scope.launch {
            var sent = 0
            while (isActive && (limit == 0 || sent < limit)) {
                if (!BluetoothManager.isConnected()) {
                    appendSystem(L10n.text("sys_loop_stopped", SettingsRepo.language.value))
                    break
                }
                val text = _input.value
                if (text.isEmpty()) break
                doSend(text)
                sent++
                delay(intervalMs)
            }
            _repeatInterval.value = 0L
            repeatJob = null
        }
    }

    /** 脚本：按行依次发送，可指定行间隔 */
    fun sendScript(script: String, intervalMs: Long): Job? {
        val lines = script.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty() || !BluetoothManager.isConnected()) return null
        return scope.launch {
            var sent = 0
            lines.forEachIndexed { index, line ->
                if (index > 0) delay(intervalMs)
                if (!BluetoothManager.isConnected()) {
                    appendSystem(String.format(L10n.text("sys_script_stopped", SettingsRepo.language.value), index + 1))
                    return@launch
                }
                doSend(line)
                sent++
            }
            appendSystem(String.format(L10n.text("sys_script_done", SettingsRepo.language.value), sent))
        }
    }

    fun sendRawBytes(data: ByteArray) {
        if (data.isEmpty()) return
        val ok = BluetoothManager.sendRaw(data)
        addEntry(DebugDir.TX, "文件 ${data.size} 字节", data, failed = !ok)
    }

    fun setKeyword(v: String) { _keyword.value = v }

    // ---------------- 快捷指令 ----------------

    fun addQuickCommand(cmd: String) {
        val value = cmd.trim()
        if (value.isEmpty()) return
        SettingsRepo.setDebugQuickCommands(quickCommands.value + value)
    }

    fun removeQuickCommand(cmd: String) {
        SettingsRepo.setDebugQuickCommands(quickCommands.value - cmd)
    }

    fun resetQuickCommands() = SettingsRepo.resetDebugQuickCommands()

    // ---------------- 日志控制 ----------------

    fun setFilter(v: LogFilter) {
        _filter.value = v
    }

    fun pauseAutoScroll() {
        if (_autoScroll.value) _autoScroll.value = false
    }

    fun resumeAutoScroll() {
        if (!_autoScroll.value) _autoScroll.value = true
    }

    fun clear() {
        _entries.value = emptyList()
        _stats.value = DebugStats()
        rxBuffer.reset()
        flushJob?.cancel()
        flushJob = null
    }

    /** 供遥控画布等其他模块注入 TX 记录，便于在调试 tab 统一查看 */
    fun injectTx(text: String, data: ByteArray, failed: Boolean = false) {
        addEntry(DebugDir.TX, text, data, failed)
    }

    /** 导出当前全部日志，用于复制/分享 */
    fun snapshot(): String {
        val hex = SettingsRepo.showHex.value
        return _entries.value.joinToString("\n") { entry ->
            "${entry.timeText}  ${entry.dir.tag.padEnd(3)}  ${entry.display(hex)}"
        }
    }

    // ---------------- 接收 ----------------

    private fun feed(chunk: ByteArray) {
        if (chunk.isEmpty()) return
        rxBuffer.write(chunk)
        val buf = rxBuffer.toByteArray()
        var start = 0
        for (i in buf.indices) {
            if (buf[i] == 0x0A.toByte()) {
                var end = i
                if (end > start && buf[end - 1] == 0x0D.toByte()) end--
                emitRx(buf.copyOfRange(start, end))
                start = i + 1
            }
        }
        rxBuffer.reset()
        if (start < buf.size) rxBuffer.write(buf, start, buf.size - start)
        if (rxBuffer.size() >= MAX_PARTIAL_BYTES) {
            flushRx()
        } else {
            scheduleFlush()
        }
    }

    /** 无换行模块（部分 BLE 透传）在空闲后把剩余数据吐出，避免一直不显示 */
    private fun scheduleFlush() {
        flushJob?.cancel()
        if (rxBuffer.size() == 0) return
        flushJob = scope.launch {
            delay(RX_FLUSH_MS)
            flushRx()
        }
    }

    private fun flushRx() {
        if (rxBuffer.size() == 0) return
        val data = rxBuffer.toByteArray()
        rxBuffer.reset()
        emitRx(data)
    }

    private fun emitRx(data: ByteArray) {
        val text = String(data, SettingsRepo.textEncoding.value.charset).trimEnd('\r')
        addEntry(DebugDir.RX, text, data)
    }

    // ---------------- 内部工具 ----------------

    private fun addEntry(dir: DebugDir, text: String, data: ByteArray, failed: Boolean = false) {
        val now = System.currentTimeMillis()
        val entry = DebugEntry(nextId++, dir, timeFmt.format(Date(now)), text, data, failed)
        _entries.update { old ->
            if (old.size < MAX_ENTRIES) old + entry else old.subList(old.size - MAX_ENTRIES + 1, old.size) + entry
        }
        _stats.update { s ->
            when (dir) {
                DebugDir.TX -> s.copy(txCount = s.txCount + 1, txBytes = s.txBytes + data.size)
                DebugDir.RX -> s.copy(rxCount = s.rxCount + 1, rxBytes = s.rxBytes + data.size)
                DebugDir.SYS -> s
            }
        }
    }

    private fun appendSystem(text: String) {
        addEntry(DebugDir.SYS, text, ByteArray(0))
    }

    private fun formatInterval(ms: Long): String =
        if (ms % 1000 == 0L) "${ms / 1000}s" else "${ms}ms"
}
