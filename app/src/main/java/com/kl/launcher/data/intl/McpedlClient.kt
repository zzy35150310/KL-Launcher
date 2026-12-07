package com.kl.launcher.data.intl

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit

/**
 * 国际版（基岩版 Bedrock）资源源，走 MCPEDL 的公开镜像站 mcpedl.org。
 * 原站 mcpedl.com 有 Cloudflare 挑战页，程序化抓取拿不到内容；镜像站列表与详情都是普通 HTML，
 * 下载走 POST /show_file.php 跳到中间页，页里给出 file.mcpedl.org 的真实直链（.mcaddon/.mcpack/.mcworld）。
 */
data class IntlCategory(val key: String, val label: String, val slug: String, val note: String)

val INTL_CATEGORIES = listOf(
    IntlCategory("mods", "模组", "mods-minecraft-pe", "行为包 / 玩法改动"),
    IntlCategory("addons", "附加包", "addons-minecraft-pe", "Add-on 合集"),
    IntlCategory("maps", "地图", "maps-minecraft-pe", "存档 / 建筑世界"),
    IntlCategory("textures", "材质", "textures-minecraft-pe", "资源包 / 贴图"),
    IntlCategory("shaders", "光影", "textures-minecraft-pe/shaders", "RenderDragon 光影")
)

data class IntlItem(val title: String, val url: String)

/** 详情页里的一行下载：同一个模组可能同时有 Mod / Texture 两个文件 */
data class IntlFileEntry(
    val name: String,
    val version: String,
    val kindLabel: String,
    val fileId: String,
    val postTitle: String,
    val postUrl: String
)

data class IntlDetail(
    val url: String,
    val title: String,
    val summary: String,
    val author: String,
    val published: String,
    val files: List<IntlFileEntry>
)

data class IntlResolved(val url: String, val fileName: String)

sealed class IntlResult<out T> {
    data class Ok<T>(val value: T) : IntlResult<T>()
    data class Error(val message: String) : IntlResult<Nothing>()
}

class McpedlClient {

    companion object {
        const val BASE = "https://mcpedl.org"
        private const val MIN_INTERVAL_MS = 1200L
        private const val UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
        private val FILE_RE = Regex("https?://[^\"'<>\\s]+?\\.(?:mcpack|mcaddon|mcworld|mcskin|zip)", RegexOption.IGNORE_CASE)
        private val PAGE_LINK_RE = Regex("https://mcpedl\\.org/[a-z0-9\\-]+/", RegexOption.IGNORE_CASE)
        private val SLUGS = INTL_CATEGORIES.map { it.slug.substringBefore('/') }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val gate = Mutex()
    private var lastAt = 0L

    private suspend fun gateOpen() {
        val wait = MIN_INTERVAL_MS - (System.currentTimeMillis() - lastAt)
        if (wait > 0) delay(wait)
        lastAt = System.currentTimeMillis()
    }

    private suspend fun get(url: String, referer: String? = null): String = withContext(Dispatchers.IO) {
        gate.withLock {
            gateOpen()
            val builder = Request.Builder().url(url)
                .header("User-Agent", UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "en-US,en;q=0.9,zh-CN;q=0.8")
            if (referer != null) builder.header("Referer", referer)
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                resp.body?.string() ?: throw IllegalStateException("空响应")
            }
        }
    }

