package com.bluetooth.carremote.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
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

/** GitHub 更新：是否有新提交由主分支最新 commit 与编译时写入的 commit 对比决定 */
object UpdateRepository {
    private const val OWNER = "dcybit"
    private const val REPO = "bluetooth-remote-assistant"
    const val REPO_URL = "https://github.com/$OWNER/$REPO"

    data class Info(
        val sha: String,
        val message: String,
        val date: String,
        val apkUrl: String?,
    )

    suspend fun latest(): Info = withContext(Dispatchers.IO) {
        // /commits 返回 JSON 数组（非对象），必须用 JSONArray 解析
        val arr = getJsonArray("/repos/$OWNER/$REPO/commits?per_page=1")
        val commit = arr.optJSONObject(0) ?: throw IOException("empty commit list")
        val detail = commit.optJSONObject("commit") ?: throw IOException("missing commit detail")
        Info(
            sha = commit.optString("sha"),
            message = detail.optString("message").lineSequence().firstOrNull().orEmpty()
                .ifBlank { "No commit message" },
            date = detail.optJSONObject("committer")?.optString("date")?.take(10).orEmpty(),
            apkUrl = runCatching { latestReleaseApk() }.getOrNull(),
        )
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

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openRepo(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun latestReleaseApk(): String? {
        val release = getJsonObject("/repos/$OWNER/$REPO/releases/latest")
        val assets = release.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                return asset.optString("browser_download_url").takeIf { it.isNotBlank() }
            }
        }
        return null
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

/** 自动更新：开关打开时立即检查，此后每 30 分钟检查一次 GitHub 新提交 */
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
        val info = UpdateRepository.latest()
        if (info.sha == BuildConfig.GIT_COMMIT) return
        if (SettingsRepo.seenUpdateSha.value == info.sha) return
        val url = info.apkUrl
        if (url == null) {
            SettingsRepo.setSeenUpdateSha(info.sha)
            toast(context, "发现新提交，但最新 Release 暂无 APK")
            return
        }
        val file = UpdateRepository.download(context, url)
        UpdateRepository.install(context, file)
        SettingsRepo.setSeenUpdateSha(info.sha)
    }

    private fun toast(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }
    }
}
