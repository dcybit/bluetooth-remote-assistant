package com.bluetooth.carremote.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.data.TransportType
import java.util.ArrayDeque
import java.util.UUID

/**
 * BLE 传输：自动发现服务并匹配写/通知特征，适配多种 BLE 串口模块。
 *
 * 关键点：
 * - 连接带超时，避免设备无响应时长期停留在 CONNECTING；
 * - 写队列串行 + 按 MTU 分片，避免多个写请求并发导致 ATT 冲突；
 * - 先启用通知再协商 MTU（部分模块在 MTU 交换期间会丢弃后续 ATT 请求）。
 */
class BleTransport(
    private val context: Context,
    private val adapter: BluetoothAdapter,
    private val callback: TransportCallback,
) : Transport {

    override val type: TransportType = TransportType.BLE

    private val cccUuid = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
    private val connectTimeoutMs = 15_000L
    private val handler = Handler(Looper.getMainLooper())

    private var gatt: BluetoothGatt? = null
    private var resolved: BleUuidResolver.ResolvedCharacteristics? = null
    @Volatile private var mtu = 23
    private val writeQueue = ArrayDeque<ByteArray>()
    @Volatile private var writing = false
    @Volatile private var connectedOnce = false
    @Volatile private var closed = false

    private val connectTimeout = object : Runnable {
        override fun run() {
            if (!connectedOnce && !closed) {
                Log.w(TAG, "BLE 连接超时（${connectTimeoutMs / 1000}s）")
                callback.onState(ConnectionState.FAILED, "BLE 连接超时")
                close()
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connectedOnce = true
                handler.removeCallbacks(connectTimeout)
                callback.onState(ConnectionState.CONNECTING, "正在发现服务…")
                runCatching { g.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                handler.removeCallbacks(connectTimeout)
                if (!connectedOnce) {
                    callback.onState(ConnectionState.FAILED, "BLE 连接失败")
                } else {
                    callback.onState(ConnectionState.DISCONNECTED, "BLE 已断开")
                }
                close()
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val r = BleUuidResolver.resolve(
                g,
                SettingsRepo.customUuidEnabled.value,
                SettingsRepo.customServiceUuid.value,
                SettingsRepo.customWriteUuid.value,
                SettingsRepo.customNotifyUuid.value,
            )
            if (r == null || r.write == null) {
                callback.onState(ConnectionState.FAILED, "未找到可写特征，该模块可能不兼容")
                return
            }
            resolved = r
            // 先启用通知，再协商 MTU：部分模块在 MTU 交换期间会丢弃后续 ATT 请求，
            // 导致写入队列一直阻塞（writeCharacteristic 持续返回 false）
            r.notify?.let { enableNotification(g, it) }
            val requestedMtu = SettingsRepo.bleMtu.value
            if (requestedMtu in 23..512) {
                runCatching { g.requestMtu(requestedMtu) }
            }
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

        override fun onDescriptorWrite(
            g: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) Log.w(TAG, "通知使能失败 status=$status")
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) Log.w(TAG, "写入回调异常 status=$status")
            processNext()
        }
    }

    private fun enableNotification(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
        runCatching { g.setCharacteristicNotification(ch, true) }
        val ccc = ch.getDescriptor(cccUuid) ?: return
        val value = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0)
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        else
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(ccc, value)
            } else {
                @Suppress("DEPRECATION")
                g.writeDescriptor(ccc)
            }
        }
    }

    override fun connect(address: String) {
        closed = false
        connectedOnce = false
        writing = false
        synchronized(writeQueue) { writeQueue.clear() }
        try {
            val device = adapter.getRemoteDevice(address)
            handler.postDelayed(connectTimeout, connectTimeoutMs)
            gatt = device.connectGatt(context, false, gattCallback)
            callback.onState(ConnectionState.CONNECTING, "正在连接 BLE…")
        } catch (e: SecurityException) {
            handler.removeCallbacks(connectTimeout)
            callback.onState(ConnectionState.FAILED, "缺少蓝牙连接权限")
        } catch (e: Exception) {
            handler.removeCallbacks(connectTimeout)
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
        // 依次尝试本服务内的可写特征（部分模块 RX/TX 特征分离，首选特征可能拒写）
        val candidates = mutableListOf<BluetoothGattCharacteristic>()
        r.write?.let { candidates.add(it) }
        r.service.characteristics.forEach {
            if (it.uuid != r.write?.uuid && BleUuidResolver.isWritable(it)) candidates.add(it)
        }
        for (ch in candidates) {
            val preferred = BleUuidResolver.writeTypeFor(ch)
            val types = if (preferred == BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) {
                listOf(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
            } else {
                listOf(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            }
            for (t in types) {
                ch.value = chunk
                ch.writeType = t
                if (runCatching { g.writeCharacteristic(ch) }.getOrDefault(false)) return
            }
        }
        Log.w(TAG, "无可接受写入的特征，丢弃 ${chunk.size} 字节")
        writing = false
    }

    override fun disconnect() {
        try { gatt?.disconnect() } catch (_: Exception) {}
    }

    override fun close() {
        closed = true
        handler.removeCallbacks(connectTimeout)
        synchronized(writeQueue) { writeQueue.clear(); writing = false }
        try { gatt?.close() } catch (_: Exception) {}
        gatt = null
        resolved = null
    }

    companion object {
        private const val TAG = "BleTransport"
    }
}
