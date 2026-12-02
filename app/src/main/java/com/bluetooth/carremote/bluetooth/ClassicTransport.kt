package com.bluetooth.carremote.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.data.TransportType
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 经典蓝牙 SPP 传输（HC-05 / HC-06 / 部分双模模块）。
 *
 * 连接策略：
 * - 未配对设备先异步触发 createBond()，真正的配对由 socket.connect() 完成；
 * - 依次尝试三种 RFCOMM 建链方式（标准 / insecure / 反射 channel 1），兼容国产模块；
 * - 每次 connect() 带真实超时，避免无限阻塞。
 */
class ClassicTransport(
    private val adapter: BluetoothAdapter,
    private val callback: TransportCallback,
    private val context: Context? = null,
) : Transport {

    override val type: TransportType = TransportType.CLASSIC

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var out: OutputStream? = null
    @Volatile private var running = false
    private var worker: Thread? = null

    companion object {
        private const val TAG = "ClassicTransport"
        private const val SOCKET_CONNECT_TIMEOUT_SEC = 25L
    }

    override fun connect(address: String) {
        running = true
        worker = Thread {
            var connected = false
            try {
                val device = adapter.getRemoteDevice(address)
                runCatching { adapter.cancelDiscovery() }

                when (device.bondState) {
                    BluetoothDevice.BOND_NONE -> ensureBondAsync(device)
                    BluetoothDevice.BOND_BONDING -> {
                        Log.d(TAG, "已在配对中，等待 3s")
                        Thread.sleep(3000)
                    }
                    else -> Unit
                }

                callback.onState(ConnectionState.CONNECTING, "正在建立 SPP 连接…")
                val s = openSocketWithTimeout(device)
                socket = s
                out = s.outputStream
                val input: InputStream = s.inputStream
                callback.onState(ConnectionState.CONNECTED, "SPP 已连接")
                connected = true

                val buf = ByteArray(1024)
                while (running) {
                    val n = try {
                        input.read(buf)
                    } catch (e: IOException) {
                        -1
                    }
                    if (n <= 0) break
                    callback.onData(buf.copyOf(n))
                }
            } catch (e: Exception) {
                // 仅在尚未成功连接时上报失败；已连接后由 finally 上报 DISCONNECTED
                if (!connected) {
                    Log.e(TAG, "经典蓝牙连接失败", e)
                    callback.onState(ConnectionState.FAILED, e.message ?: "连接失败")
                }
            } finally {
                close()
                if (connected) callback.onState(ConnectionState.DISCONNECTED, "连接已断开")
            }
        }.apply { start() }
    }

    /** 异步触发 createBond()（非阻塞），真正配对由 socket.connect() 完成 */
    @SuppressLint("MissingPermission")
    private fun ensureBondAsync(device: BluetoothDevice) {
        runCatching { device.createBond() }
    }

    /** 依次尝试三种 RFCOMM 建链方式，每种带真实超时 */
    @SuppressLint("MissingPermission")
    private fun openSocketWithTimeout(device: BluetoothDevice): BluetoothSocket {
        val factories = listOf<() -> BluetoothSocket>(
            { device.createRfcommSocketToServiceRecord(ModuleRegistry.SPP_CLASSIC_UUID) },
            { device.createInsecureRfcommSocketToServiceRecord(ModuleRegistry.SPP_CLASSIC_UUID) },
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
                Log.d(TAG, "RFCOMM 方式 ${i + 1} 创建 socket 失败: ${e.message}")
                lastError = e
                continue
            }
            Log.d(TAG, "尝试 RFCOMM 方式 ${i + 1} connect()")
            try {
                connectWithTimeout(candidate)
                Log.d(TAG, "RFCOMM 方式 ${i + 1} 连接成功")
                return candidate
            } catch (e: Exception) {
                Log.d(TAG, "RFCOMM 方式 ${i + 1} 连接失败: ${e.javaClass.simpleName}: ${e.message}")
                lastError = e
                runCatching { candidate.close() }
            }
        }
        throw lastError ?: IOException("无法建立 SPP 连接")
    }

    /** 带超时的 socket.connect()，超时抛 TimeoutException */
    @SuppressLint("MissingPermission")
    private fun connectWithTimeout(socket: BluetoothSocket) {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val future = executor.submit { socket.connect() }
            try {
                future.get(SOCKET_CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
            } catch (e: java.util.concurrent.TimeoutException) {
                // socket.connect() 阻塞无法被 interrupt 打断：关闭 socket 使 connect() 抛异常退出，
                // 避免底层线程泄漏
                runCatching { socket.close() }
                throw e
            }
        } finally {
            executor.shutdownNow()
        }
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
}
