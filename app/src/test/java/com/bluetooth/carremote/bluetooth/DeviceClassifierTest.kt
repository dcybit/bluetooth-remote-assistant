package com.bluetooth.carremote.bluetooth

import com.bluetooth.carremote.data.TransportType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 模块识别注册表与设备识别器纯逻辑单元测试（不依赖 Android SDK） */
class DeviceClassifierTest {

    // ---------------- 名称识别 ----------------

    @Test
    fun `经典模块名称识别为 CLASSIC`() {
        assertEquals(TransportType.CLASSIC, ModuleRegistry.classifyByName("HC-05"))
        assertEquals(TransportType.CLASSIC, ModuleRegistry.classifyByName("HC-06"))
        assertEquals(TransportType.CLASSIC, ModuleRegistry.classifyByName("HC05"))
        assertEquals(TransportType.CLASSIC, ModuleRegistry.classifyByName("SPP-CA"))
        assertEquals(TransportType.CLASSIC, ModuleRegistry.classifyByName("OBD II"))
        assertEquals(TransportType.CLASSIC, ModuleRegistry.classifyByName("ELM327"))
    }

    @Test
    fun `BLE 模块名称识别为 BLE`() {
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("HM-10"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("HC-08"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("AT-09"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("CC2541"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("MLT-BT05"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("Nordic_UART"))
    }

    @Test
    fun `JDY 系列模块识别为 BLE`() {
        // JDY-31B 是任务重点：应识别为 BLE
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("JDY-31B"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("JDY-31"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("JDY-33"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("JDY-23"))
        assertEquals(TransportType.BLE, ModuleRegistry.classifyByName("JDY-24"))
    }

    @Test
    fun `未知名称返回 null`() {
        assertNull(ModuleRegistry.classifyByName(""))
        assertNull(ModuleRegistry.classifyByName("   "))
        assertNull(ModuleRegistry.classifyByName("Some-Unknown-Device"))
    }

    @Test
    fun `matchByName 返回命中档案`() {
        val jdy = ModuleRegistry.matchByName("JDY-31B")
        assertNotNull(jdy)
        assertEquals(TransportType.BLE, jdy!!.transport)
        assertEquals("JDY-31", jdy.id)
        // JDY-31B 命中 FFE0/FFE1 档案
        assertEquals(ModuleRegistry.SVC_FFE0, jdy.bleService)
        assertEquals(ModuleRegistry.CHR_FFE1, jdy.bleWrite)
    }

    // ---------------- 设备识别优先级 ----------------

    @Test
    fun `用户预设优先级最高`() {
        val r = DeviceClassifier.classify(
            name = "HC-05",
            sysType = TransportType.BLE,
            historyHint = TransportType.BLE,
            presetTransport = TransportType.BLE,
        )
        assertEquals(TransportType.BLE, r.transport)
        assertFalse(r.byName) // 预设不视为名称强信号
    }

    @Test
    fun `名称强信号优先于系统类型并禁止回退`() {
        // 名称是 HC-05（经典），系统却报 LE：应遵循名称并锁定
        val r = DeviceClassifier.classify(
            name = "HC-05",
            sysType = TransportType.BLE,
            historyHint = null,
            presetTransport = TransportType.UNKNOWN,
        )
        assertEquals(TransportType.CLASSIC, r.transport)
        assertTrue(r.byName)
    }

    @Test
    fun `系统 CLASSIC 类型直接采用`() {
        val r = DeviceClassifier.classify(
            name = "未知设备",
            sysType = TransportType.CLASSIC,
            historyHint = null,
            presetTransport = TransportType.UNKNOWN,
        )
        assertEquals(TransportType.CLASSIC, r.transport)
        assertFalse(r.byName)
    }

    @Test
    fun `系统 BLE 类型被历史记录覆盖`() {
        // 双模模块系统可能误报 BLE，历史成功记录更可信
        val r = DeviceClassifier.classify(
            name = "未知设备",
            sysType = TransportType.BLE,
            historyHint = TransportType.CLASSIC,
            presetTransport = TransportType.UNKNOWN,
        )
        assertEquals(TransportType.CLASSIC, r.transport)
    }

    @Test
    fun `无任何线索时返回系统类型`() {
        val r = DeviceClassifier.classify(
            name = "未知设备",
            sysType = TransportType.BLE,
            historyHint = null,
            presetTransport = TransportType.UNKNOWN,
        )
        assertEquals(TransportType.BLE, r.transport)
        assertFalse(r.byName)
    }

    @Test
    fun `mergeTransport 保留已有结论`() {
        assertEquals(
            TransportType.CLASSIC,
            DeviceClassifier.mergeTransport(TransportType.CLASSIC, "HM-10", TransportType.BLE),
        )
    }

    @Test
    fun `mergeTransport 名称推断优先于扫描结果`() {
        assertEquals(
            TransportType.BLE,
            DeviceClassifier.mergeTransport(TransportType.UNKNOWN, "JDY-31B", TransportType.UNKNOWN),
        )
    }
}
