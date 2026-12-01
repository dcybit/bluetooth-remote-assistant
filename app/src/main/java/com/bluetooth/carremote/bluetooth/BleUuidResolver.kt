package com.bluetooth.carremote.bluetooth

import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattService
import java.util.UUID

/**
 * BLE 串口模块 UUID 解析与自动适配。
 * 覆盖常见模块：HM-10/CC2541/AT-09、HC-08、JDY-31/33（FFE0/FFE1），
 * Nordic UART Service，以及通用兜底（遍历第一个可写/可通知特征）。
 */
object BleUuidResolver {

    /** 将 16 位 UUID 补全为标准 128 位 */
    fun fromShort(hex16: String): UUID =
        UUID.fromString("0000${hex16.uppercase()}-0000-1000-8000-00805F9B34FB")

    val SPP_CLASSIC_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    // 常见 BLE 串口模块服务/特征
    val SVC_FFE0 = fromShort("FFE0")
    val CHR_FFE1 = fromShort("FFE1") // HM-10/HC-08/JDY-31: 同特征可写可通知
    val CHR_FFE2 = fromShort("FFE2")

    val SVC_FFB0 = fromShort("FFB0")
    val CHR_FFB2 = fromShort("FFB2")
    val CHR_FFB3 = fromShort("FFB3")

    // Nordic UART Service
    val SVC_NUS = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    val CHR_NUS_RX = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E") // 写入
    val CHR_NUS_TX = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E") // 通知

    // TI CC254x 简单串口
    val SVC_FFE0_ALT = fromShort("FFE0")

    data class ResolvedCharacteristics(
        val service: BluetoothGattService,
        val write: BluetoothGattCharacteristic?,
        val notify: BluetoothGattCharacteristic?,
        val profileName: String,
    ) {
        val usable: Boolean get() = write != null
    }

    data class Profile(
        val name: String,
        val service: UUID,
        val write: UUID,
        val notify: UUID,
    )

    val PROFILES = listOf(
        Profile("HM-10/HC-08/JDY (FFE0/FFE1)", SVC_FFE0, CHR_FFE1, CHR_FFE1),
        Profile("FFE0/FFE2", SVC_FFE0, CHR_FFE2, CHR_FFE1),
        Profile("JDY-23/24 (FFB0)", SVC_FFB0, CHR_FFB2, CHR_FFB3),
        Profile("Nordic UART", SVC_NUS, CHR_NUS_RX, CHR_NUS_TX),
    )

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

    private fun parseUuid(text: String): UUID? = runCatching {
        val v = text.trim().removePrefix("0x")
        if (v.length == 4) fromShort(v) else UUID.fromString(v)
    }.getOrNull()

    /** 在已发现服务的 GATT 中解析可用的写/通知特征 */
    fun resolve(gatt: BluetoothGatt): ResolvedCharacteristics? {
        val services = gatt.services ?: return null
        // 1) 按预设匹配
        for (profile in PROFILES) {
            val svc = services.firstOrNull { it.uuid == profile.service } ?: continue
            val write = svc.getCharacteristic(profile.write)
            val notify = svc.getCharacteristic(profile.notify)
            if (write != null) {
                return ResolvedCharacteristics(svc, write, notify ?: write, profile.name)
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

    private fun isNotifiable(ch: BluetoothGattCharacteristic): Boolean {
        val props = ch.properties
        return (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
            (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
    }

    /** 选择写特征的写入类型 */
    fun writeTypeFor(ch: BluetoothGattCharacteristic): Int {
        val props = ch.properties
        return if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        else
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
    }
}
