package com.bluetooth.carremote.bluetooth

import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattService
import java.util.UUID

/**
 * BLE 串口模块服务/特征解析。
 * 基于 [ModuleRegistry] 的 BLE 档案按序匹配；未命中时通用兜底（首个可写 + 可通知特征）。
 */
object BleUuidResolver {

    data class ResolvedCharacteristics(
        val service: BluetoothGattService,
        val write: BluetoothGattCharacteristic?,
        val notify: BluetoothGattCharacteristic?,
        val profileName: String,
    ) {
        val usable: Boolean get() = write != null
    }

    /** 自定义 UUID 优先；为空或非法时回退自动识别 */
    fun resolve(
        gatt: BluetoothGatt,
        customEnabled: Boolean,
        serviceUuid: String,
        writeUuid: String,
        notifyUuid: String,
    ): ResolvedCharacteristics? {
        if (customEnabled && serviceUuid.isNotBlank() && writeUuid.isNotBlank()) {
            val svcUuid = parseUuid(serviceUuid)
            val wrUuid = parseUuid(writeUuid)
            val ntUuid = parseUuid(notifyUuid)
            val svc = gatt.services?.firstOrNull { it.uuid == svcUuid }
            val write = svc?.getCharacteristic(wrUuid)
            if (svc != null && write != null) {
                val notify = if (ntUuid != null) svc.getCharacteristic(ntUuid) else null
                return ResolvedCharacteristics(svc, write, notify ?: write, "自定义 UUID")
            }
        }
        return resolve(gatt)
    }

    /** 在已发现服务的 GATT 中解析可用的写/通知特征 */
    fun resolve(gatt: BluetoothGatt): ResolvedCharacteristics? {
        val services = gatt.services ?: return null
        // 1) 按已知 BLE 模块档案匹配（FFE0/FFE1、FFB0、NUS…）
        for (profile in ModuleRegistry.BLE_PROFILES) {
            val svcUuid = profile.bleService ?: continue
            val writeUuid = profile.bleWrite ?: continue
            val svc = services.firstOrNull { it.uuid == svcUuid } ?: continue
            val write = svc.getCharacteristic(writeUuid)
            if (write != null) {
                val notify = profile.bleNotify?.let { svc.getCharacteristic(it) } ?: write
                return ResolvedCharacteristics(svc, write, notify, profile.displayName)
            }
        }
        // 2) 通用兜底：遍历找第一个可写特征 + 第一个可通知特征
        for (svc in services) {
            for (ch in svc.characteristics) {
                if (isWritable(ch)) {
                    val notify = svc.characteristics.firstOrNull { isNotifiable(it) } ?: ch
                    return ResolvedCharacteristics(svc, ch, notify, "通用BLE(${svc.uuid})")
                }
            }
        }
        for (svc in services) {
            val notify = svc.characteristics.firstOrNull { isNotifiable(it) }
            if (notify != null) return ResolvedCharacteristics(svc, null, notify, "通用BLE-只读(${svc.uuid})")
        }
        return null
    }

    fun isWritable(ch: BluetoothGattCharacteristic): Boolean {
        val props = ch.properties
        return (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
            (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
    }

    /** 选择写特征的写入类型 */
    fun writeTypeFor(ch: BluetoothGattCharacteristic): Int {
        val props = ch.properties
        return if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        else
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
    }

    private fun parseUuid(text: String): UUID? = runCatching {
        val v = text.trim().removePrefix("0x")
        if (v.length == 4) ModuleRegistry.fromShort(v) else UUID.fromString(v)
    }.getOrNull()

    private fun isNotifiable(ch: BluetoothGattCharacteristic): Boolean {
        val props = ch.properties
        return (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
            (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
    }
}
