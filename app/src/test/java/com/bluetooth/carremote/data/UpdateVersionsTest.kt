package com.bluetooth.carremote.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 更新版本号解析与比较逻辑单元测试（纯 JVM） */
class UpdateVersionsTest {

    @Test
    fun `tag 解析正式版本号`() {
        assertEquals("2.0", UpdateVersions.versionFromTag("v2.0"))
        assertEquals("2.2.1", UpdateVersions.versionFromTag("V2.2.1"))
        assertEquals("2.2", UpdateVersions.versionFromTag("2.2"))
    }

    @Test
    fun `auto 等滚动标签无版本号`() {
        assertNull(UpdateVersions.versionFromTag("auto"))
        assertNull(UpdateVersions.versionFromTag("latest"))
        assertNull(UpdateVersions.versionFromTag("release"))
    }

    @Test
    fun `文本解析 version 键值写法`() {
        assertEquals("2.2", UpdateVersions.versionFromText("version=2.2"))
        assertEquals("2.3.1", UpdateVersions.versionFromText("版本 = v2.3.1"))
        assertEquals("2.4", UpdateVersions.versionFromText("Version: 2.4"))
    }

    @Test
    fun `文本解析独立版本号`() {
        assertEquals("2.2", UpdateVersions.versionFromText("自动构建 v2.2"))
        assertEquals("2.3", UpdateVersions.versionFromText("New build 2.3 ready"))
    }

    @Test
    fun `纯日期或无关文本不误判为版本号`() {
        assertNull(UpdateVersions.versionFromText("2026-12-06"))
        assertNull(UpdateVersions.versionFromText("main 分支最新提交自动构建"))
        assertNull(UpdateVersions.versionFromText("commit=abc123def456"))
    }

    @Test
    fun `release 综合解析：优先 tag，其次名称或正文`() {
        assertEquals("2.0", UpdateVersions.releaseVersion("", "", "v2.0"))
        // auto tag 无版本，回退到名称
        assertEquals("2.2", UpdateVersions.releaseVersion("自动构建 v2.2", "", "auto"))
        // 名称无版本，回退到正文
        assertEquals("2.3", UpdateVersions.releaseVersion("自动构建", "version=2.3", "auto"))
        assertNull(UpdateVersions.releaseVersion("自动构建", "main 分支最新提交", "auto"))
    }

    @Test
    fun `版本比较大小正确`() {
        assertTrue(UpdateVersions.isNewer("2.3", "2.2"))
        assertFalse(UpdateVersions.isNewer("2.2", "2.2"))
        assertFalse(UpdateVersions.isNewer("2.1", "2.2"))
        assertTrue(UpdateVersions.isNewer("2.2.1", "2.2"))
        assertTrue(UpdateVersions.isNewer("2.10", "2.9"))
        assertTrue(UpdateVersions.isNewer("3.0", "2.9.9"))
    }

    @Test
    fun `带前缀后缀的版本仍可比较`() {
        assertTrue(UpdateVersions.isNewer("v2.3", "2.2"))
        assertFalse(UpdateVersions.isNewer("V2.2", "2.2"))
        assertTrue(UpdateVersions.isNewer("2.2.1-beta", "2.2"))
    }
}
