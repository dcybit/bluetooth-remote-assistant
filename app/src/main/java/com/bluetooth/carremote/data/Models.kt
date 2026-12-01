package com.bluetooth.carremote.data

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/** 蓝牙设备传输类型 */
enum class TransportType { CLASSIC, BLE, UNKNOWN }

/** 已识别的常见蓝牙模块预设 */
enum class ModulePreset(val label: String, val transport: TransportType) {
    AUTO("自动识别", TransportType.UNKNOWN),
    HC05("HC-05 (经典SPP)", TransportType.CLASSIC),
    HC06("HC-06 (经典SPP)", TransportType.CLASSIC),
    HC08("HC-08 (BLE)", TransportType.BLE),
    JDY("JDY-31/33 (BLE)", TransportType.BLE),
    HM10("HM-10/CC2541 (BLE)", TransportType.BLE),
    NORDIC_UART("Nordic UART (BLE)", TransportType.BLE),
    GENERIC_BLE("通用BLE", TransportType.BLE),
}

/** 扫描/已配对设备信息 */
data class BleDeviceInfo(
    val name: String,
    val address: String,
    val transport: TransportType,
    val rssi: Int = 0,
    val bonded: Boolean = false,
)

/** 连接状态 */
enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED, FAILED }

/** 换行符模式 */
enum class NewLineMode(val label: String, val suffix: String) {
    NONE("无", ""),
    LF("\\n", "\n"),
    CR("\\r", "\r"),
    CRLF("\\r\\n", "\r\n"),
}

/** 串口文本编码：影响中文收发，发送和接收使用同一种编码 */
enum class TextEncoding(val label: String, val charset: Charset) {
    UTF8("UTF-8", StandardCharsets.UTF_8),
    GBK("GBK（中文）", Charset.forName("GBK")),
}

/** 单步宏操作 */
data class MacroStep(
    val delayMs: Long,   // 距上一步的延时
    val data: String,    // 要发送的内容（已含换行符）
)

/** 一条录制的宏（指令序列） */
data class Macro(
    val id: String,
    val name: String,
    val steps: List<MacroStep>,
    val createdAt: Long,
)

/** 遥控按键槽位 */
enum class DpadKey { UP, DOWN, LEFT, RIGHT, CENTER }

/** 一组十字按键配置 */
data class DpadConfig(
    val up: String = "",
    val down: String = "",
    val left: String = "",
    val right: String = "",
    val center: String = "",
) {
    fun valueOf(key: DpadKey): String = when (key) {
        DpadKey.UP -> up
        DpadKey.DOWN -> down
        DpadKey.LEFT -> left
        DpadKey.RIGHT -> right
        DpadKey.CENTER -> center
    }
}

/** 额外可配置按钮 */
data class ExtraButton(
    val id: String,
    val label: String,
    val data: String,        // 点击发送的内容
    val macroId: String? = null, // 若绑定宏则执行宏
)
