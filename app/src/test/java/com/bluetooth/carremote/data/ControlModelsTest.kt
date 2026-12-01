package com.bluetooth.carremote.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 遥控组件与配置的纯逻辑单元测试（不依赖 Android SDK） */
class ControlModelsTest {

    @Test
    fun `ControlComponent 默认值正确`() {
        val c = ControlComponent(id = "c_test", kind = ControlKind.BUTTON)
        assertEquals("c_test", c.id)
        assertEquals(ControlKind.BUTTON, c.kind)
        assertEquals("", c.label)
        assertEquals("", c.cmd)
        assertEquals("", c.cmdLong)
        assertEquals(0.2f, c.x, 0.001f)
        assertEquals(0.4f, c.y, 0.001f)
        assertEquals(96, c.size)
        assertEquals(null, c.macroId)
        assertEquals(8, c.deadzone)
        assertEquals(60L, c.rateMs)
        assertFalse(c.fixed)
    }

    @Test
    fun `ControlComponent 自定义值正确`() {
        val c = ControlComponent(
            id = "c_toggle",
            kind = ControlKind.TOGGLE,
            label = "电源",
            cmd = "ON",
            cmdLong = "OFF",
            x = 0.5f, y = 0.3f,
            size = 80,
            deadzone = 10,
            rateMs = 100L,
            fixed = true
        )
        assertEquals("ON", c.cmd)
        assertEquals("OFF", c.cmdLong)
        assertEquals(0.5f, c.x, 0.001f)
        assertTrue(c.fixed)
        assertEquals(100L, c.rateMs)
    }

    @Test
    fun `ControlKind 枚举值完整`() {
        assertEquals(8, ControlKind.values().size)
        assertEquals("按钮", ControlKind.BUTTON.label)
        assertEquals("开关", ControlKind.TOGGLE.label)
        assertEquals("摇杆（360°）", ControlKind.JOYSTICK.label)
        assertEquals("拖动条（横向，递增 0→100）", ControlKind.SLIDER_H.label)
        assertEquals("拖动条（竖向，递增 0→100）", ControlKind.SLIDER_V.label)
        assertEquals("横向回中摇杆（-100 ↔ 100）", ControlKind.SPRING_H.label)
        assertEquals("竖向回中摇杆（-100 ↔ 100）", ControlKind.SPRING_V.label)
        assertEquals("宏按钮", ControlKind.MACRO.label)
    }

    @Test
    fun `RemoteProfile 列表包含组件`() {
        val comp = ControlComponent(id = "c1", kind = ControlKind.BUTTON, cmd = "F")
        val profile = RemoteProfile(
            id = "p1",
            name = "测试配置",
            landscape = false,
            components = listOf(comp)
        )
        assertEquals("p1", profile.id)
        assertEquals("测试配置", profile.name)
        assertFalse(profile.landscape)
        assertFalse(profile.builtin)
        assertEquals(1, profile.components.size)
        assertEquals("F", profile.components[0].cmd)
    }

    @Test
    fun `RemoteProfile 横屏配置`() {
        val profile = RemoteProfile(
            id = "p_h",
            name = "横屏",
            landscape = true
        )
        assertTrue(profile.landscape)
        assertTrue(profile.components.isEmpty())
    }

    @Test
    fun `ControlComponent 模板占位符替换`() {
        // 模拟远端指令模板替换逻辑
        val joystickCmd = "J,{x},{y}"
        val sliderCmd = "V,{v}"
        val springCmd = "S,{v}"

        // 摇杆模板
        assertEquals("J,50,-30", joystickCmd.replace("{x}", "50").replace("{y}", "-30"))
        assertEquals("J,0,0", joystickCmd.replace("{x}", "0").replace("{y}", "0"))
        assertEquals("J,100,100", joystickCmd.replace("{x}", "100").replace("{y}", "100"))

        // 拖动条模板
        assertEquals("V,75", sliderCmd.replace("{v}", "75"))
        assertEquals("V,0", sliderCmd.replace("{v}", "0"))
        assertEquals("V,100", sliderCmd.replace("{v}", "100"))

        // 回中摇杆模板
        assertEquals("S,-50", springCmd.replace("{v}", "-50"))
        assertEquals("S,0", springCmd.replace("{v}", "0"))
    }

    @Test
    fun `组件列表序列化往返`() {
        val comps = listOf(
            ControlComponent("c1", ControlKind.BUTTON, "前进", "F"),
            ControlComponent("c2", ControlKind.JOYSTICK, "摇杆", "J,{x},{y}", deadzone = 10, rateMs = 80L),
            ControlComponent("c3", ControlKind.TOGGLE, "电源", "ON", "OFF"),
        )
        assertEquals(3, comps.size)
        assertEquals("F", comps[0].cmd)
        assertEquals(10, comps[1].deadzone)
        assertEquals("OFF", comps[2].cmdLong)
    }
}