    private suspend fun post(url: String, form: Map<String, String>, referer: String? = null): String =
        withContext(Dispatchers.IO) {
            gate.withLock {
                gateOpen()
                val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
                val builder = Request.Builder().url(url)
                    .post(body)
                    .header("User-Agent", UA)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "en-US,en;q=0.9")
                if (referer != null) builder.header("Referer", referer)
                client.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    resp.body?.string() ?: throw IllegalStateException("空响应")
                }
            }
        }

    private fun pageUrl(cat: IntlCategory, page: Int): String =
        if (page <= 1) "$BASE/${cat.slug}/" else "$BASE/${cat.slug}/page/$page/"

    suspend fun list(cat: IntlCategory, page: Int = 1): IntlResult<List<IntlItem>> {
        val url = pageUrl(cat, page)
        val html = try {
            get(url)
        } catch (e: Exception) {
            return IntlResult.Error("连不上 mcpedl.org：${e.message ?: "网络错误"}")
        }
        return try {
            val doc = Jsoup.parse(html, url)
            val items = LinkedHashMap<String, IntlItem>()
            for (article in doc.select("article")) {
                val link = article.select("a[href]").firstOrNull { a ->
                    val href = a.attr("abs:href")
                    PAGE_LINK_RE.matches(href) && !SLUGS.any { slug -> href.removeSuffix("/").endsWith("/$slug") }
                } ?: continue
                val href = link.attr("abs:href")
                val title = link.text().trim().ifBlank {
                    article.select("img[alt]").firstOrNull()?.attr("alt")?.trim().orEmpty()
                }
                if (title.isBlank()) continue
                items.putIfAbsent(href, IntlItem(title, href))
            }
            if (items.isEmpty()) IntlResult.Error("没解析到资源，站点结构可能变了")
            else IntlResult.Ok(items.values.toList())
        } catch (e: Exception) {
            IntlResult.Error("解析失败：${e.message}")
        }
    }

    suspend fun detail(url: String): IntlResult<IntlDetail> {
        val html = try {
            get(url)
        } catch (e: Exception) {
            return IntlResult.Error("打不开详情页：${e.message ?: "网络错误"}")
        }
        return try {
            val doc = Jsoup.parse(html, url)
            val title = doc.selectFirst("h1")?.text()?.trim()?.ifBlank { null }
                ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
                ?: "未命名资源"
            val summary = doc.selectFirst("meta[property=og:description]")?.attr("content")?.trim()
                ?: doc.selectFirst("meta[name=description]")?.attr("content")?.trim().orEmpty()
            val text = doc.text()
            val author = Regex("Author:\\s*([A-Za-z0-9_.\\- ]{2,40})").find(text)?.groupValues?.get(1)
                ?.substringBefore("Published")?.trim().orEmpty()
            val published = Regex("Published:\\s*([0-9]{1,2}\\s+[A-Za-z]{3,9}\\s+[0-9]{4})").find(text)
                ?.groupValues?.get(1)?.trim().orEmpty()

            val files = ArrayList<IntlFileEntry>()
            val section = doc.selectFirst("section#download-link")
            val rows = (section ?: doc).select("tr")
            for (row in rows) {
                val tds = row.select("td")
                val name = tds.getOrNull(0)?.text()?.trim().orEmpty()
                val version = tds.getOrNull(1)?.text()?.trim().orEmpty()
                for (form in row.select("form[action*=show_file]")) {
                    val id = form.selectFirst("input[name=file_id]")?.attr("value")?.trim().orEmpty()
                    if (id.isBlank()) continue
                    val postTitle = form.selectFirst("input[name=post_title]")?.attr("value")?.trim().orEmpty()
                    val postUrl = form.selectFirst("input[name=post_url]")?.attr("value")?.trim().orEmpty().ifBlank { url }
                    val kind = form.selectFirst("button")?.text()?.trim().orEmpty().ifBlank { "文件" }
                    val label = if (name.isBlank()) kind else "$name · $kind"
                    if (files.none { it.fileId == id }) {
                        files += IntlFileEntry(label, version, kind, id, postTitle, postUrl)
                    }
                }
            }
            IntlResult.Ok(IntlDetail(url, title, summary, author, published, files))
        } catch (e: Exception) {
            IntlResult.Error("解析详情失败：${e.message}")
        }
    }

    /** POST show_file.php → 中间页 → file.mcpedl.org 直链 */
    suspend fun resolve(entry: IntlFileEntry): IntlResult<IntlResolved> {
        val body = try {
            post(
                "$BASE/show_file.php",
                mapOf(
                    "post_title" to entry.postTitle,
                    "file_id" to entry.fileId,
                    "post_url" to entry.postUrl
                ),
                referer = entry.postUrl
            )
        } catch (e: Exception) {
            return IntlResult.Error("取下载地址失败：${e.message ?: "网络错误"}")
        }
        val link = FILE_RE.find(body)?.value
            ?: Jsoup.parse(body).select("a[href]").map { it.attr("abs:href") }
                .firstOrNull { FILE_RE.matches(it) }
        if (link.isNullOrBlank()) return IntlResult.Error("中间页里没有直链文件，可能已改为外链网盘")

        val nameFromTitle = Regex(
            "<title>Download ([^<]+?\\.(?:mcpack|mcaddon|mcworld|zip))",
            RegexOption.IGNORE_CASE
        ).find(body)?.groupValues?.get(1)?.trim()
        val fallback = link.substringAfterLast('/').substringBefore('?').ifBlank { "resource.mcaddon" }
        val fileName = nameFromTitle?.takeIf { it.contains('.') } ?: fallback
        return IntlResult.Ok(IntlResolved(link, fileName))
    }
}
