package com.bluetooth.carremote.viewmodel

import androidx.lifecycle.ViewModel
import com.bluetooth.carremote.data.DpadConfig
import com.bluetooth.carremote.data.ExtraButton
import com.bluetooth.carremote.data.MacroRepo
import com.bluetooth.carremote.data.ModulePreset
import com.bluetooth.carremote.data.NewLineMode
import com.bluetooth.carremote.data.SettingsRepo
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel : ViewModel() {
    val modulePreset: StateFlow<ModulePreset> = SettingsRepo.modulePreset
    val newLineMode: StateFlow<NewLineMode> = SettingsRepo.newLineMode
    val j1Template = SettingsRepo.joystick1Template
    val j2Template = SettingsRepo.joystick2Template
    val deadzone = SettingsRepo.joystickDeadzone
    val rateMs = SettingsRepo.joystickRateMs
    val dpad1 = SettingsRepo.dpad1
    val dpad2 = SettingsRepo.dpad2
    val extraButtons = SettingsRepo.extraButtons
    val macros = MacroRepo.macros
    val autoReconnect = SettingsRepo.autoReconnect
    val showHex = SettingsRepo.showHex

    fun setModulePreset(v: ModulePreset) = SettingsRepo.setModulePreset(v)
    fun setNewLineMode(v: NewLineMode) = SettingsRepo.setNewLineMode(v)
    fun setJ1Template(v: String) = SettingsRepo.setJoystick1Template(v)
    fun setJ2Template(v: String) = SettingsRepo.setJoystick2Template(v)
    fun setDeadzone(v: Int) = SettingsRepo.setDeadzone(v)
    fun setRateMs(v: Long) = SettingsRepo.setRateMs(v)
    fun setAutoReconnect(v: Boolean) = SettingsRepo.setAutoReconnect(v)
    fun setShowHex(v: Boolean) = SettingsRepo.setShowHex(v)
    fun saveDpad1(cfg: DpadConfig) = SettingsRepo.setDpad1(cfg)
    fun saveDpad2(cfg: DpadConfig) = SettingsRepo.setDpad2(cfg)
    fun setExtraButtons(list: List<ExtraButton>) = SettingsRepo.setExtraButtons(list)
    fun deleteMacro(id: String) = MacroRepo.delete(id)
    fun renameMacro(id: String, name: String) = MacroRepo.rename(id, name)
    fun removeExtraButton(id: String) {
        SettingsRepo.setExtraButtons(SettingsRepo.extraButtons.value.filterNot { it.id == id })
    }
}
