package com.bluetooth.carremote.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 调试日志落盘：按时间保存为 txt，供后续分享或回看 */
object LogFileRepo {
    fun save(context: Context, content: String): File {
        val dir = File(context.filesDir, "logs").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.getDefault()).format(Date())
        val file = File(dir, "bluetooth-log-$stamp.txt")
        file.writeText(content)
        return file
    }

    fun list(context: Context): List<File> =
        File(context.filesDir, "logs").listFiles { f -> f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
}
