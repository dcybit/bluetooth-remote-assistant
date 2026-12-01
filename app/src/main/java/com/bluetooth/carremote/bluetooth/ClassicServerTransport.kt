package com.bluetooth.carremote.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.data.TransportType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException

/** 简易 SPP 服务端：等待一台设备连入并透传数据（手机作为串口服务端） */
@SuppressLint("MissingPermission")
class ClassicServerTransport(
    private val adapter: BluetoothAdapter,
    private val callback: TransportCallback,
) : Transport {

    override val type: TransportType = TransportType.CLASSIC

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: BluetoothServerSocket? = null
    private var socket: BluetoothSocket? = null
    private var acceptJob: Job? = null
    @Volatile private var closed = false

    override fun connect(address: String) {
        closed = false
        callback.onState(ConnectionState.CONNECTING, "等待客户端连接…")
        acceptJob = scope.launch {
            try {
                serverSocket = adapter.listenUsingRfcommWithServiceRecord(
                    "BluetoothRemoteAssistant",
                    ModuleRegistry.SPP_CLASSIC_UUID,
                )
                // 分段 accept，便于响应 close() 取消
                var accepted: BluetoothSocket? = null
                while (accepted == null && !closed) {
                    accepted = try {
                        serverSocket?.accept(1000)
                    } catch (e: IOException) {
                        null
                    }
                }
                if (closed || accepted == null) {
                    if (!closed) callback.onState(ConnectionState.FAILED, "服务端连接失败")
                    return@launch
                }
                socket = accepted
                callback.onState(ConnectionState.CONNECTED, "服务端已连接")
                val input = accepted.inputStream
                val buffer = ByteArray(4096)
                while (isActive && !closed) {
                    val n = input.read(buffer)
                    if (n <= 0) break
                    callback.onData(buffer.copyOf(n))
                }
            } catch (e: SecurityException) {
                if (!closed) callback.onState(ConnectionState.FAILED, "缺少蓝牙连接权限")
            } catch (e: Exception) {
                if (!closed) callback.onState(ConnectionState.FAILED, e.message ?: "服务端异常")
            } finally {
                if (!closed) callback.onState(ConnectionState.DISCONNECTED, "客户端已断开")
                close()
            }
        }
    }

    override fun write(data: ByteArray): Boolean = try {
        socket?.outputStream?.let { it.write(data); it.flush(); true } ?: false
    } catch (_: Exception) {
        false
    }

    override fun disconnect() {
        close()
    }

    override fun close() {
        closed = true
        acceptJob?.cancel()
        acceptJob = null
        runCatching { socket?.close() }
        runCatching { serverSocket?.close() }
        socket = null
        serverSocket = null
    }
}
