package com.bluetooth.carremote.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** 默认快捷指令（常见蓝牙串口模块 AT 指令） */
private val defaultQuickCommands = listOf(
    "AT", "AT+NAME?", "AT+BAUD?", "AT+PSWD?", "AT+VERSION?", "AT+ADDR?", "AT+RESET", "AT+ORGL",
)

/** 全局设置仓库，基于 SharedPreferences，响应式暴露 StateFlow */
object SettingsRepo {
    private lateinit var prefs: SharedPreferences

    private val _modulePreset = MutableStateFlow(ModulePreset.AUTO)
    val modulePreset: StateFlow<ModulePreset> = _modulePreset

    private val _newLineMode = MutableStateFlow(NewLineMode.LF)
    val newLineMode: StateFlow<NewLineMode> = _newLineMode

    private val _textEncoding = MutableStateFlow(TextEncoding.UTF8)
    val textEncoding: StateFlow<TextEncoding> = _textEncoding

    private val _dpad1 = MutableStateFlow(DpadConfig(up = "F", down = "B", left = "L", right = "R", center = "S"))
    val dpad1: StateFlow<DpadConfig> = _dpad1

    private val _dpad2 = MutableStateFlow(DpadConfig(up = "f", down = "b", left = "l", right = "r", center = "s"))
    val dpad2: StateFlow<DpadConfig> = _dpad2

    private val _extraButtons = MutableStateFlow<List<ExtraButton>>(emptyList())
    val extraButtons: StateFlow<List<ExtraButton>> = _extraButtons

    private val _showHex = MutableStateFlow(false)
    val showHex: StateFlow<Boolean> = _showHex

    private val _autoReconnect = MutableStateFlow(true)
    val autoReconnect: StateFlow<Boolean> = _autoReconnect

    /** GitHub 有新提交时自动下载并安装更新 */
    private val _autoUpdate = MutableStateFlow(false)
    val autoUpdate: StateFlow<Boolean> = _autoUpdate

    /** 已提示过自动更新的 release 版本号，避免重复安装 */
    private val _seenUpdateVersion = MutableStateFlow("")
    val seenUpdateVersion: StateFlow<String> = _seenUpdateVersion

    /** 调试页快捷指令，可自定义增删 */
    private val _debugQuickCommands = MutableStateFlow(defaultQuickCommands)
    val debugQuickCommands: StateFlow<List<String>> = _debugQuickCommands

    /** 调试页十六进制发送 */
    private val _debugHexSend = MutableStateFlow(false)
    val debugHexSend: StateFlow<Boolean> = _debugHexSend

    /** 收藏设备：地址 -> 别名 */
    private val _favoriteDevices = MutableStateFlow<Map<String, String>>(emptyMap())
    val favoriteDevices: StateFlow<Map<String, String>> = _favoriteDevices

    /** 历史连接过的设备名缓存：扫描不到或系统隐藏名称时仍可判断模块类型 */
    private val _deviceNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val deviceNames: StateFlow<Map<String, String>> = _deviceNames

    /** 循环发送：间隔 ms 与次数（0 = 无限） */
    private val _loopIntervalMs = MutableStateFlow(1000L)
    val loopIntervalMs: StateFlow<Long> = _loopIntervalMs
    private val _loopTimes = MutableStateFlow(0)
    val loopTimes: StateFlow<Int> = _loopTimes

    /** BLE MTU（0 = 不主动协商）与自定义 UUID */
    private val _bleMtu = MutableStateFlow(0)
    val bleMtu: StateFlow<Int> = _bleMtu
    private val _customUuidEnabled = MutableStateFlow(false)
    val customUuidEnabled: StateFlow<Boolean> = _customUuidEnabled
    private val _customServiceUuid = MutableStateFlow("")
    val customServiceUuid: StateFlow<String> = _customServiceUuid
    private val _customWriteUuid = MutableStateFlow("")
    val customWriteUuid: StateFlow<String> = _customWriteUuid
    private val _customNotifyUuid = MutableStateFlow("")
    val customNotifyUuid: StateFlow<String> = _customNotifyUuid

    /** 界面语言：system / zh / en */
    private val _language = MutableStateFlow("system")
    val language: StateFlow<String> = _language

