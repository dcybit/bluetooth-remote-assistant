package com.bluetooth.carremote.gamepad

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 手柄轴数值处理（纯逻辑，不依赖 Android SDK，便于单元测试）。
 *
 * 处理链：原始值 → 按 MotionRange 量程归一化 → 死区 → 百分比输出。
 *
 * 死区的必要性：手柄摇杆是电位器/霍尔元件，物理回中后原始值仍有 ±1%~5% 的残余偏移
 * （随批次、温度、磨损变化），部分手柄还会在静止时持续上报微小波动的 MotionEvent。
 * 若直接把归一化值乘 100 输出，回中状态会持续发出 "2,-1" 之类的偏移指令，车辆缓慢漂移。
 */
internal object GamepadAxisMath {

    /**
     * 摇杆/回中轴死区，占 ±1 半量程的比例。
     * 8% 足以覆盖主流手柄的静止偏移，同时保留中心附近的精细操作。
     */
    const val STICK_DEADZONE = 0.08f

    /** 扳机等绝对量轴（0~1）死区：吸收静止在最小值时的残余偏移。 */
    const val ABSOLUTE_DEADZONE = 0.05f

    /** 归一化到 -1~1（回中轴）。量程异常时返回 0。 */
    fun signedValue(min: Float, max: Float, raw: Float): Float {
        val range = max - min
        if (range == 0f) return 0f
        return ((raw - min) / range * 2f - 1f).coerceIn(-1f, 1f)
    }

    /** 归一化到 0~1（扳机等绝对量轴）。量程异常时返回 0。 */
    fun zeroOneValue(min: Float, max: Float, raw: Float): Float {
        val range = max - min
        if (range == 0f) return 0f
        return ((raw - min) / range).coerceIn(0f, 1f)
    }

    /**
     * 对 -1~1 的对称量应用死区：
     * 死区内 → 0；死区外减去死区后按剩余量程放大，推到边缘仍是 ±1（不损失最大幅度）。
     */
    fun applyDeadzone(value: Float, deadzone: Float = STICK_DEADZONE): Float {
        val dz = deadzone.coerceIn(0f, 0.9f)
        if (dz == 0f) return value
        val magnitude = abs(value)
        if (magnitude <= dz) return 0f
        val scaled = (magnitude - dz) / (1f - dz)
        return (if (value < 0f) -scaled else scaled).coerceIn(-1f, 1f)
    }

    /** 对 0~1 的绝对量应用死区：只吸收最小值（松开）附近的偏移，满量程仍为 1。 */
    fun applyDeadzoneAbsolute(value: Float, deadzone: Float = ABSOLUTE_DEADZONE): Float {
        val dz = deadzone.coerceIn(0f, 0.9f)
        if (dz == 0f) return value
        if (value <= dz) return 0f
        return ((value - dz) / (1f - dz)).coerceIn(0f, 1f)
    }

    /** -1~1 → -100~100 整数输出 */
    fun toPercent(value: Float): Int = (value * 100f).roundToInt().coerceIn(-100, 100)

    /** 0~1 → 0~100 整数输出 */
    fun toPercentAbsolute(value: Float): Int = (value * 100f).roundToInt().coerceIn(0, 100)
}
