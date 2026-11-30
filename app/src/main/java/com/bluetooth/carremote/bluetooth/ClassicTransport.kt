package com.bluetooth.carremote.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.util.Log
import com.bluetooth.carremote.data.ConnectionState
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** 经典蓝牙 SPP 传输（HC-05 / HC-06 / 部分双模模块） */
class ClassicTransport(
    private val adapter: BluetoothAdapter,
    private val callback: TransportCallback,
) : Transport {

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var out: OutputStream? = null
    @Volatile private var running = false
    private var worker: Thread? = null

    override fun connect(address: String) {
        running = true
        worker = Thread {
            try {
                val device = adapter.getRemoteDevice(address)
                runCatching { adapter.cancelDiscovery() }
                callback.onState(ConnectionState.CONNECTING, "正在建立 SPP 连接…")
                val s = openSocket(device)
                s.connect()
                socket = s
                out = s.outputStream
                val input: InputStream = s.inputStream
                callback.onState(ConnectionState.CONNECTED, "SPP 已连接")
                val buf = ByteArray(1024)
                while (running) {
                    val n = try { input.read(buf) } catch (e: IOException) { -1 }
                    if (n <= 0) break
                    callback.onData(buf.copyOf(n))
                }
            } catch (e: Exception) {
                Log.e(TAG, "经典蓝牙连接/读取失败", e)
                callback.onState(ConnectionState.FAILED, e.message ?: "连接失败")
            } finally {
                close()
                if (running) callback.onState(ConnectionState.DISCONNECTED, "连接已断开")
            }
        }.apply { start() }
    }

    /**
     * 依次尝试三种 RFCOMM 建链方式。
     * 部分模块（尤其克隆版 HC-05）在安全连接/SPP UUID 握手失败后，
     * 用 insecure socket 或反射通道可以正常连通，因此逐个回退。
     */
    @SuppressLint("MissingPermission")
    private fun openSocket(device: android.bluetooth.BluetoothDevice): BluetoothSocket {
        val factories = listOf<() -> BluetoothSocket>(
            { device.createRfcommSocketToServiceRecord(BleUuidResolver.SPP_CLASSIC_UUID) },
            { device.createInsecureRfcommSocketToServiceRecord(BleUuidResolver.SPP_CLASSIC_UUID) },
            {
                val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                m.invoke(device, 1) as BluetoothSocket
            },
        )
        var lastError: Exception? = null
        for (i in factories.indices) {
            val candidate = try {
                factories[i]()
            } catch (e: Exception) {
                lastError = e
                continue
            }
            try {
                candidate.connect()
                return candidate
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "RFCOMM 建链方式 ${i + 1} 失败", e)
                runCatching { candidate.close() }
            }
        }
        throw lastError ?: IOException("无法建立 SPP 连接")
    }

    override fun write(data: ByteArray): Boolean {
        val o = out ?: return false
        return try {
            synchronized(this) { o.write(data); o.flush() }
            true
        } catch (e: IOException) {
            Log.e(TAG, "写入失败", e)
            false
        }
    }

    override fun disconnect() {
        running = false
        close()
    }

    override fun close() {
        running = false
        try { out?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        out = null
        socket = null
    }

    companion object { private const val TAG = "ClassicTransport" }
}