    /** 后台保活通知 */
    private val _keepAlive = MutableStateFlow(false)
    val keepAlive: StateFlow<Boolean> = _keepAlive

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("carremote_settings", Context.MODE_PRIVATE)
        _modulePreset.value = runCatching { ModulePreset.valueOf(prefs.getString("modulePreset", "AUTO")!!) }.getOrDefault(ModulePreset.AUTO)
        _newLineMode.value = runCatching { NewLineMode.valueOf(prefs.getString("newLineMode", "LF")!!) }.getOrDefault(NewLineMode.LF)
        _textEncoding.value = runCatching { TextEncoding.valueOf(prefs.getString("textEncoding", "UTF8")!!) }.getOrDefault(TextEncoding.UTF8)
        _showHex.value = prefs.getBoolean("showHex", false)
        _autoReconnect.value = prefs.getBoolean("autoReconnect", true)
        _autoUpdate.value = prefs.getBoolean("autoUpdate", false)
        _seenUpdateVersion.value = prefs.getString("seenUpdateVersion", "") ?: ""
        _dpad1.value = parseDpad(prefs.getString("dpad1", null)) ?: DpadConfig(up = "F", down = "B", left = "L", right = "R", center = "S")
        _dpad2.value = parseDpad(prefs.getString("dpad2", null)) ?: DpadConfig(up = "f", down = "b", left = "l", right = "r", center = "s")
        _extraButtons.value = parseExtras(prefs.getString("extras", null))
        _debugHexSend.value = prefs.getBoolean("debugHexSend", false)
        _debugQuickCommands.value = parseQuickCommands(prefs.getString("debugQuick", null))
        _favoriteDevices.value = parseFavorites(prefs.getString("favorites", null))
        _deviceNames.value = parseFavorites(prefs.getString("deviceNames", null))
        _loopIntervalMs.value = prefs.getLong("loopIntervalMs", 1000L).coerceIn(50L, 3_600_000L)
        _loopTimes.value = prefs.getInt("loopTimes", 0).coerceAtLeast(0)
        _bleMtu.value = prefs.getInt("bleMtu", 0)
        _customUuidEnabled.value = prefs.getBoolean("customUuidEnabled", false)
        _customServiceUuid.value = prefs.getString("customServiceUuid", "") ?: ""
        _customWriteUuid.value = prefs.getString("customWriteUuid", "") ?: ""
        _customNotifyUuid.value = prefs.getString("customNotifyUuid", "") ?: ""
        _language.value = prefs.getString("language", "system") ?: "system"
        _keepAlive.value = prefs.getBoolean("keepAlive", false)
    }

    fun setModulePreset(v: ModulePreset) = put("modulePreset", v.name) { _modulePreset.value = v }
    fun setNewLineMode(v: NewLineMode) = put("newLineMode", v.name) { _newLineMode.value = v }
    fun setTextEncoding(v: TextEncoding) = put("textEncoding", v.name) { _textEncoding.value = v }
    fun setShowHex(v: Boolean) = putBool("showHex", v) { _showHex.value = v }
    fun setAutoReconnect(v: Boolean) = putBool("autoReconnect", v) { _autoReconnect.value = v }
    fun setAutoUpdate(v: Boolean) = putBool("autoUpdate", v) { _autoUpdate.value = v }
    fun setSeenUpdateVersion(v: String) = put("seenUpdateVersion", v) { _seenUpdateVersion.value = v }
    fun setDpad1(v: DpadConfig) = put("dpad1", dpadToJson(v).toString()) { _dpad1.value = v }
    fun setDpad2(v: DpadConfig) = put("dpad2", dpadToJson(v).toString()) { _dpad2.value = v }
    fun setExtraButtons(v: List<ExtraButton>) = put("extras", extrasToJson(v).toString()) { _extraButtons.value = v }
    fun setDebugHexSend(v: Boolean) = putBool("debugHexSend", v) { _debugHexSend.value = v }
    fun setDebugQuickCommands(v: List<String>) {
        val cleaned = v.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        put("debugQuick", JSONArray(cleaned).toString()) { _debugQuickCommands.value = cleaned }
    }
    fun resetDebugQuickCommands() = setDebugQuickCommands(defaultQuickCommands)

    fun rememberDeviceName(address: String, name: String) {
        if (address.isBlank() || name.isBlank()) return
        if (_deviceNames.value[address] == name) return
        val next = _deviceNames.value.toMutableMap()
        next[address] = name
        put("deviceNames", JSONObject(next).toString()) { _deviceNames.value = next }
    }

    fun setFavorite(address: String, alias: String?) {
        val next = _favoriteDevices.value.toMutableMap()
        if (alias == null) next.remove(address) else next[address] = alias
        put("favorites", JSONObject(next).toString()) { _favoriteDevices.value = next }
    }

    fun setLoopConfig(intervalMs: Long, times: Int) {
        val interval = intervalMs.coerceIn(50L, 3_600_000L)
        val count = times.coerceAtLeast(0)
        prefs.edit().putLong("loopIntervalMs", interval).putInt("loopTimes", count).apply()
        _loopIntervalMs.value = interval
        _loopTimes.value = count
    }

    fun setBleMtu(v: Int) = putIntSafe("bleMtu", v.coerceIn(0, 512)) { _bleMtu.value = v.coerceIn(0, 512) }
    fun setCustomUuid(enabled: Boolean, service: String, write: String, notify: String) {
        prefs.edit()
            .putBoolean("customUuidEnabled", enabled)
            .putString("customServiceUuid", service.trim())
            .putString("customWriteUuid", write.trim())
            .putString("customNotifyUuid", notify.trim())
            .apply()
        _customUuidEnabled.value = enabled
        _customServiceUuid.value = service.trim()
        _customWriteUuid.value = write.trim()
        _customNotifyUuid.value = notify.trim()
    }

    fun setLanguage(v: String) = put("language", v) { _language.value = v }
    fun setKeepAlive(v: Boolean) = putBool("keepAlive", v) { _keepAlive.value = v }

    private fun putIntSafe(key: String, value: Int, block: () -> Unit) {
        prefs.edit().putInt(key, value).apply(); block()
    }

    private fun parseFavorites(s: String?): Map<String, String> {
        if (s == null) return emptyMap()
        return runCatching {
            val o = JSONObject(s)
            o.keys().asSequence().associate { it to o.optString(it) }
        }.getOrDefault(emptyMap())
    }

    /** 记录某地址上次成功使用的传输方式，减少后续识别出错 */
    fun transportHint(address: String): TransportType? =
        prefs.getString("t_$address", null)?.let { runCatching { TransportType.valueOf(it) }.getOrNull() }

    fun setTransportHint(address: String, type: TransportType) {
        if (type == TransportType.UNKNOWN) return
        prefs.edit().putString("t_$address", type.name).apply()
    }

    private fun put(key: String, value: String, block: () -> Unit) {
        prefs.edit().putString(key, value).apply(); block()
    }
    private fun putInt(key: String, value: Int, block: () -> Unit) {
        prefs.edit().putInt(key, value).apply(); block()
    }
    private fun putLong(key: String, value: Long, block: () -> Unit) {
        prefs.edit().putLong(key, value).apply(); block()
    }
    private fun putBool(key: String, value: Boolean, block: () -> Unit) {
        prefs.edit().putBoolean(key, value).apply(); block()
    }

    private fun parseDpad(s: String?): DpadConfig? = s?.let {
        runCatching {
            val o = JSONObject(it)
            DpadConfig(o.optString("up"), o.optString("down"), o.optString("left"), o.optString("right"), o.optString("center"))
        }.getOrNull()
    }
    private fun dpadToJson(d: DpadConfig) = JSONObject().apply {
        put("up", d.up); put("down", d.down); put("left", d.left); put("right", d.right); put("center", d.center)
    }
    private fun parseQuickCommands(s: String?): List<String> {
        if (s == null) return defaultQuickCommands
        return runCatching {
            val arr = JSONArray(s)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { c -> c.isNotBlank() } }
        }.getOrDefault(defaultQuickCommands)
    }

    private fun parseExtras(s: String?): List<ExtraButton> = s?.let {
        runCatching {
            val arr = JSONArray(it)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ExtraButton(o.optString("id"), o.optString("label"), o.optString("data"), o.optString("macroId").takeIf { m -> m.isNotEmpty() })
            }
        }.getOrDefault(emptyList())
    } ?: emptyList()
    private fun extrasToJson(list: List<ExtraButton>) = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("label", it.label); put("data", it.data); put("macroId", it.macroId ?: "") }) }
    }
}
