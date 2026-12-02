package com.bluetooth.carremote.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import com.bluetooth.carremote.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** GitHub 更新：仅当发布新版本 release（tag 版本号高于当前应用版本）时提示更新 */
object UpdateRepository {
    private const val OWNER = "dcybit"
    private const val REPO = "bluetooth-remote-assistant"
    const val REPO_URL = "https://github.com/$OWNER/$REPO"
    const val AUTHOR = OWNER

    data class Info(
        val version: String,
        val name: String,
        val body: String,
        val date: String,
        val apkUrl: String?,
    )

    /**
     * 查找可更新的 release：遍历最新若干 release，返回第一个 tag 为有效版本号
     * 且高于当前应用版本的 release；无则返回 null。
     */
    suspend fun checkForUpdate(): Info? = withContext(Dispatchers.IO) {
        val arr = getJsonArray("/repos/$OWNER/$REPO/releases?per_page=30")
        for (i in 0 until arr.length()) {
            val release = arr.getJSONObject(i)
            val tag = release.optString("tag_name").orEmpty()
            if (!isNewerThan(tag, BuildConfig.VERSION_NAME)) continue
            return@withContext infoFrom(release, tag, findApk(release))
        }
        null
    }

    suspend fun download(context: Context, url: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val file = File(dir, "update.apk")
        if (file.exists()) file.delete()
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "BluetoothRemoteAssistant")
        }
        try {
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            conn.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
        } finally {
            conn.disconnect()
        }
        if (file.length() < 10_000) throw IOException("incomplete APK")
        file
    }

    /**
     * 发起安装：Android 8+ 未授权「安装未知应用」时先引导用户开启。
     * @return true 表示安装器已被拉起；false 表示因缺少权限等原因未真正发起安装
     */
    fun install(context: Context, file: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            openInstallPermissionSettings(context)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun openRepo(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun infoFrom(release: JSONObject, tag: String, apkUrl: String?): Info = Info(
        version = tag,
        name = release.optString("name").ifBlank { tag },
        body = release.optString("body").orEmpty(),
        date = release.optString("published_at").take(10),
        apkUrl = apkUrl,
    )

    private fun findApk(release: JSONObject): String? {
        val assets = release.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                return asset.optString("browser_download_url").takeIf { it.isNotBlank() }
            }
        }
        return null
    }

    private fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** tag 是否高于当前版本：需为含数字的有效版本号（跳过「auto」等无版本号 tag） */
    private fun isNewerThan(tag: String, current: String): Boolean {
        val v = normalizeTag(tag)
        if (v.isEmpty() || v.none { it.isDigit() }) return false
        return compareVersion(v, current) > 0
    }

    private fun normalizeTag(tag: String): String =
        tag.trim().removePrefix("v").removePrefix("V").trimStart('.', ' ')

    /** 语义化版本比较：按数字段逐段比较，缺失段视为 0；a > b 返回正数 */
    private fun compareVersion(a: String, b: String): Int {
        val pa = a.split('.', '-', '+').mapNotNull { it.trim().toIntOrNull() }
        val pb = b.split('.', '-', '+').mapNotNull { it.trim().toIntOrNull() }
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun getJsonObject(path: String): JSONObject = JSONObject(httpGet(path))
    private fun getJsonArray(path: String): JSONArray = JSONArray(httpGet(path))

    /** 统一 GET：网络失败抛 IOException，HTTP 非 2xx 抛带状态码与摘要的 IOException */
    private fun httpGet(path: String): String {
        val conn = (URL("https://api.github.com$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "BluetoothRemoteAssistant")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("HTTP $code${if (body.isNotBlank()) "：${body.take(120)}" else ""}")
            body
        } finally {
            conn.disconnect()
        }
    }
}

/** 自动更新：开关打开时立即检查，此后每 30 分钟检查一次 GitHub 新 release */
object UpdateManager {
    private const val INTERVAL_MS = 30L * 60 * 1000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watcher: Job? = null
    private var loop: Job? = null

    fun start(context: Context) {
        if (watcher?.isActive == true) return
        val app = context.applicationContext
        watcher = scope.launch {
            SettingsRepo.autoUpdate.collect { enabled ->
                loop?.cancel()
                if (enabled) {
                    loop = launch {
                        while (true) {
                            runCatching { autoCheck(app) }
                            delay(INTERVAL_MS)
                        }
                    }
                }
            }
        }
    }

    private suspend fun autoCheck(context: Context) {
        val info = UpdateRepository.checkForUpdate() ?: return
        if (SettingsRepo.seenUpdateVersion.value == info.version) return
        val url = info.apkUrl
        if (url == null) {
            SettingsRepo.setSeenUpdateVersion(info.version)
            toast(context, "发现新版本 ${info.version}，但最新 Release 暂无 APK")
            return
        }
        val file = UpdateRepository.download(context, url)
        // 仅当安装器被真正拉起后才标记「已见」，否则（如未授权安装未知应用）下次继续提示
        if (UpdateRepository.install(context, file)) {
            SettingsRepo.setSeenUpdateVersion(info.version)
        }
    }

    private fun toast(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }
    }
}
