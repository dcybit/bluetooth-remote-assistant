package com.bluetooth.carremote.gamepad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 连续量发送闸门单元测试：验证摇杆回中后不再持续发送中立帧。
 *
 * 对应缺陷：手柄静置时持续派发微小抖动事件，修复前按节流间隔不停发送摇杆指令。
 */
class ContinuousSendGateTest {

    private val rate = 60L

    @Test
    fun `从未推动时回中事件完全不发送`() {
        val gate = ContinuousSendGate()
        // 手柄刚连接、静止：系统派发 200 帧中立事件，一帧都不应发出
        repeat(200) { i ->
            assertFalse("第 $i 帧不应发送", gate.allow("joy", true, rate, 1000L + i * 8L))
        }
    }

    @Test
    fun `推杆期间按节流持续发送`() {
        val gate = ContinuousSendGate()
        assertTrue(gate.allow("joy", false, rate, 1000L))
        assertFalse("20ms 内应被节流", gate.allow("joy", false, rate, 1020L))
        assertTrue("超过节流间隔应继续发送", gate.allow("joy", false, rate, 1060L))
        assertTrue(gate.allow("joy", false, rate, 1120L))
    }

    @Test
    fun `回中只补发一次归零帧`() {
        val gate = ContinuousSendGate()
        assertTrue(gate.allow("joy", false, rate, 1000L))
        // 回中：立即补发一次 0，不受节流限制
        assertTrue(gate.allow("joy", true, rate, 1010L))
        // 之后手柄持续的静止抖动帧全部抑制
        repeat(500) { i ->
            assertFalse("回中后第 $i 帧不应发送", gate.allow("joy", true, rate, 1011L + i * 8L))
        }
    }

    @Test
    fun `回中后再次推动仍能及时响应`() {
        val gate = ContinuousSendGate()
        assertTrue(gate.allow("joy", false, rate, 1000L))
        assertTrue(gate.allow("joy", true, rate, 1010L))
        // 超过一个节流周期后重新推动，必须正常发送
        assertTrue(gate.allow("joy", false, rate, 1070L))
        assertTrue(gate.allow("joy", false, rate, 1130L))
    }

    @Test
    fun `按键边沿强制发送后不会重复补发中立值`() {
        val gate = ContinuousSendGate()
        // 模拟按键松开时的强制发送（-100 → 0），之后连续量事件到达中立值不应再发
        gate.markSent("spring", false, 2000L)
        gate.markSent("spring", true, 2010L)
        repeat(100) { i ->
            assertFalse(gate.allow("spring", true, rate, 2011L + i * 8L))
        }
    }

    @Test
    fun `不同组件状态互不影响`() {
        val gate = ContinuousSendGate()
        assertTrue(gate.allow("joy", false, rate, 1000L))
        assertFalse(gate.allow("joy", false, rate, 1030L))
        assertTrue("另一组件不受影响", gate.allow("slider", false, rate, 1030L))
        assertTrue(gate.allow("joy", true, rate, 1031L))
    }

    @Test
    fun `节流下限防止零间隔刷屏`() {
        val gate = ContinuousSendGate()
        assertTrue(gate.allow("joy", false, 0L, 1000L))
        assertFalse("rateMs=0 时应按 20ms 下限节流", gate.allow("joy", false, 0L, 1019L))
        assertTrue(gate.allow("joy", false, 0L, 1020L))
    }

    @Test
    fun `clear 后状态复位`() {
        val gate = ContinuousSendGate()
        gate.markSent("joy", false, 1000L)
        gate.clear()
        assertFalse("复位后中立帧不应发送", gate.allow("joy", true, rate, 1010L))
        assertTrue(gate.allow("joy", false, rate, 1011L))
    }
}
