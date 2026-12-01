package com.bluetooth.carremote.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Models 纯逻辑单元测试（不依赖 Android SDK） */
class ModelsTest {

    @Test
    fun `TransportType 三种值`() {
        assertEquals(3, TransportType.values().size)
        assertEquals(TransportType.CLASSIC, TransportType.valueOf("CLASSIC"))
        assertEquals(TransportType.BLE, TransportType.valueOf("BLE"))
        assertEquals(TransportType.UNKNOWN, TransportType.valueOf("UNKNOWN"))
    }

    @Test
    fun `ModulePreset 预设类型正确`() {
        assertEquals(TransportType.CLASSIC, ModulePreset.HC05.transport)
        assertEquals(TransportType.CLASSIC, ModulePreset.HC06.transport)
        assertEquals(TransportType.BLE, ModulePreset.HC08.transport)
        assertEquals(TransportType.BLE, ModulePreset.HM10.transport)
        assertEquals(TransportType.UNKNOWN, ModulePreset.AUTO.transport)
        assertEquals(TransportType.BLE, ModulePreset.JDY.transport)
        assertEquals(TransportType.BLE, ModulePreset.NORDIC_UART.transport)
        assertEquals(TransportType.BLE, ModulePreset.GENERIC_BLE.transport)
    }

    @Test
    fun `ConnectionState 四种状态`() {
        assertEquals(4, ConnectionState.values().size)
    }

    @Test
    fun `NewLineMode 换行符正确`() {
        assertEquals("", NewLineMode.NONE.suffix)
        assertEquals("\n", NewLineMode.LF.suffix)
        assertEquals("\r", NewLineMode.CR.suffix)
        assertEquals("\r\n", NewLineMode.CRLF.suffix)
        // 标签转义
        assertEquals("\\n", NewLineMode.LF.label)
        assertEquals("\\r\\n", NewLineMode.CRLF.label)
    }

    @Test
    fun `NewLineMode 拼接发送文本`() {
        val text = "AT"
        assertEquals("AT", text + NewLineMode.NONE.suffix)
        assertEquals("AT\n", text + NewLineMode.LF.suffix)
        assertEquals("AT\r", text + NewLineMode.CR.suffix)
        assertEquals("AT\r\n", text + NewLineMode.CRLF.suffix)
    }

    @Test
    fun `TextEncoding 字符集正确`() {
        assertEquals("UTF-8", TextEncoding.UTF8.charset.name())
        assertEquals("GBK", TextEncoding.GBK.charset.name())
    }

    @Test
    fun `BleDeviceInfo 默认值`() {
        val dev = BleDeviceInfo(name = "HC-05", address = "3C:26:BE:AF:C1:D2", transport = TransportType.CLASSIC)
        assertEquals("HC-05", dev.name)
        assertEquals("3C:26:BE:AF:C1:D2", dev.address)
        assertEquals(TransportType.CLASSIC, dev.transport)
        assertEquals(0, dev.rssi)
        assertFalse(dev.bonded)
    }

    @Test
    fun `DpadConfig 默认值和 valueOf`() {
        val cfg = DpadConfig(up = "U", down = "D", left = "L", right = "R", center = "C")
        assertEquals("U", cfg.valueOf(DpadKey.UP))
        assertEquals("D", cfg.valueOf(DpadKey.DOWN))
        assertEquals("L", cfg.valueOf(DpadKey.LEFT))
        assertEquals("R", cfg.valueOf(DpadKey.RIGHT))
        assertEquals("C", cfg.valueOf(DpadKey.CENTER))

        // 默认值都是空字符串
        val default = DpadConfig()
        assertEquals("", default.valueOf(DpadKey.UP))
        assertEquals("", default.up)
    }

    @Test
    fun `MacroStep 和 Macro 构造`() {
        val steps = listOf(
            MacroStep(500L, "AT\r\n"),
            MacroStep(1000L, "AT+NAME?\r\n"),
        )
        val macro = Macro(id = "m1", name = "查询设备", steps = steps, createdAt = 1700000000000L)
        assertEquals("m1", macro.id)
        assertEquals("查询设备", macro.name)
        assertEquals(2, macro.steps.size)
        assertEquals(500L, macro.steps[0].delayMs)
        assertEquals("AT\r\n", macro.steps[0].data)
    }

    @Test
    fun `ExtraButton 可选 macroId`() {
        val btn1 = ExtraButton("b1", "一键前进", "F")
        assertEquals(null, btn1.macroId)

        val btn2 = ExtraButton("b2", "播放", "", macroId = "m_play")
        assertEquals("m_play", btn2.macroId)
        assertEquals("", btn2.data)
    }
}
