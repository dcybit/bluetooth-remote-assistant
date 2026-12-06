package com.bluetooth.carremote.data

import kotlin.math.max

/**
 * 更新版本号解析与比较（纯逻辑，不依赖 Android SDK，便于单元测试）。
 *
 * 背景：本仓库采用「滚动发布」——CI 把 main 分支最新构建固定发布到 `auto` 标签，
 * 该 tag 不含版本号，版本号写在 release 的「名称/正文」里（形如 `version=2.2`）。
 * 正式版本则用 `v2.0` 这类带版本号的 tag。
 *
 * 解析优先级：
 * 1. tag 中的版本号（`v2.0` → `2.0`）；
 * 2. release 名称/正文里的 `version=` / `版本=` 或独立的 `v2.3`。
 */
internal object UpdateVersions {

    /** 匹配 `version=2.2`、`version: v2.2.1`、`版本 = 2.3` 等机器可读写法 */
    private val KEY_VALUE = Regex("""(?i)(?:version|版本)\s*[:=]\s*v?(\d+(?:\.\d+){0,3})""")

    /** 匹配独立的 `v2.2` / `2.2.1`（要求至少一个点，避免误匹配年份等纯数字） */
    private val BARE = Regex("""(?<!\w)[vV]?(\d+\.\d+(?:\.\d+)?)(?!\w)""")

    /** 综合解析一个 release 的版本号；无法确定时返回 null */
    fun releaseVersion(releaseName: String, releaseBody: String, tag: String): String? {
        versionFromTag(tag)?.let { return it }
        for (text in listOf(releaseName, releaseBody)) {
            versionFromText(text)?.let { return it }
        }
        return null
    }

    /** 从 tag 提取版本号：优先匹配 `v2.0` 样式，否则回退为「去前缀后含数字」 */
    fun versionFromTag(tag: String): String? {
        val t = tag.trim()
        BARE.find(t)?.groupValues?.get(1)?.let { return it }
        val n = normalize(t)
        return n.takeIf { it.any(Char::isDigit) }
    }

    /** 从任意文本中提取版本号（优先 `version=…`，其次独立 `vX.Y`） */
    fun versionFromText(text: String): String? {
        KEY_VALUE.find(text)?.groupValues?.get(1)?.let { return it }
        BARE.find(text)?.groupValues?.get(1)?.let { return it }
        return null
    }

    /** 去掉前导 v/V 与多余的点、空白 */
    fun normalize(tag: String): String =
        tag.trim().removePrefix("v").removePrefix("V").trimStart('.', ' ')

    /** 候选版本是否高于当前版本 */
    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    /** 语义化版本比较：按数字段逐段比较，缺失段视为 0；a > b 返回正数 */
    fun compare(a: String, b: String): Int {
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until max(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    /** 拆成数字段：`2.2.1-beta` → [2,2,1]；无数字时返回空列表 */
    private fun parts(v: String): List<Int> =
        normalize(v).split('.')
            .map { seg -> seg.takeWhile { it.isDigit() } }
            .filter { it.isNotEmpty() }
            .mapNotNull { it.toIntOrNull() }
}
