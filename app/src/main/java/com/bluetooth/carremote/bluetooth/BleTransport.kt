package com.bluetooth.carremote.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.util.Log
import com.bluetooth.carremote.data.ConnectionState
import java.util.ArrayDeque
import java.util.UUID

/** BLE 传输：自动发现服务并匹配写/通知特征，适配多种 BLE 串口模块 */
class BleTransport(
    private val context: Context,
    private val adapter: BluetoothAdapter,
    private val callback: TransportCallback,
) : Transport {

    private val cccUuid = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
    private var gatt: BluetoothGatt? = null
    private var resolved: BleUuidResolver.ResolvedCharacteristics? = null
    private var mtu = 23
    private val writeQueue = ArrayDeque<ByteArray>()
    @Volatile private var writing = false
    @Volatile private var connectedOnce = false
    @Volatile private var closed = false

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connectedOnce = true
                callback.onState(ConnectionState.CONNECTING, "正在发现服务…")
                runCatching { g.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (!connectedOnce) {
                    callback.onState(ConnectionState.FAILED, "BLE 连接失败")
                } else {
                    callback.onState(ConnectionState.DISCONNECTED, "BLE 已断开")
                }
                close()
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val r = BleUuidResolver.resolve(g)
            if (r == null || r.write == null) {
                callback.onState(ConnectionState.FAILED, "未找到可写特征，该模块可能不兼容")
                return
            }
            resolved = r
            // 请求更大 MTU
            runCatching { g.requestMtu(247) }
            // 启用通知
            r.notify?.let { enableNotification(g, it) }
            callback.onState(ConnectionState.CONNECTED, "已连接：${r.profileName}")
        }

        override fun onMtuChanged(g: BluetoothGatt, mtuV: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) mtu = mtuV
        }

        @Deprecated("旧回调，兼容低版本")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: return
            callback.onData(value)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            callback.onData(value)
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            processNext()
        }
    }

    private fun enableNotification(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
        runCatching { g.setCharacteristicNotification(ch, true) }
        val ccc = ch.getDescriptor(cccUuid)
        if (ccc != null) {
            ccc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeDescriptor(ccc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(ccc)
                }
            }
        }
    }

    override fun connect(address: String) {
        closed = false
        connectedOnce = false
        try {
            val device = adapter.getRemoteDevice(address)
            gatt = device.connectGatt(context, false, gattCallback)
            callback.onState(ConnectionState.CONNECTING, "正在连接 BLE…")
        } catch (e: SecurityException) {
            callback.onState(ConnectionState.FAILED, "缺少蓝牙连接权限")
        } catch (e: Exception) {
            callback.onState(ConnectionState.FAILED, e.message ?: "BLE 连接异常")
        }
    }

    override fun write(data: ByteArray): Boolean {
        val r = resolved ?: return false
        val chunkSize = (mtu - 3).coerceAtLeast(20)
        synchronized(writeQueue) {
            var off = 0
            while (off < data.size) {
                val end = (off + chunkSize).coerceAtMost(data.size)
                writeQueue.addLast(data.copyOfRange(off, end))
                off = end
            }
            if (!writing) {
                writing = true
                processNext()
            }
        }
        return true
    }

    private fun processNext() {
        val g = gatt
        val r = resolved
        val chunk = synchronized(writeQueue) { writeQueue.pollFirst() }
        if (chunk == null || g == null || r == null) {
            writing = false
            return
        }
        val ch = r.write ?: run { writing = false; return }
        ch.value = chunk
        ch.writeType = BleUuidResolver.writeTypeFor(ch)
        try {
            g.writeCharacteristic(ch)
        } catch (e: Exception) {
            Log.e(TAG, "writeCharacteristic 失败", e)
            writing = false
        }
    }

    override fun disconnect() {
        try { gatt?.disconnect() } catch (_: Exception) {}
    }

    override fun close() {
        closed = true
        synchronized(writeQueue) { writeQueue.clear(); writing = false }
        try { gatt?.close() } catch (_: Exception) {}
        gatt = null
        resolved = null
    }

    companion object {
        private const val TAG = "BleTransport"
        fun getAdapter(context: Context): BluetoothAdapter? =
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }
}
