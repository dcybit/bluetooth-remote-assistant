package com.bluetooth.carremote.viewmodel

import androidx.lifecycle.ViewModel
import com.bluetooth.carremote.bluetooth.BluetoothManager
import com.bluetooth.carremote.data.BleDeviceInfo
import com.bluetooth.carremote.data.ConnectionState
import kotlinx.coroutines.flow.StateFlow

class BluetoothViewModel : ViewModel() {
    val devices: StateFlow<List<BleDeviceInfo>> = BluetoothManager.devices
    val scanning: StateFlow<Boolean> = BluetoothManager.scanning
    val state: StateFlow<ConnectionState> = BluetoothManager.state
    val connectedName: StateFlow<String> = BluetoothManager.connectedName
    val connectedAddress: StateFlow<String> = BluetoothManager.connectedAddress
    val bluetoothEnabled: StateFlow<Boolean> = BluetoothManager.bluetoothEnabled
    val serverMode: StateFlow<Boolean> = BluetoothManager.serverMode
    val logs = BluetoothManager.logs

    fun isBluetoothEnabled(): Boolean = BluetoothManager.isBluetoothEnabled()
    fun hasScanPermission(): Boolean = BluetoothManager.hasScanPermission()
    fun requiredPermissions(): Array<String> = BluetoothManager.requiredPermissions()
    fun bondedDevices(): List<BleDeviceInfo> = BluetoothManager.bondedDevices()

    fun startScan() = BluetoothManager.startScan()
    fun stopScan() = BluetoothManager.stopScan()
    fun connect(device: BleDeviceInfo) = BluetoothManager.connect(device)
    fun connectByAddress(address: String) = BluetoothManager.connectByAddress(address)
    fun isValidMacAddress(address: String): Boolean = BluetoothManager.isValidMacAddress(address)
    fun disconnect() = BluetoothManager.disconnect()
    fun startServer() = BluetoothManager.startServer()
    fun stopServer() = BluetoothManager.stopServer()
    fun isServerMode(): Boolean = BluetoothManager.isServerMode()
}
