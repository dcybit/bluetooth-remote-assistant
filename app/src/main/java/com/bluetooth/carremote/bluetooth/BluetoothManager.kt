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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

    /** 原始字节流：调试页自行分帧/解码，避免分片导致的乱码与丢行 */
    private val _rawData = MutableSharedFlow<ByteArray>(extraBufferCapacity = 256)
    val rawData: SharedFlow<ByteArray> = _rawData.asSharedFlow()

    private var currentTransport: Transport? = null
    private var pendingAddress: String? = null
    private var pendingName: String = ""
    private var triedFallback = false
    private var forceTransport: TransportType = TransportType.UNKNOWN
    private val lineBuffer = StringBuilder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var reconnectJob: Job? = null
    private var reconnectAddress: String? = null
    private var reconnectAttempt = 0
    private var allowCrossFallback = true

    private val deviceMap = LinkedHashMap<String, BleDeviceInfo>()

    fun init(context: Context) {
        appContext = context.applicationContext
        adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true
    fun getAdapter(): BluetoothAdapter? = adapter

    /** MAC 地址校验：形如 3C:26:BE:AF:C1:D2，兼容冒号 / 短横线分隔 */
    private val MAC_REGEX = Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$")
    fun isValidMacAddress(address: String): Boolean = MAC_REGEX.matches(address.trim().uppercase())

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
        val nm = runCatching { name }.getOrDefault("") ?: ""
        // 双模设备（DUAL）交给名称/历史/连接时自适应，避免直接判为 BLE 导致经典模块连接失败
        val byType = when (type) {
            BluetoothDevice.DEVICE_TYPE_CLASSIC -> TransportType.CLASSIC
            BluetoothDevice.DEVICE_TYPE_LE -> TransportType.BLE
            BluetoothDevice.DEVICE_TYPE_DUAL -> TransportType.UNKNOWN
            else -> TransportType.UNKNOWN
        }
        val hinted = nameTransportHint(nm)
        val t = if (hinted != TransportType.UNKNOWN) hinted else byType
        return BleDeviceInfo(nm.ifEmpty { "(未知设备)" }, address, t, rssi, bonded)
    }

    /** 依据设备名推断传输类型（常见串口模块命名规律） */
    private fun nameTransportHint(name: String): TransportType {
        val n = name.uppercase()
        if (n.isBlank()) return TransportType.UNKNOWN
        val bleKeys = listOf("HM-10", "HM10", "HC-08", "HC08", "JDY", "AT-09", "AT09", "CC2541", "CC41", "NUS", "BLE", "MLT-BT05")
        val classicKeys = listOf("HC-05", "HC05", "HC-06", "HC06", "SPP", "OBD", "ELM327", "BT-", "BLUETOOTH")
        return when {
            bleKeys.any { n.contains(it) } -> TransportType.BLE
            classicKeys.any { n.contains(it) } -> TransportType.CLASSIC
            else -> TransportType.UNKNOWN
        }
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
        val merged = if (existing == null) {
            info
        } else {
            existing.copy(
                name = if (info.name.isNotBlank() && info.name != "(未知设备)") info.name else existing.name,
                transport = mergeTransport(existing.transport, info),
                rssi = if (info.rssi != 0) info.rssi else existing.rssi,
                bonded = existing.bonded || info.bonded,
            )
        }
        if (merged == existing) return
        deviceMap[info.address] = merged
        publishDevices()
    }

    /** 传输类型合并：已有明确结论 > 名称推断 > 本次扫描结果 */
    private fun mergeTransport(current: TransportType, info: BleDeviceInfo): TransportType = when {
        current != TransportType.UNKNOWN -> current
        else -> {
            val hinted = nameTransportHint(info.name)
            if (hinted != TransportType.UNKNOWN) hinted else info.transport
        }
    }

    /**
     * 稳定排序：已配对优先 → 已知设备优先（名称为“未知设备”的排后）→ 名称 → 地址。
     * 不按 RSSI 实时排序，避免扫描过程中列表反复跳动。
     */
    private fun publishDevices() {
        val sorted = deviceMap.values.sortedWith(
            compareByDescending<BleDeviceInfo> { it.bonded }
                .thenBy { it.name == "(未知设备)" }
                .thenBy { it.name.lowercase() }
                .thenBy { it.address }
        )
        if (sorted != _devices.value) _devices.value = sorted
    }

    // ---------------- 连接 ----------------
    fun connect(device: BleDeviceInfo) {
        SettingsRepo.rememberDeviceName(device.address, device.name)
        cancelReconnect()
        reconnectAddress = device.address
        reconnectAttempt = 0
        allowCrossFallback = true
        startConnect(device)
    }

    /** 真正发起连接：自动重连复用此方法，保留退避次数与目标地址 */
    private fun startConnect(device: BleDeviceInfo, forced: TransportType = TransportType.UNKNOWN) {
        disconnectTransport()
        pendingAddress = device.address
        pendingName = device.name
        triedFallback = false
        forceTransport = forced
        _connectedName.value = device.name
        when (if (forced != TransportType.UNKNOWN) forced else decideTransport(device)) {
            TransportType.BLE -> connectBle(device.address)
            TransportType.CLASSIC -> connectClassic(device.address)
            else -> {
                // 自动：先 BLE，失败回退经典
                connectBle(device.address)
            }
        }
    }

    /** 设备名解析优先级：扫描广播名 > 系统缓存名 > 用户别名 > MAC */
    @SuppressLint("MissingPermission")
    private fun resolveDeviceName(address: String): String {
        val scanned = _devices.value.firstOrNull { it.address == address }?.name.orEmpty()
        val remote = runCatching { adapter?.getRemoteDevice(address)?.name }.getOrNull().orEmpty()
        val cached = SettingsRepo.deviceNames.value[address].orEmpty()
        val alias = SettingsRepo.favoriteDevices.value[address].orEmpty()
        return listOf(scanned, remote, cached, alias).firstOrNull { it.isNotBlank() } ?: address
    }

    /**
     * 手动按 MAC 地址直连：扫描列表不可见时（如部分 HC-05 模块）可直接连接。
     * 传输类型留 UNKNOWN，由 decideTransport 结合历史 hint / 名称自动探测。
     */
    @SuppressLint("MissingPermission")
    fun connectByAddress(address: String) {
        val a = adapter ?: run { log("设备不支持蓝牙"); return }
        val addr = address.trim().uppercase()
        if (!isValidMacAddress(addr)) {
            log("MAC 格式不正确: $address")
            return
        }
        if (!isBluetoothEnabled()) {
            log("蓝牙未开启，无法连接")
            return
        }
        val name = resolveDeviceName(addr)
        cancelReconnect()
        reconnectAddress = addr
        reconnectAttempt = 0
        allowCrossFallback = true
        startConnect(BleDeviceInfo(name = name, address = addr, transport = TransportType.UNKNOWN, rssi = 0, bonded = false))
    }

    /** 本机作为 SPP 服务端，等待客户端连入（同一时间支持一个客户端） */
    fun startServer() {
        val a = adapter ?: run { log("设备不支持蓝牙"); return }
        if (!isBluetoothEnabled()) { log("蓝牙未开启，无法启动服务端"); return }
        cancelReconnect()
        reconnectAddress = null
        disconnectTransport()
        _connectedName.value = "SPP 服务端"
        currentTransport = ClassicServerTransport(a, this)
        currentTransport?.connect("")
    }

    fun stopServer() = disconnect()

    private fun cancelReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
    }

    /** 开关打开时按 2/4/8… 秒退避重连，最长 30 秒；手动断开或切换设备会取消 */
    private fun scheduleReconnect() {
        val address = reconnectAddress ?: return
        if (!SettingsRepo.autoReconnect.value) return
        if (reconnectJob?.isActive == true) return
        val attempt = reconnectAttempt++
        val delayMs = minOf(2000L * (1L shl minOf(attempt, 4)), 30_000L)
        log("连接断开，${delayMs / 1000} 秒后自动重连…")
        reconnectJob = scope.launch {
            delay(delayMs)
            if (!SettingsRepo.autoReconnect.value || reconnectAddress != address) return@launch
            val name = resolveDeviceName(address)
            val lastTransport = SettingsRepo.transportHint(address) ?: TransportType.UNKNOWN
            allowCrossFallback = false
            startConnect(
                BleDeviceInfo(name = name, address = address, transport = TransportType.UNKNOWN, rssi = 0, bonded = false),
                forced = lastTransport,
            )
        }
    }

    private fun decideTransport(device: BleDeviceInfo): TransportType {
        val preset = SettingsRepo.modulePreset.value
        if (preset.transport != TransportType.UNKNOWN) return preset.transport
        // 名称特征优先：避免陈旧的历史记录把 HC-05 误判为 BLE 后反复断连重连
        val hinted = nameTransportHint(device.name)
        if (hinted != TransportType.UNKNOWN) return hinted
        SettingsRepo.transportHint(device.address)?.let { return it }
        return device.transport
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

    /** 用户主动断开：取消自动重连并清除目标设备 */
    fun disconnect() {
        cancelReconnect()
        reconnectAddress = null
        reconnectAttempt = 0
        disconnectTransport()
    }

    private fun disconnectTransport() {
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
        disconnect()
    }

    // ---------------- TransportCallback ----------------
    override fun onState(state: ConnectionState, msg: String?) {
        msg?.let { log(it) }
        _state.value = state
        when (state) {
            ConnectionState.CONNECTED -> {
                triedFallback = false
                cancelReconnect()
                reconnectAttempt = 0
                // 记录实际成功的方式，供下次连接直接复用
                val used = when (currentTransport) {
                    is BleTransport -> TransportType.BLE
                    is ClassicTransport -> TransportType.CLASSIC
                    else -> TransportType.UNKNOWN
                }
                pendingAddress?.let { SettingsRepo.setTransportHint(it, used) }
            }
            ConnectionState.FAILED -> {
                // 用户主动连接时双向回退一次；自动重连不跨类型，避免反复切换
                if (!triedFallback && forceTransport == TransportType.UNKNOWN && allowCrossFallback) {
                    triedFallback = true
                    when (currentTransport) {
                        is BleTransport -> {
                            log("BLE 连接失败，尝试经典 SPP…")
                            currentTransport?.close()
                            connectClassic(pendingAddress ?: return)
                        }
                        is ClassicTransport -> {
                            log("经典 SPP 失败，尝试 BLE…")
                            currentTransport?.close()
                            connectBle(pendingAddress ?: return)
                        }
                        else -> _connectedName.value = ""
                    }
                    return
                }
                _connectedName.value = ""
                scheduleReconnect()
            }
            ConnectionState.DISCONNECTED -> {
                if (!triedFallback) {
                    _connectedName.value = ""
                    scheduleReconnect()
                }
            }
            else -> {}
        }
    }

    override fun onData(data: ByteArray) {
        _rawData.tryEmit(data)
        val text = String(data, SettingsRepo.textEncoding.value.charset)
        _rawReceived.tryEmit(text)
        lineBuffer.append(text)
        while (true) {
            val idx = lineBuffer.indexOf('\n')
            if (idx < 0) break
            val line = lineBuffer.substring(0, idx).trimEnd('\r')
            lineBuffer.delete(0, idx + 1)
            _receivedLines.tryEmit(line)
        }
        // 无换行模块（如部分 BLE 透传）不设上限会无限增长，超出后按一段数据输出
        if (lineBuffer.length > 4096) {
            _receivedLines.tryEmit(lineBuffer.toString())
            lineBuffer.clear()
        }
    }

    // ---------------- 发送 ----------------
    fun isConnected(): Boolean = _state.value == ConnectionState.CONNECTED

    fun send(text: String): Boolean {
        if (!isConnected()) { log("未连接，发送失败"); return false }
        val suffix = SettingsRepo.newLineMode.value.suffix
        val data = (text + suffix).toByteArray(SettingsRepo.textEncoding.value.charset)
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
