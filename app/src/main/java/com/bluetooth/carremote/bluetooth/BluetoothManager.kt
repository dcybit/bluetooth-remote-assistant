package com.bluetooth.carremote.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.bluetooth.carremote.data.BleDeviceInfo
import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.data.ModulePreset
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.data.TransportType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** 蓝牙统一管理器：经典 SPP + BLE，自动适配多模块 */
object BluetoothManager : TransportCallback {

    private lateinit var appContext: Context
    private var adapter: BluetoothAdapter? = null

    private val _devices = MutableStateFlow<List<BleDeviceInfo>>(emptyList())
    val devices: StateFlow<List<BleDeviceInfo>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _connectedName = MutableStateFlow("")
    val connectedName: StateFlow<String> = _connectedName.asStateFlow()

    private val _logs = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val logs: SharedFlow<String> = _logs.asSharedFlow()

    private val _receivedLines = MutableSharedFlow<String>(extraBufferCapacity = 256)
    val receivedLines: SharedFlow<String> = _receivedLines.asSharedFlow()

    private val _rawReceived = MutableSharedFlow<String>(extraBufferCapacity = 256)
    val rawReceived: SharedFlow<String> = _rawReceived.asSharedFlow()

    private var currentTransport: Transport? = null
    private var pendingAddress: String? = null
    private var pendingName: String = ""
    private var triedFallback = false
    private var forceTransport: TransportType = TransportType.UNKNOWN
    private val lineBuffer = StringBuilder()

    private val deviceMap = LinkedHashMap<String, BleDeviceInfo>()

