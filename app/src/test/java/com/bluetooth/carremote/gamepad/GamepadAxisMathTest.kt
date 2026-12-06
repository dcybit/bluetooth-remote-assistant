package com.bluetooth.carremote.gamepad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 手柄轴归一化 / 死区逻辑单元测试（纯 JVM，不依赖 Android SDK）。
 *
 * 对应缺陷：手柄回中后原始值存在 ±1%~5% 残余偏移，修复前会被直接放大成 ±1~5 的
 * 摇杆指令并持续发送；修复后死区内一律输出 0。
 */
class GamepadAxisMathTest {

    private val min = -1f
    private val max = 1f
    private val eps = 0.0001f

    @Test
    fun `回中残余偏移在死区内归零`() {
        // 实际手柄静止时常见的残余值：+2% / -3% / +5%
        listOf(0.02f, -0.03f, 0.05f, -0.05f, 0.079f).forEach { raw ->
            val normalized = GamepadAxisMath.signedValue(min, max, raw)
            val deadzoned = GamepadAxisMath.applyDeadzone(normalized)
            assertEquals("raw=$raw 应视为中立", 0f, deadzoned, eps)
            assertEquals(0, GamepadAxisMath.toPercent(deadzoned))
        }
    }

    @Test
    fun `死区边界外仍能输出最小有效值`() {
        // 刚超过 8% 死区：应给出 1% 左右的最小有效输出（不丢方向、不跳变到很大值）
        val v = GamepadAxisMath.applyDeadzone(0.09f)
        assertTrue("死区外应为正", v > 0f)
        assertEquals(1, GamepadAxisMath.toPercent(v))
        val n = GamepadAxisMath.applyDeadzone(-0.09f)
        assertTrue("死区外应为负", n < 0f)
        assertEquals(-1, GamepadAxisMath.toPercent(n))
    }

    @Test
    fun `推到底仍输出满量程`() {
        assertEquals(1f, GamepadAxisMath.applyDeadzone(1f), eps)
        assertEquals(-1f, GamepadAxisMath.applyDeadzone(-1f), eps)
        assertEquals(100, GamepadAxisMath.toPercent(GamepadAxisMath.applyDeadzone(1f)))
        assertEquals(-100, GamepadAxisMath.toPercent(GamepadAxisMath.applyDeadzone(-1f)))
    }

    @Test
    fun `死区外输出单调不减且方向不变`() {
        val samples = listOf(0f, 0.05f, 0.08f, 0.09f, 0.2f, 0.5f, 0.8f, 1f)
        var prev = -1f
        samples.forEach { raw ->
            val v = GamepadAxisMath.applyDeadzone(raw)
            assertTrue("raw=$raw 输出应单调不减：$prev -> $v", v >= prev)
            prev = v
        }
        // 半程推杆约为 45%：手感与修复前（50%）接近，仅损失死区内的行程
        val half = GamepadAxisMath.applyDeadzone(0.5f)
        assertEquals(0.4565f, half, 0.01f)
        assertEquals(46, GamepadAxisMath.toPercent(half))
    }

    @Test
    fun `量程以中心为基准时回中归零`() {
        // 部分手柄上报 -0.8~0.9 这类非对称量程，中心仍在 0
        val z = GamepadAxisMath.signedValue(-0.8f, 0.9f, 0.05f)
        assertEquals(0f, z, 0.001f)
        assertEquals(0f, GamepadAxisMath.applyDeadzone(z), eps)
    }

    @Test
    fun `异常量程返回中立`() {
        assertEquals(0f, GamepadAxisMath.signedValue(0.5f, 0.5f, 0.5f), eps)
        assertEquals(0f, GamepadAxisMath.zeroOneValue(0.5f, 0.5f, 0.5f), eps)
    }

    @Test
    fun `扳机绝对量松开时的残余偏移归零`() {
        listOf(0f, 0.01f, 0.03f, 0.049f).forEach { raw ->
            val v = GamepadAxisMath.zeroOneValue(0f, 1f, raw)
            val deadzoned = GamepadAxisMath.applyDeadzoneAbsolute(v)
            assertEquals("raw=$raw 应视为松开", 0f, deadzoned, eps)
            assertEquals(0, GamepadAxisMath.toPercentAbsolute(deadzoned))
        }
        // 按到底仍是满量程
        assertEquals(100, GamepadAxisMath.toPercentAbsolute(
            GamepadAxisMath.applyDeadzoneAbsolute(GamepadAxisMath.zeroOneValue(0f, 1f, 1f))
        ))
    }

    @Test
    fun `死区设为 0 时不改变原始映射`() {
        assertEquals(0.03f, GamepadAxisMath.applyDeadzone(0.03f, 0f), eps)
        assertEquals(0.03f, GamepadAxisMath.applyDeadzoneAbsolute(0.03f, 0f), eps)
    }

    @Test
    fun `输出百分比不越界`() {
        assertEquals(100, GamepadAxisMath.toPercent(2f))
        assertEquals(-100, GamepadAxisMath.toPercent(-2f))
        assertEquals(0, GamepadAxisMath.toPercentAbsolute(-0.5f))
        assertEquals(100, GamepadAxisMath.toPercentAbsolute(1.5f))
    }
}
