package com.aperture.gallery

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val latestVersion: String,
    val releaseUrl: String,
    val downloadUrl: String?
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

suspend fun checkForUpdates(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
    val current = currentVersionName(context)
    try {
        val conn = (URL("https://api.github.com/repos/Hk-178/Aperture/releases/latest").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Aperture/$current (Android ${Build.VERSION.RELEASE})")
        }
        try {
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Failed("Could not check for updates")
            }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").removePrefix("v").trim()
            val releaseUrl = json.optString("html_url").ifBlank { "https://github.com/Hk-178/Aperture/releases/latest" }
            val downloadUrl = json.optJSONArray("assets")
                ?.let { arr ->
                    (0 until arr.length())
                        .map { arr.getJSONObject(it) }
                        .firstOrNull { it.optString("name").endsWith(".apk") }
                        ?.optString("browser_download_url")
                        ?.takeIf { it.isNotBlank() }
                }
            if (tag.isBlank()) return@withContext UpdateCheckResult.Failed("Could not read latest version")
            if (isNewerVersion(tag, current)) {
                UpdateCheckResult.UpdateAvailable(UpdateInfo(tag, releaseUrl, downloadUrl))
            } else {
                UpdateCheckResult.UpToDate(current)
            }
        } finally {
            conn.disconnect()
        }
    } catch (_: Exception) {
        UpdateCheckResult.Failed("No internet connection or GitHub unavailable")
    }
}

fun currentVersionName(context: Context): String {
    return runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "0.0.0" }
}

fun isNewerVersion(latest: String, current: String): Boolean {
    fun parts(v: String) = v.removePrefix("v").split('.', '-', '_')
        .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    val l = parts(latest)
    val c = parts(current)
    val n = maxOf(l.size, c.size)
    for (i in 0 until n) {
        val lv = l.getOrElse(i) { 0 }
        val cv = c.getOrElse(i) { 0 }
        if (lv != cv) return lv > cv
    }
    return false
}
