package com.bluetooth.carremote.bluetooth

import com.bluetooth.carremote.data.TransportType
import java.util.UUID

/**
 * 蓝牙串口模块档案：统一描述一个已知模块的识别特征与连接参数。
 *
 * 经典 SPP 模块记录 [classicSppUuid]；BLE 模块记录 [bleService]/[bleWrite]/[bleNotify]。
 * 一个档案同时服务于「设备识别」（按 [nameTokens] 判断传输类型）与「BLE 服务解析」
 * （按 UUID 匹配写/通知特征），从而避免识别规则与连接参数两处漂移。
 */
data class ModuleProfile(
    val id: String,
    val displayName: String,
    val transport: TransportType,
    /** 设备名关键词（忽略大小写，命中任一即可），用于设备识别 */
    val nameTokens: List<String>,
    /** 经典 SPP 服务 UUID（仅 CLASSIC 模块） */
    val classicSppUuid: UUID? = null,
    /** BLE 服务 UUID（仅 BLE 模块） */
    val bleService: UUID? = null,
    /** BLE 写特征 UUID */
    val bleWrite: UUID? = null,
    /** BLE 通知特征 UUID（缺省回退到写特征） */
    val bleNotify: UUID? = null,
) {
    /** 名称是否命中本模块（忽略大小写） */
    fun matches(name: String): Boolean {
        val n = name.uppercase()
        return nameTokens.any { n.contains(it) }
    }
}

/**
 * 已知蓝牙串口模块注册表。
 *
 * 顺序约定：BLE 档案按「最常见的透传服务优先」排列，作为连接时服务解析的尝试顺序；
 * 设备名识别则先查 BLE 关键词、再查经典关键词（与历史版本行为保持一致）。
 */
object ModuleRegistry {

    /** 经典 SPP 标准服务 UUID（HC-05/HC-06 及多数 SPP 模块） */
    val SPP_CLASSIC_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    /** 16 位 UUID 补全为标准 128 位 */
    fun fromShort(hex16: String): UUID =
        UUID.fromString("0000${hex16.uppercase()}-0000-1000-8000-00805F9B34FB")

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

    /** 全部已知模块档案：顺序即 BLE 服务解析时的尝试顺序 */
    val PROFILES: List<ModuleProfile> = listOf(
        // —— 经典 SPP ——
        ModuleProfile(
            "HC-05", "HC-05 (经典SPP)", TransportType.CLASSIC,
            nameTokens = listOf("HC-05", "HC05"), classicSppUuid = SPP_CLASSIC_UUID,
        ),
        ModuleProfile(
            "HC-06", "HC-06 (经典SPP)", TransportType.CLASSIC,
            nameTokens = listOf("HC-06", "HC06"), classicSppUuid = SPP_CLASSIC_UUID,
        ),
        ModuleProfile(
            "GenericClassic", "经典 SPP", TransportType.CLASSIC,
            nameTokens = listOf("SPP", "OBD", "ELM327", "BT-", "BLUETOOTH"),
            classicSppUuid = SPP_CLASSIC_UUID,
        ),

        // —— BLE 串口透传 ——
        ModuleProfile(
            "HM-10", "HM-10/CC2541/AT-09 (FFE0/FFE1)", TransportType.BLE,
            nameTokens = listOf("HM-10", "HM10", "CC2541", "CC41", "AT-09", "AT09"),
            bleService = SVC_FFE0, bleWrite = CHR_FFE1, bleNotify = CHR_FFE1,
        ),
        ModuleProfile(
            "HC-08", "HC-08 (FFE0/FFE1)", TransportType.BLE,
            nameTokens = listOf("HC-08", "HC08"),
            bleService = SVC_FFE0, bleWrite = CHR_FFE1, bleNotify = CHR_FFE1,
        ),
        ModuleProfile(
            "JDY-31", "JDY-31/31B/33 (BLE优先, Classic可回退)", TransportType.BLE,
            nameTokens = listOf("JDY-31B", "JDY31B", "JDY-31", "JDY31", "JDY-33", "JDY33"),
            classicSppUuid = SPP_CLASSIC_UUID,
            bleService = SVC_FFE0, bleWrite = CHR_FFE1, bleNotify = CHR_FFE1,
        ),
        ModuleProfile(
            "JDY-23", "JDY-23/24 (FFB0)", TransportType.BLE,
            nameTokens = listOf("JDY-23", "JDY23", "JDY-24", "JDY24"),
            bleService = SVC_FFB0, bleWrite = CHR_FFB2, bleNotify = CHR_FFB3,
        ),
        ModuleProfile(
            "NordicUART", "Nordic UART", TransportType.BLE,
            nameTokens = listOf("NUS", "UART", "NORDIC"),
            bleService = SVC_NUS, bleWrite = CHR_NUS_RX, bleNotify = CHR_NUS_TX,
        ),
        ModuleProfile(
            "MLT-BT05", "MLT-BT05 (FFE0/FFE1)", TransportType.BLE,
            nameTokens = listOf("MLT-BT05", "BT05"),
            bleService = SVC_FFE0, bleWrite = CHR_FFE1, bleNotify = CHR_FFE1,
        ),
        ModuleProfile(
            "GenericBle", "通用 BLE", TransportType.BLE,
            nameTokens = listOf("BLE", "HM-11", "HM11"),
            bleService = null, bleWrite = null, bleNotify = null,
        ),
    )

    /** BLE 模块档案（用于服务/特征解析），按注册顺序尝试 */
    val BLE_PROFILES: List<ModuleProfile> = PROFILES.filter { it.transport == TransportType.BLE }

    /** 名称 → 命中模块（BLE 优先，其次经典，与历史识别顺序一致） */
    fun matchByName(name: String): ModuleProfile? {
        if (name.isBlank()) return null
        PROFILES.firstOrNull { it.transport == TransportType.BLE && it.matches(name) }?.let { return it }
        PROFILES.firstOrNull { it.transport == TransportType.CLASSIC && it.matches(name) }?.let { return it }
        return null
    }

    /** 名称 → 传输类型（命中即视为强信号） */
    fun classifyByName(name: String): TransportType? = matchByName(name)?.transport
}
