package com.kl.launcher.data.mcapks

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * MCAPKS 开放接口（https://mcapks.net/api/）
 *
 * 站点自己提供两个只读接口，不用鉴权、没有频率限制：
 *   GET /api/get-vslist.php                     全部版本（643 条，最新在前）
 *   GET /api/get-download.php?version=&type=    某版本某架构的网盘地址
 *
 * 注意：接口返回的是**网盘链接**（夸克 / 123云盘 / 百度 / 迅雷），不是 APK 直链，
 * 所以这里只负责把「本机架构 + 版本」匹配好，最后一步交给网盘页面。
 */
data class McVersion(
    val version: String,
    val beta: Boolean,
    val date: String,
    val size: String
)

data class McDownloadSource(
    val name: String,
    val url: String,
    val password: String? = null
)

object McArch {
    /** 把 Build.SUPPORTED_ABIS 映射到站点认的两个值 */
    fun fromAbis(abis: List<String>): String =
        if (abis.any { it.contains("arm64") || it == "aarch64" }) "v8a" else "v7a"

    fun label(type: String): String =
        if (type == "v8a") "arm64-v8a（64 位）" else "armeabi-v7a（32 位）"
}

class McapksClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val base = "https://mcapks.net"

    private suspend fun getText(path: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(base + path)
            .header("User-Agent", "KLLauncher/1.0 (Android)")
            .header("Accept", "application/json")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("接口返回 ${resp.code}")
            resp.body?.string() ?: error("接口返回空")
        }
    }

    /** 拉全部版本；失败抛异常，调用方显示错误而不是假装没数据 */
    suspend fun versions(): List<McVersion> {
        val text = getText("/api/get-vslist.php")
        val root = JSONObject(text)
        if (!root.optBoolean("success")) error(root.optString("message", "接口返回失败"))
        val arr = root.getJSONObject("data").getJSONArray("versions")
        val out = ArrayList<McVersion>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                McVersion(
                    version = o.optString("version"),
                    beta = o.optBoolean("beta"),
                    date = o.optString("date"),
                    size = o.optString("size")
                )
            )
        }
        return out
    }

    /** 某版本某架构的下载来源列表（按站点推荐顺序） */
    suspend fun downloads(version: String, type: String): List<McDownloadSource> {
        val path = "/api/get-download.php?version=" +
                java.net.URLEncoder.encode(version, "UTF-8") + "&type=" + type
        val text = getText(path)
        // 版本不存在时接口返回纯文本，这里按「解析不了就算失败」处理
        val root = runCatching { JSONObject(text) }.getOrNull()
            ?: error(text.trim().take(80).ifBlank { "返回内容无法解析" })
        if (!root.optBoolean("success")) {
            error(root.optString("message", "该版本没有这个架构的包"))
        }
        val arr = root.getJSONObject("data").getJSONArray("downloads")
        val out = ArrayList<McDownloadSource>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                McDownloadSource(
                    name = o.optString("name"),
                    url = o.optString("url"),
                    password = o.optString("password").ifBlank { null }
                )
            )
        }
        return out
    }
}
