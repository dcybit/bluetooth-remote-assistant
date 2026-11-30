package com.bluetooth.carremote.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bluetooth.carremote.bluetooth.BluetoothManager
import com.bluetooth.carremote.data.DpadConfig
import com.bluetooth.carremote.data.DpadKey
import com.bluetooth.carremote.data.ExtraButton
import com.bluetooth.carremote.data.Macro
import com.bluetooth.carremote.data.MacroRepo
import com.bluetooth.carremote.data.MacroStep
import com.bluetooth.carremote.data.SettingsRepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class RemoteViewModel : ViewModel() {

    enum class Mode { JOYSTICK, BUTTON }

    private val _mode = MutableStateFlow(Mode.JOYSTICK)
    val mode: StateFlow<Mode> = _mode.asStateFlow()

    private val _joy1 = MutableStateFlow(0 to 0)
    val joy1: StateFlow<Pair<Int, Int>> = _joy1.asStateFlow()
    private val _joy2 = MutableStateFlow(0 to 0)
    val joy2: StateFlow<Pair<Int, Int>> = _joy2.asStateFlow()

    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording.asStateFlow()
    private val _recordCount = MutableStateFlow(0)
    val recordCount: StateFlow<Int> = _recordCount.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()
    fun consumeToast() { _toast.value = null }

    val state = BluetoothManager.state
    val connectedName = BluetoothManager.connectedName
    val extraButtons = SettingsRepo.extraButtons
    val macros = MacroRepo.macros

    fun switchMode(m: Mode) { _mode.value = m }

    private var lastJoySend = 0L
    private var recLast = 0L
    private val recSteps = mutableListOf<MacroStep>()

    fun onJoystick1(x: Int, y: Int) {
        _joy1.value = x to y
        sendJoystick(SettingsRepo.joystick1Template.value, x, y)
    }
    fun onJoystick2(x: Int, y: Int) {
        _joy2.value = x to y
        sendJoystick(SettingsRepo.joystick2Template.value, x, y)
    }
    private fun sendJoystick(template: String, x: Int, y: Int) {
        val now = System.currentTimeMillis()
        if (now - lastJoySend < SettingsRepo.joystickRateMs.value) return
        lastJoySend = now
        val text = template.replace("{x}", x.toString()).replace("{y}", y.toString())
        doSend(text)
    }

    fun pressDpad(group: Int, key: DpadKey) {
        val cfg: DpadConfig = if (group == 1) SettingsRepo.dpad1.value else SettingsRepo.dpad2.value
        val text = cfg.valueOf(key)
        if (text.isNotEmpty()) doSend(text) else { _toast.value = "该按键未配置指令" }
    }

    fun executeExtra(btn: ExtraButton) {
        when {
            !btn.macroId.isNullOrEmpty() -> runMacro(btn.macroId)
            btn.data.isNotEmpty() -> doSend(btn.data)
            else -> _toast.value = "按钮未配置"
        }
    }

    /** 供自定义控件画布调用：发送指令并参与录制 */
    fun sendCommand(text: String) {
        if (text.isEmpty()) return
        doSend(text)
    }

    fun runMacro(macroId: String) {
        val macro = MacroRepo.all().firstOrNull { it.id == macroId } ?: run { _toast.value = "宏不存在"; return }
        viewModelScope.launch {
            for (step in macro.steps) {
                delay(step.delayMs)
                BluetoothManager.send(step.data)
            }
            _toast.value = "宏「${macro.name}」执行完成"
        }
    }

    private fun doSend(text: String) {
        if (text.isEmpty()) return
        if (_recording.value) recordStep(text)
        if (!BluetoothManager.send(text)) _toast.value = "未连接蓝牙设备"
    }

    fun startRecording() {
        recLast = System.currentTimeMillis()
        recSteps.clear()
        _recording.value = true
        _recordCount.value = 0
        _toast.value = "开始录制，操作遥控按钮…"
    }

    fun stopRecording(name: String) {
        _recording.value = false
        if (recSteps.isEmpty()) { _toast.value = "未录制到任何指令"; return }
        val macroName = name.ifEmpty { "宏 ${System.currentTimeMillis() % 10000}" }
        val macro = Macro(MacroRepo.newId(), macroName, recSteps.toList(), System.currentTimeMillis())
        MacroRepo.save(macro)
        val btn = ExtraButton(UUID.randomUUID().toString(), macroName, "", macro.id)
        SettingsRepo.setExtraButtons(SettingsRepo.extraButtons.value + btn)
        _toast.value = "已录制 ${recSteps.size} 步，按钮已添加"
    }

    fun cancelRecording() {
        _recording.value = false
        recSteps.clear()
        _toast.value = "已取消录制"
    }

    private fun recordStep(text: String) {
        val now = System.currentTimeMillis()
        recSteps.add(MacroStep(now - recLast, text))
        recLast = now
        _recordCount.value = recSteps.size
    }
}
