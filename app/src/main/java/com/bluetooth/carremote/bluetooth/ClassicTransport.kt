package com.bluetooth.carremote.bluetooth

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
                var s = try {
                    device.createRfcommSocketToServiceRecord(BleUuidResolver.SPP_CLASSIC_UUID)
                } catch (e: Exception) {
                    Log.w(TAG, "createRfcommSocketToServiceRecord 失败，尝试反射 fallback", e)
                    try {
                        @Suppress("UNCHECKED_CAST")
                        val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                        m.invoke(device, 1) as BluetoothSocket
                    } catch (e2: Exception) {
                        throw e2
                    }
                }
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
