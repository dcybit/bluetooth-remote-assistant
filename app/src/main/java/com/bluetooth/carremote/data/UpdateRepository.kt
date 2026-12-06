package com.bluetooth.carremote.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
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
    private const val TAG = "UpdateRepository"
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
     * 查找可更新的 release：遍历最新若干 release，返回第一个版本号有效且高于当前应用的
     * release；无则返回 null。
     *
     * 兼容「滚动发布」：CI 把最新构建固定发布到 `auto` 标签（tag 不含版本号），版本号写在
     * release 的名称/正文里（`version=2.2`），由 [UpdateVersions] 统一解析并比较。
     */
    suspend fun checkForUpdate(): Info? = withContext(Dispatchers.IO) {
        val arr = getJsonArray("/repos/$OWNER/$REPO/releases?per_page=30")
        Log.d(TAG, "获取到 ${arr.length()} 个 release，当前版本 ${BuildConfig.VERSION_NAME}")
        for (i in 0 until arr.length()) {
            val release = arr.getJSONObject(i)
            val tag = release.optString("tag_name").orEmpty()
            val version = UpdateVersions.releaseVersion(
                release.optString("name"),
                release.optString("body"),
                tag,
            )
            Log.d(TAG, "release[$i] tag=$tag -> version=$version")
            if (version == null) continue
            if (!UpdateVersions.isNewer(version, BuildConfig.VERSION_NAME)) continue
            val apk = findApk(release)
            Log.d(TAG, "发现新版本 $version（当前 ${BuildConfig.VERSION_NAME}），apk=${apk ?: "无"}")
            return@withContext infoFrom(release, version, apk)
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
            if (conn.responseCode !in 200..299) {
                val msg = "HTTP ${conn.responseCode}"
                Log.e(TAG, "下载失败 $url -> $msg")
                throw IOException(msg)
            }
            conn.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
        } finally {
            conn.disconnect()
        }
        if (file.length() < 10_000) {
            Log.e(TAG, "下载不完整：$url 仅 ${file.length()} 字节")
            throw IOException("incomplete APK")
        }
        Log.d(TAG, "下载完成：${file.length()} 字节 -> ${file.absolutePath}")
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

    private fun getJsonArray(path: String): JSONArray = JSONArray(httpGet(path))

    /** 统一 GET：网络失败抛 IOException，HTTP 非 2xx 抛带状态码与摘要的 IOException */
    private fun httpGet(path: String): String {
        val url = "https://api.github.com$path"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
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
            if (code !in 200..299) {
                val msg = "HTTP $code${if (body.isNotBlank()) "：${body.take(120)}" else ""}"
                Log.e(TAG, "请求失败 $url -> $msg")
                throw IOException(msg)
            }
            body
        } catch (e: IOException) {
            Log.e(TAG, "网络异常 $url -> ${e.message}")
            throw e
        } finally {
            conn.disconnect()
        }
    }
}

/** 自动更新：开关打开时立即检查，此后每 30 分钟检查一次 GitHub 新 release */
object UpdateManager {
    private const val TAG = "UpdateManager"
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
                                .onFailure { Log.e(TAG, "自动检查失败：${it.message}", it) }
                            delay(INTERVAL_MS)
                        }
                    }
                }
            }
        }
    }

    private suspend fun autoCheck(context: Context) {
        val info = UpdateRepository.checkForUpdate() ?: return
        Log.d(TAG, "自动检查：最新版本 ${info.version}，已见=${SettingsRepo.seenUpdateVersion.value}")
        if (SettingsRepo.seenUpdateVersion.value == info.version) return
        val url = info.apkUrl
        if (url == null) {
            SettingsRepo.setSeenUpdateVersion(info.version)
            Log.w(TAG, "发现新版本 ${info.version}，但 Release 无 APK")
            toast(context, "发现新版本 ${info.version}，但最新 Release 暂无 APK")
            return
        }
        val file = UpdateRepository.download(context, url)
        // 仅当安装器被真正拉起后才标记「已见」，否则（如未授权安装未知应用）下次继续提示
        if (UpdateRepository.install(context, file)) {
            SettingsRepo.setSeenUpdateVersion(info.version)
        } else {
            Log.w(TAG, "安装器未拉起（可能缺少“安装未知应用”权限）：${info.version}")
        }
    }

    private fun toast(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }
    }
}
