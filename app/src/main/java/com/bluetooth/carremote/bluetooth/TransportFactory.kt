package com.bluetooth.carremote.bluetooth

import android.bluetooth.BluetoothAdapter
import android.content.Context
import com.bluetooth.carremote.data.TransportType

/**
 * 传输工厂：按类型创建统一的 [Transport] 实例，是「连接通道」的唯一切入点。
 * 后续新增传输方式（如 BLE GATT 服务端、其他串口协议）只需在此扩展分支。
 */
object TransportFactory {

    fun create(
        type: TransportType,
        adapter: BluetoothAdapter,
        context: Context,
        callback: TransportCallback,
    ): Transport = when (type) {
        TransportType.BLE -> BleTransport(context, adapter, callback)
        TransportType.CLASSIC -> ClassicTransport(adapter, callback, context)
        // 无信息时默认走 BLE（透传模块以 BLE 居多）；该分支正常情况下不会走到
        TransportType.UNKNOWN -> BleTransport(context, adapter, callback)
    }
}
