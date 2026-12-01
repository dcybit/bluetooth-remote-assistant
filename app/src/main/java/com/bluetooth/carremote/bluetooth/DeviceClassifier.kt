package com.bluetooth.carremote.bluetooth

import com.bluetooth.carremote.data.TransportType

/**
 * 设备识别结果：目标传输类型 + 判定依据。
 */
data class Classification(
    val transport: TransportType,
    /** 名称强信号命中的模块（用于日志/展示），可能为 null */
    val module: ModuleProfile?,
    /** 是否由名称关键词强信号决定：为 true 时禁止跨类型回退 */
    val byName: Boolean,
)

/**
 * 设备识别器：将「名称关键词 / 系统设备类型 / 历史成功记录 / 用户预设」统一决策为传输类型。
 * 纯逻辑、无 Android 依赖，可单元测试。
 */
object DeviceClassifier {

    /**
     * 识别优先级（从高到低）：
     * 1) 用户预设（设置页固定模块类型）
     * 2) 名称关键词（强信号，命中即锁定，禁止跨类型回退）
     * 3) 系统设备类型（CLASSIC 直接采用；BLE 可能被双模模块误报，交下一步）
     * 4) 历史成功记录
     * 5) 兜底：返回系统类型（可能为 UNKNOWN）
     */
    fun classify(
        name: String,
        sysType: TransportType,
        historyHint: TransportType?,
        presetTransport: TransportType,
    ): Classification {
        if (presetTransport != TransportType.UNKNOWN) {
            return Classification(presetTransport, null, byName = false)
        }
        val module = ModuleRegistry.matchByName(name)
        if (module != null) {
            return Classification(module.transport, module, byName = true)
        }
        if (sysType != TransportType.UNKNOWN && sysType != TransportType.BLE) {
            return Classification(sysType, null, byName = false)
        }
        if (historyHint != null) {
            return Classification(historyHint, null, byName = false)
        }
        return Classification(sysType, null, byName = false)
    }

    /**
     * 扫描结果合并：已有明确结论优先，其次名称推断，最后本次扫描结果。
     */
    fun mergeTransport(current: TransportType, name: String, incoming: TransportType): TransportType = when {
        current != TransportType.UNKNOWN -> current
        else -> ModuleRegistry.classifyByName(name) ?: incoming
    }
}