    fun init(context: Context) {
        appContext = context.applicationContext
        adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true
    fun getAdapter(): BluetoothAdapter? = adapter

    // ---------------- 权限 ----------------
    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }
    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    fun requiredPermissions(): Array<String> {
        val list = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_SCAN)
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            list.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return list.toTypedArray()
    }

    // ---------------- 设备列表 ----------------
    @SuppressLint("MissingPermission")
    fun bondedDevices(): List<BleDeviceInfo> {
        val a = adapter ?: return emptyList()
        if (!hasConnectPermission()) return emptyList()
        return runCatching {
            a.bondedDevices.map { it.toInfo(bonded = true) }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toInfo(bonded: Boolean = false, rssi: Int = 0): BleDeviceInfo {
        val t = when (type) {
            BluetoothDevice.DEVICE_TYPE_CLASSIC -> TransportType.CLASSIC
            BluetoothDevice.DEVICE_TYPE_LE -> TransportType.BLE
            BluetoothDevice.DEVICE_TYPE_DUAL -> TransportType.BLE
            else -> TransportType.UNKNOWN
        }
        val nm = runCatching { name }.getOrDefault("") ?: ""
        return BleDeviceInfo(nm.ifEmpty { "(未知设备)" }, address, t, rssi, bonded)
    }

    // ---------------- 扫描 ----------------
    private var classicReceiverRegistered = false
    private val classicReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val dev = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
                    val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
                    addDevice(dev.toInfo(rssi = rssi))
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    log("经典扫描结束")
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val dev = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    if (bondState == BluetoothDevice.BOND_BONDED) addDevice(dev.toInfo(bonded = true))
                }
            }
        }
    }

    private val leScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            result?.device?.let { addDevice(it.toInfo(rssi = result.rssi)) }
        }
        override fun onBatchScanResults(results: MutableList<ScanResult>?) {
            results?.forEach { it.device?.let { d -> addDevice(d.toInfo(rssi = it.rssi)) } }
        }
        override fun onScanFailed(errorCode: Int) {
            log("BLE 扫描失败: $errorCode")
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val a = adapter ?: run { log("设备不支持蓝牙"); return }
        if (!hasScanPermission()) { log("缺少扫描权限"); return }
        deviceMap.clear()
        _devices.value = emptyList()
        // 已配对设备先填入
        bondedDevices().forEach { addDevice(it) }
        _scanning.value = true
        // 经典
        runCatching {
            if (!classicReceiverRegistered) {
                val f = IntentFilter().apply {
                    addAction(BluetoothDevice.ACTION_FOUND)
                    addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                    addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                    addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                }
                ContextCompat.registerReceiver(appContext, classicReceiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
                classicReceiverRegistered = true
            }
            a.startDiscovery()
            log("开始扫描（经典+BLE）…")
        }.onFailure { log("经典扫描启动失败: ${it.message}") }
        // BLE
        runCatching {
            val scanner = a.bluetoothLeScanner
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            scanner?.startScan(null, settings, leScanCallback)
        }.onFailure { log("BLE 扫描启动失败: ${it.message}") }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val a = adapter ?: return
        runCatching { a.cancelDiscovery() }
        runCatching { a.bluetoothLeScanner?.stopScan(leScanCallback) }
        _scanning.value = false
        if (classicReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(classicReceiver) }
            classicReceiverRegistered = false
        }
    }

    private fun addDevice(info: BleDeviceInfo) {
        val existing = deviceMap[info.address]
        if (existing == null) {
            deviceMap[info.address] = info
        } else {
            // 合并更完整的信息
            val merged = existing.copy(
                name = info.name.ifEmpty { existing.name },
                transport = if (existing.transport == TransportType.UNKNOWN) info.transport else existing.transport,
                rssi = if (info.rssi != 0) info.rssi else existing.rssi,
                bonded = existing.bonded || info.bonded,
            )
            deviceMap[info.address] = merged
        }
        _devices.value = deviceMap.values.sortedWith(compareByDescending<BleDeviceInfo> { it.bonded }.thenByDescending { it.rssi })
    }

    // ---------------- 连接 ----------------
    fun connect(device: BleDeviceInfo) {
        disconnect()
        pendingAddress = device.address
        pendingName = device.name
        triedFallback = false
        forceTransport = TransportType.UNKNOWN
        _connectedName.value = device.name
        val type = decideTransport(device)
        when (type) {
            TransportType.BLE -> connectBle(device.address)
            TransportType.CLASSIC -> connectClassic(device.address)
            TransportType.UNKNOWN -> {
                // 自动：先 BLE，失败回退经典
                forceTransport = TransportType.UNKNOWN
                connectBle(device.address)
            }
        }
    }

    private fun decideTransport(device: BleDeviceInfo): TransportType {
        val preset = SettingsRepo.modulePreset.value
        return when {
            preset.transport != TransportType.UNKNOWN -> preset.transport
            device.transport != TransportType.UNKNOWN -> device.transport
            else -> TransportType.UNKNOWN
        }
    }

    private fun connectBle(address: String) {
        val a = adapter ?: return
        currentTransport = BleTransport(appContext, a, this)
        currentTransport?.connect(address)
    }
    private fun connectClassic(address: String) {
        val a = adapter ?: return
        currentTransport = ClassicTransport(a, this)
        currentTransport?.connect(address)
    }

    fun disconnect() {
        stopScan()
        currentTransport?.disconnect()
        currentTransport?.close()
        currentTransport = null
        if (_state.value != ConnectionState.DISCONNECTED) {
            _state.value = ConnectionState.DISCONNECTED
        }
        lineBuffer.clear()
    }

    fun release() {
        stopScan()
        disconnect()
    }

    // ---------------- TransportCallback ----------------
    override fun onState(state: ConnectionState, msg: String?) {
        msg?.let { log(it) }
        _state.value = state
        when (state) {
            ConnectionState.CONNECTED -> {
                triedFallback = false
            }
            ConnectionState.FAILED -> {
                // 自动模式回退：BLE 失败后尝试经典
                if (!triedFallback && forceTransport == TransportType.UNKNOWN && currentTransport is BleTransport) {
                    triedFallback = true
                    log("BLE 失败，尝试经典 SPP…")
                    currentTransport?.close()
                    connectClassic(pendingAddress ?: return)
                    return
                }
                _connectedName.value = ""
            }
            ConnectionState.DISCONNECTED -> {
                if (!triedFallback) _connectedName.value = ""
            }
            else -> {}
        }
    }

    override fun onData(data: ByteArray) {
        val text = String(data, Charsets.UTF_8)
        _rawReceived.tryEmit(text)
        lineBuffer.append(text)
        while (true) {
            val idx = lineBuffer.indexOf('\n')
            if (idx < 0) break
            val line = lineBuffer.substring(0, idx).trimEnd('\r')
            lineBuffer.delete(0, idx + 1)
            _receivedLines.tryEmit(line)
        }
    }

    // ---------------- 发送 ----------------
    fun isConnected(): Boolean = _state.value == ConnectionState.CONNECTED

    fun send(text: String): Boolean {
        if (!isConnected()) { log("未连接，发送失败"); return false }
        val suffix = SettingsRepo.newLineMode.value.suffix
        val data = (text + suffix).toByteArray(Charsets.UTF_8)
        val ok = currentTransport?.write(data) == true
        if (!ok) log("发送失败")
        return ok
    }

    fun sendRaw(data: ByteArray): Boolean {
        if (!isConnected()) return false
        return currentTransport?.write(data) == true
    }

    private fun log(s: String) {
        Log.d("BluetoothManager", s)
        _logs.tryEmit(s)
    }
}
