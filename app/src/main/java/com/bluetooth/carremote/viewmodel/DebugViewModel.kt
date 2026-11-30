package com.bluetooth.carremote.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bluetooth.carremote.bluetooth.BluetoothManager
import com.bluetooth.carremote.data.SettingsRepo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DebugViewModel : ViewModel() {

    private val _messages = MutableStateFlow<List<String>>(emptyList())
    val messages: StateFlow<List<String>> = _messages.asStateFlow()

    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()

    val state = BluetoothManager.state
    val connectedName = BluetoothManager.connectedName
    val showHex = SettingsRepo.showHex

    private val maxLines = 500

    init {
        viewModelScope.launch {
            BluetoothManager.receivedLines.collect { line -> append("← $line") }
        }
        viewModelScope.launch {
            BluetoothManager.logs.collect { append("[系统] $it") }
        }
    }

    fun onInputChange(v: String) { _input.value = v }

    fun send() {
        val text = _input.value
        if (text.isEmpty()) return
        val ok = BluetoothManager.send(text)
        append("→ $text" + if (!ok) "  (未连接)" else "")
    }

    fun sendQuick(cmd: String) {
        BluetoothManager.send(cmd)
        append("→ $cmd")
    }

    fun clear() { _messages.value = emptyList() }

    fun toggleHex() { SettingsRepo.setShowHex(!SettingsRepo.showHex.value) }

    private fun append(line: String) {
        val cur = _messages.value.toMutableList()
        cur.add(line)
        if (cur.size > maxLines) cur.subList(0, cur.size - maxLines).clear()
        _messages.value = cur
    }
}
