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

    private val _joystick1Template = MutableStateFlow("J1,{x},{y}")
    val joystick1Template: StateFlow<String> = _joystick1Template

    private val _joystick2Template = MutableStateFlow("J2,{x},{y}")
    val joystick2Template: StateFlow<String> = _joystick2Template

    private val _joystickDeadzone = MutableStateFlow(8)
    val joystickDeadzone: StateFlow<Int> = _joystickDeadzone

    private val _joystickRateMs = MutableStateFlow(80L)
    val joystickRateMs: StateFlow<Long> = _joystickRateMs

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

    /** 调试页快捷指令，可自定义增删 */
    private val _debugQuickCommands = MutableStateFlow(defaultQuickCommands)
    val debugQuickCommands: StateFlow<List<String>> = _debugQuickCommands

    /** 调试页十六进制发送 */
    private val _debugHexSend = MutableStateFlow(false)
    val debugHexSend: StateFlow<Boolean> = _debugHexSend

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("carremote_settings", Context.MODE_PRIVATE)
        _modulePreset.value = runCatching { ModulePreset.valueOf(prefs.getString("modulePreset", "AUTO")!!) }.getOrDefault(ModulePreset.AUTO)
        _newLineMode.value = runCatching { NewLineMode.valueOf(prefs.getString("newLineMode", "LF")!!) }.getOrDefault(NewLineMode.LF)
        _joystick1Template.value = prefs.getString("j1tpl", "J1,{x},{y}")!!
        _joystick2Template.value = prefs.getString("j2tpl", "J2,{x},{y}")!!
        _joystickDeadzone.value = prefs.getInt("deadzone", 8)
        _joystickRateMs.value = prefs.getLong("rateMs", 80L)
        _showHex.value = prefs.getBoolean("showHex", false)
        _autoReconnect.value = prefs.getBoolean("autoReconnect", true)
        _dpad1.value = parseDpad(prefs.getString("dpad1", null)) ?: DpadConfig(up = "F", down = "B", left = "L", right = "R", center = "S")
        _dpad2.value = parseDpad(prefs.getString("dpad2", null)) ?: DpadConfig(up = "f", down = "b", left = "l", right = "r", center = "s")
        _extraButtons.value = parseExtras(prefs.getString("extras", null))
        _debugHexSend.value = prefs.getBoolean("debugHexSend", false)
        _debugQuickCommands.value = parseQuickCommands(prefs.getString("debugQuick", null))
    }

    fun setModulePreset(v: ModulePreset) = put("modulePreset", v.name) { _modulePreset.value = v }
    fun setNewLineMode(v: NewLineMode) = put("newLineMode", v.name) { _newLineMode.value = v }
    fun setJoystick1Template(v: String) = put("j1tpl", v) { _joystick1Template.value = v }
    fun setJoystick2Template(v: String) = put("j2tpl", v) { _joystick2Template.value = v }
    fun setDeadzone(v: Int) = putInt("deadzone", v) { _joystickDeadzone.value = v }
    fun setRateMs(v: Long) = putLong("rateMs", v) { _joystickRateMs.value = v }
    fun setShowHex(v: Boolean) = putBool("showHex", v) { _showHex.value = v }
    fun setAutoReconnect(v: Boolean) = putBool("autoReconnect", v) { _autoReconnect.value = v }
    fun setDpad1(v: DpadConfig) = put("dpad1", dpadToJson(v).toString()) { _dpad1.value = v }
    fun setDpad2(v: DpadConfig) = put("dpad2", dpadToJson(v).toString()) { _dpad2.value = v }
    fun setExtraButtons(v: List<ExtraButton>) = put("extras", extrasToJson(v).toString()) { _extraButtons.value = v }
    fun setDebugHexSend(v: Boolean) = putBool("debugHexSend", v) { _debugHexSend.value = v }
    fun setDebugQuickCommands(v: List<String>) {
        val cleaned = v.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        put("debugQuick", JSONArray(cleaned).toString()) { _debugQuickCommands.value = cleaned }
    }
    fun resetDebugQuickCommands() = setDebugQuickCommands(defaultQuickCommands)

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
