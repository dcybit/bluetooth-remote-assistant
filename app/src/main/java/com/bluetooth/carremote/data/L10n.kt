package com.bluetooth.carremote.data

import java.util.Locale

/** 轻量多语言：主导航与页面标题随设置切换，其余界面逐步适配 */
object L10n {
    private val zh = mapOf(
        "home" to "主页", "bluetooth" to "蓝牙", "debug" to "调试", "remote" to "遥控",
        "settings" to "设置", "help" to "帮助", "wave" to "波形",
        "title_home" to "蓝牙遥控助手", "title_devices" to "蓝牙连接",
        "title_debug" to "串口调试", "title_remote" to "遥控器", "title_settings" to "设置",
    )
    private val en = mapOf(
        "home" to "Home", "bluetooth" to "Bluetooth", "debug" to "Serial", "remote" to "Remote",
        "settings" to "Settings", "help" to "Help", "wave" to "Wave",
        "title_home" to "Bluetooth Remote", "title_devices" to "Bluetooth",
        "title_debug" to "Serial Debug", "title_remote" to "Remote", "title_settings" to "Settings",
    )

    fun text(key: String, language: String): String {
        val useEn = when (language) {
            "en" -> true
            "zh" -> false
            else -> Locale.getDefault().language != "zh"
        }
        return (if (useEn) en[key] else zh[key]) ?: key
    }
}
