package com.bluetooth.carremote.bluetooth

import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.data.TransportType

/**
 * 统一传输抽象：经典 SPP 与 BLE 均实现该接口。
 *
 * 生命周期约定：
 * connect() → onState(CONNECTING) → onState(CONNECTED) → 读写 onData/write
 *   → 连接建立失败：onState(FAILED)（且不触发 DISCONNECTED）
 *   → 已连接后断开：onState(DISCONNECTED)
 * disconnect()/close() 由上层调用，需幂等。
 */
interface Transport {
    /** 传输类型，供管理器判断当前通道与执行跨类型回退 */
    val type: TransportType

    fun connect(address: String)
    fun disconnect()
    fun write(data: ByteArray): Boolean
    fun close()
}

/**
 * 传输回调：连接状态变化与数据到达。
 * 回调可能在后台线程（读线程/BLE 回调线程）触发，实现方需自行保证线程安全。
 */
interface TransportCallback {
    fun onState(state: ConnectionState, msg: String? = null)
    fun onData(data: ByteArray)
}
