package com.bluetooth.carremote.gamepad

/**
 * 连续量（JOYSTICK / SLIDER / SPRING）发送闸门：节流 + 中立值抑制。
 *
 * 规则：
 * - 非中立值：距上次发送不足 `rateMs` 时丢弃（保持推杆期间连续、但不刷屏）；
 * - 中立值（回中 0 / 扳机松开）：仅当上次输出为非中立时补发一次，之后完全静默；
 *   从未输出过时也不发送。
 *
 * 手柄在静止时仍可能持续派发带微小抖动的 MotionEvent，若只做节流，会按节流间隔
 * 不停发出 "0,0" / "2,-1" 之类的帧，既造成车辆漂移又刷爆日志与蓝牙带宽。
 *
 * 仅由 [GamepadManager] 在主线程使用，内部状态无需加锁。
 */
internal class ContinuousSendGate {

    private val lastSentAt = mutableMapOf<String, Long>()
    private val lastNeutral = mutableMapOf<String, Boolean>()

    fun clear() {
        lastSentAt.clear()
        lastNeutral.clear()
    }

    /** @return true 表示本次应当发送 */
    fun allow(componentId: String, neutral: Boolean, rateMs: Long, now: Long): Boolean {
        if (neutral) {
            // 从未输出过（null）或上一次已是中立值：不重复发送
            if (lastNeutral[componentId] != false) return false
            lastNeutral[componentId] = true
            lastSentAt[componentId] = now
            return true
        }
        val last = lastSentAt[componentId] ?: 0L
        if (now - last < rateMs.coerceAtLeast(MIN_RATE_MS)) return false
        lastSentAt[componentId] = now
        lastNeutral[componentId] = false
        return true
    }

    /** 边沿事件（按键按下/松开）强制发送后登记状态，避免随后被节流或重复补发中立值 */
    fun markSent(componentId: String, neutral: Boolean, now: Long) {
        lastSentAt[componentId] = now
        lastNeutral[componentId] = neutral
    }

    companion object {
        /** 节流下限，防止配置为 0 时无限流刷屏 */
        const val MIN_RATE_MS = 20L
    }
}
