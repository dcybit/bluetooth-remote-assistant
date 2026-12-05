package com.bluetooth.carremote.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bluetooth.carremote.bluetooth.BluetoothManager
import com.bluetooth.carremote.data.DpadConfig
import com.bluetooth.carremote.data.DpadKey
import com.bluetooth.carremote.data.L10n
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

    private var recLast = 0L
    private val recSteps = mutableListOf<MacroStep>()

    fun pressDpad(group: Int, key: DpadKey) {
        val cfg: DpadConfig = if (group == 1) SettingsRepo.dpad1.value else SettingsRepo.dpad2.value
        val text = cfg.valueOf(key)
        if (text.isNotEmpty()) doSend(text) else { _toast.value = L10n.text("toast_key_unset", SettingsRepo.language.value) }
    }

    fun executeExtra(btn: ExtraButton) {
        when {
            !btn.macroId.isNullOrEmpty() -> runMacro(btn.macroId)
            btn.data.isNotEmpty() -> doSend(btn.data)
            else -> _toast.value = L10n.text("toast_button_unset", SettingsRepo.language.value)
        }
    }

    /** 供自定义控件画布调用：发送指令并参与录制 */
    fun sendCommand(text: String) {
        Log.d("RemoteViewModel", "sendCommand called: '$text'")
        if (text.isEmpty()) return
        doSend(text)
    }

    fun runMacro(macroId: String) {
        val macro = MacroRepo.all().firstOrNull { it.id == macroId } ?: run { _toast.value = L10n.text("toast_macro_missing", SettingsRepo.language.value); return }
        viewModelScope.launch {
            for (step in macro.steps) {
                delay(step.delayMs)
                BluetoothManager.send(step.data)
            }
            _toast.value = String.format(L10n.text("toast_macro_done", SettingsRepo.language.value), macro.name)
        }
    }

    private fun doSend(text: String) {
        if (text.isEmpty()) return
        if (_recording.value) recordStep(text)
        val ok = BluetoothManager.send(text)
        // 每次发送都记录到 DebugConsole，便于在调试 tab 查看
        val suffix = com.bluetooth.carremote.data.SettingsRepo.newLineMode.value.suffix
        val payload = (text + suffix).toByteArray(Charsets.UTF_8)
        com.bluetooth.carremote.viewmodel.DebugConsole.injectTx(text, payload, failed = !ok)
        if (!ok) _toast.value = L10n.text("toast_not_connected", SettingsRepo.language.value)
    }

    fun startRecording() {
        recLast = System.currentTimeMillis()
        recSteps.clear()
        _recording.value = true
        _recordCount.value = 0
        _toast.value = L10n.text("toast_record_start", SettingsRepo.language.value)
    }

    /** 停止录制并保存为宏；返回新创建的宏（无步骤时返回 null） */
    fun stopRecording(name: String): Macro? {
        _recording.value = false
        if (recSteps.isEmpty()) { _toast.value = L10n.text("toast_no_steps", SettingsRepo.language.value); return null }
        val macroName = name.ifEmpty { "${L10n.text("macro_word", SettingsRepo.language.value)} ${System.currentTimeMillis() % 10000}" }
        val macro = Macro(MacroRepo.newId(), macroName, recSteps.toList(), System.currentTimeMillis())
        MacroRepo.save(macro)
        val btn = ExtraButton(UUID.randomUUID().toString(), macroName, "", macro.id)
        SettingsRepo.setExtraButtons(SettingsRepo.extraButtons.value + btn)
        _toast.value = String.format(L10n.text("toast_record_done", SettingsRepo.language.value), recSteps.size)
        return macro
    }

    fun cancelRecording() {
        _recording.value = false
        recSteps.clear()
        _toast.value = L10n.text("toast_record_cancel", SettingsRepo.language.value)
    }

    private fun recordStep(text: String) {
        val now = System.currentTimeMillis()
        recSteps.add(MacroStep(now - recLast, text))
        recLast = now
        _recordCount.value = recSteps.size
    }
}
