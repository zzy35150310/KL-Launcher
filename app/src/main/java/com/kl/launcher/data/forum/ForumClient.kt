package com.kl.launcher.data.forum

import com.kl.launcher.data.db.CachedThreadEntity
import com.kl.launcher.data.db.ThreadDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.util.concurrent.TimeUnit

data class ForumCategory(val id: Int, val name: String, val desc: String)

val FORUM_CATEGORIES = listOf(
    ForumCategory(52, "BE附加包", "行为包 / 模组 / Add-on"),
    ForumCategory(53, "BE纹理材质", "资源包 / 材质包"),
    ForumCategory(51, "BE地图", "存档 / 世界 / World"),
    ForumCategory(55, "其他资源", "皮肤、工具与其他"),
    ForumCategory(43, "软件资源", "启动器、工具与软件"),
    ForumCategory(113, "教程中心", "教程与攻略"),
    ForumCategory(41, "闲聊讨论", "玩家交流"),
    ForumCategory(68, "悬赏问答", "提问与解答")
)

data class ForumThreadItem(
    val threadId: String,
    val title: String,
    val author: String,
    val time: String,
    val views: String,
    val replies: String,
    val pinned: Boolean,
    val url: String
)

data class ForumPage(
    val forumId: Int,
    val page: Int,
    val items: List<ForumThreadItem>,
    val fetchedAt: Long
)

data class ForumReply(
    val author: String,
    val time: String,
    val content: String
)

data class ForumAttachment(val name: String, val url: String)

/** 帖子正文里能直接拿到的下载入口 */
enum class DownloadKind(val label: String) {
    DIRECT("直链文件"),
    ATTACHMENT("站内附件"),
    NET_DISK("网盘链接"),
    PAGE("外部页面")
}

data class ForumDownload(
    val label: String,
    val url: String,
    val kind: DownloadKind
) {
    /** 只有直链和站内附件能交给应用自己的下载队列 */
    val autoDownloadable: Boolean get() = kind == DownloadKind.DIRECT || kind == DownloadKind.ATTACHMENT
}


data class ForumThreadDetail(
    val threadId: String,
    val title: String,
    val author: String,
    val publishedAt: String,
    val content: String,
    val replies: List<ForumReply>,
    val attachments: List<ForumAttachment>,
    val downloads: List<ForumDownload> = emptyList(),
    val sourceUrl: String,
    val cached: Boolean = false
)

sealed class ForumResult<out T> {
    data class Ok<T>(val value: T) : ForumResult<T>()
    data class Error(val message: String, val needsWebView: Boolean = true) : ForumResult<Nothing>()
}

/**
 * 只读取苦力怕论坛「公开页面」。robots.txt 允许 forum-*.html / thread-*.html 的抓取，
 * 但 /search.php、/member.php、/api.php 被禁止，因此搜索与登录一律交给 WebView。
 * 请求串行且间隔 >= 3 秒，并做本地缓存，避免对论坛造成压力。
 */
class ForumClient(private val threadDao: ThreadDao) {

    companion object {
        const val BASE = "https://klpbbs.com"
        private const val MIN_INTERVAL_MS = 3000L
        private const val CACHE_TTL_MS = 30 * 60 * 1000L
        private const val UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
        fun forumUrl(forumId: Int, page: Int = 1) = "$BASE/forum-$forumId-$page.html"
        fun threadUrl(threadId: String) = "$BASE/thread-$threadId-1-1.html"
        fun searchUrl() = "$BASE/search.php?mod=forum&mobile=2"
        fun homeUrl() = "$BASE/"
        fun newThreadsUrl() = "$BASE/forum.php?mod=guide&view=newthread&mobile=2"

        private val NET_DISK_HOSTS = listOf(
            "pan.baidu.com", "pan.quark.cn", "lanzou", "lanzn.com", "123pan", "ctfile",
            "weiyun", "aliyundrive", "alipan", "cowtransfer", "115.com", "123684",
            "123865", "mediafire", "mega.nz", "drive.google", "share.weiyun"
        )
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val gate = Mutex()
    private var lastRequestAt = 0L

    private suspend fun fetchHtml(url: String): String = withContext(Dispatchers.IO) {
        gate.withLock {
            val wait = MIN_INTERVAL_MS - (System.currentTimeMillis() - lastRequestAt)
            if (wait > 0) delay(wait)
            lastRequestAt = System.currentTimeMillis()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                resp.body?.string() ?: throw IllegalStateException("空响应")
            }
        }
    }

    suspend fun loadForum(forumId: Int, page: Int = 1): ForumResult<ForumPage> {
        val url = forumUrl(forumId, page)
        val html = try {
            fetchHtml(url)
        } catch (e: Exception) {
            return ForumResult.Error("无法访问论坛公开页面：${e.message ?: "网络错误"}")
        }
        return try {
            val doc = Jsoup.parse(html, url)
            if (isBlockedPage(doc)) {
                return ForumResult.Error("该页面需要登录或被限制访问，请用网页模式浏览", needsWebView = true)
            }
            val items = parseThreadList(doc)
            if (items.isEmpty()) {
                ForumResult.Error("没有解析到公开帖子，论坛页面结构可能已调整，可切换网页模式", needsWebView = true)
            } else {
                ForumResult.Ok(ForumPage(forumId, page, items, System.currentTimeMillis()))
            }
        } catch (e: Exception) {
            ForumResult.Error("解析失败：${e.message}", needsWebView = true)
        }
    }

    private fun parseThreadList(doc: Document): List<ForumThreadItem> {
        val result = ArrayList<ForumThreadItem>()
        for (li in doc.select("li.forumlist_li")) {
            val link = li.selectFirst("a[href^=thread-]") ?: continue
            val href = link.attr("href")
            val id = Regex("thread-(\\d+)").find(href)?.groupValues?.get(1) ?: continue
            if (result.any { it.threadId == id }) continue
            val h2 = link.selectFirst("h2") ?: link
            val titleNode = h2.clone()
            titleNode.select("span.bg_a, span.bg_c, span.bg_e").remove()
            val title = titleNode.text().trim().ifBlank { "（无标题）" }
            val pinned = li.text().contains("置顶") || h2.select("span").any { it.text().contains("置顶") }
            val tops = li.selectFirst("div.forumlist_li_tops")
            val author = tops?.selectFirst("a.top_user")?.text()?.trim() ?: "未知作者"
            val time = tops?.selectFirst("span.bottom_time")?.text()?.trim() ?: ""
            val nums = tops?.selectFirst("span.bottom_views")?.select("em")
            val views = nums?.getOrNull(0)?.text() ?: ""
            val replies = nums?.getOrNull(1)?.text() ?: ""
            result += ForumThreadItem(id, title, author, time, views, replies, pinned, threadUrl(id))
        }
        return result
    }

    suspend fun loadThread(threadId: String, forceRefresh: Boolean = false): ForumResult<ForumThreadDetail> {
        val cached = threadDao.byId(threadId)
        if (!forceRefresh && cached != null && System.currentTimeMillis() - cached.cachedAt < CACHE_TTL_MS) {
            return ForumResult.Ok(toDetail(cached, true))
        }
        val url = threadUrl(threadId)
        val html = try {
            fetchHtml(url)
        } catch (e: Exception) {
            if (cached != null) return ForumResult.Ok(toDetail(cached, true))
            return ForumResult.Error("无法访问帖子：${e.message ?: "网络错误"}")
        }
        return try {
            val doc = Jsoup.parse(html, url)
            if (isBlockedPage(doc)) {
                return ForumResult.Error("该帖子需要登录或权限，请用网页模式打开", needsWebView = true)
            }
            val detail = parseThread(doc, threadId, url)
            if (detail.content.isBlank()) {
                return ForumResult.Error("未解析到帖子正文，可切换网页模式查看", needsWebView = true)
            }
            threadDao.upsert(
                CachedThreadEntity(
                    threadId = detail.threadId,
                    title = detail.title,
                    author = detail.author,
                    publishedAt = detail.publishedAt,
                    content = detail.content,
                    repliesJson = encodeReplies(detail.replies),
                    downloadsJson = encodeDownloads(detail.downloads),
                    sourceUrl = url,
                    cachedAt = System.currentTimeMillis()
                )
            )
            ForumResult.Ok(detail)
        } catch (e: Exception) {
            if (cached != null) ForumResult.Ok(toDetail(cached, true))
            else ForumResult.Error("解析帖子失败：${e.message}")
        }
    }

    private fun parseThread(doc: Document, threadId: String, url: String): ForumThreadDetail {
        val pageTitle = doc.title().substringBefore(" - ").trim()
        val posts = doc.select("div.comiis_postli")
        val first = posts.firstOrNull()
        val author = first?.selectFirst("a.top_user")?.text()?.trim() ?: "未知作者"
        val time = first?.selectFirst("span.kmtime")?.text()?.trim()
            ?: first?.selectFirst("div.comiis_postli_time")?.text()?.trim() ?: ""
        val title = doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() } ?: pageTitle

        val body = first?.selectFirst("div.comiis_message")
        body?.select("script, style, .pstatus, .comiis_modact")?.remove()
        val content = body?.text()?.replace(Regex("\\s{2,}"), "\n\n")?.trim() ?: ""

        val replies = ArrayList<ForumReply>()
        for (i in 1 until posts.size) {
            val p = posts[i]
            val msg = p.selectFirst("div.comiis_message") ?: continue
            msg.select("script, style, .pstatus, .comiis_modact")?.remove()
            val text = msg.text().trim()
            if (text.isBlank()) continue
            replies += ForumReply(
                author = p.selectFirst("a.top_user")?.text()?.trim() ?: "匿名",
                time = p.selectFirst("span.kmtime")?.text()?.trim()
                    ?: p.selectFirst("div.comiis_postli_time")?.text()?.trim() ?: "",
                content = text.take(600)
            )
            if (replies.size >= 20) break
        }

        val attachments = ArrayList<ForumAttachment>()
        doc.select("a[href*=mod=attachment], a[href*=data/attachment], a[href*=attach.php]").forEach { a ->
            val href = a.attr("href")
            if (href.isBlank()) return@forEach
            val abs = absolutize(href)
            val name = a.text().trim().ifBlank { "附件" }
            if (attachments.none { it.url == abs }) attachments += ForumAttachment(name.take(80), abs)
        }

        val downloads = collectDownloads(body, doc)

        return ForumThreadDetail(
            threadId = threadId,
            title = title,
            author = author,
            publishedAt = time,
            content = content,
            replies = replies,
            attachments = attachments,
            downloads = downloads,
            sourceUrl = url
        )
    }

    private fun absolutize(href: String): String = when {
        href.startsWith("http://") || href.startsWith("https://") -> href
        href.startsWith("//") -> "https:$href"
        href.startsWith("/") -> "$BASE$href"
        href.startsWith("./") -> "$BASE/${href.removePrefix("./")}"
        else -> "$BASE/$href"
    }

    /** 从正文里把「下载地址 / 获取模组 / 网盘」这些入口抓出来，能直下的走应用下载队列 */
    private fun collectDownloads(body: Element?, doc: Document): List<ForumDownload> {
        val result = LinkedHashMap<String, ForumDownload>()
        fun put(url: String, text: String) {
            val abs = absolutize(url.trim())
            if (!abs.startsWith("http")) return
            if (abs.contains("klpbbs.com/member.php") || abs.contains("klpbbs.com/search.php")) return
            val kind = classify(abs)
            val label = text.trim()
                .replace(Regex("\\s+"), " ")
                .let { if (it.startsWith("http") || it.isBlank()) hostLabel(abs) else it }
                .take(60)
            result.putIfAbsent(abs, ForumDownload(label, abs, kind))
        }

        body?.select("a[href]")?.forEach { a ->
            val href = a.attr("href").trim()
            if (href.isBlank() || href.startsWith("javascript") || href.startsWith("#")) return@forEach
            put(href, a.text())
        }
        // 有些帖子把链接直接写成纯文本，兜底再扫一遍正文
        val plain = body?.text() ?: ""
        Regex("https?://[^\\s<>\"'，。；）】]+").findAll(plain).forEach { m ->
            put(m.value.trimEnd('.', ',', '，', '）', ';', ')'), "")
        }

        return result.values
            .filter { it.kind != DownloadKind.PAGE || it.label.contains("下载") || it.label.contains("获取") }
            .take(8)
            .toList()
    }

    private fun hostLabel(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains("pan.baidu.com") -> "百度网盘"
            lower.contains("pan.quark.cn") -> "夸克网盘"
            lower.contains("lanzou") || lower.contains("lanzn") -> "蓝奏云"
            lower.contains("123pan") || lower.contains("123684") || lower.contains("123865") -> "123 网盘"
            lower.contains("ctfile") -> "城通网盘"
            lower.contains("aliyundrive") || lower.contains("alipan") -> "阿里云盘"
            lower.contains("weiyun") -> "腾讯微云"
            lower.contains("cowtransfer") -> "奶牛快传"
            lower.contains("mediafire") -> "MediaFire"
            lower.contains("mega.nz") -> "MEGA"
            lower.contains("mcpedl") -> "MCPEDL 原帖"
            lower.contains("github") -> "GitHub"
            else -> url.substringAfter("://").substringBefore('/').take(40)
        }
    }

    private fun classify(url: String): DownloadKind {
        val lower = url.lowercase()
        return when {
            lower.contains("mod=attachment") || lower.contains("attach.php") -> DownloadKind.ATTACHMENT
            Regex("\\.(mcpack|mcaddon|mcworld|mcskin|mctemplate|mcstructure|zip|rar|7z)($|\\?)").containsMatchIn(lower) ->
                DownloadKind.DIRECT
            NET_DISK_HOSTS.any { lower.contains(it) } -> DownloadKind.NET_DISK
            else -> DownloadKind.PAGE
        }
    }

    private fun toDetail(c: CachedThreadEntity, cached: Boolean) = ForumThreadDetail(
        threadId = c.threadId,
        title = c.title,
        author = c.author,
        publishedAt = c.publishedAt,
        content = c.content,
        replies = decodeReplies(c.repliesJson),
        attachments = emptyList(),
        downloads = decodeDownloads(c.downloadsJson),
        sourceUrl = c.sourceUrl,
        cached = cached
    )

    private fun isBlockedPage(doc: Document): Boolean {
        val text = doc.text()
        return text.contains("您需要登录才可以") ||
            text.contains("没有权限") ||
            text.contains("抱歉，本帖要求阅读权限") ||
            doc.selectFirst("form#loginform") != null && doc.select("div.comiis_postli").isEmpty()
    }

    private fun encodeReplies(replies: List<ForumReply>): String {
        val arr = org.json.JSONArray()
        replies.forEach {
            arr.put(org.json.JSONObject().put("a", it.author).put("t", it.time).put("c", it.content))
        }
        return arr.toString()
    }

    private fun encodeDownloads(items: List<ForumDownload>): String {
        val arr = org.json.JSONArray()
        items.forEach {
            arr.put(org.json.JSONObject().put("l", it.label).put("u", it.url).put("k", it.kind.name))
        }
        return arr.toString()
    }

    private fun decodeDownloads(json: String): List<ForumDownload> = runCatching {
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ForumDownload(
                label = o.optString("l"),
                url = o.optString("u"),
                kind = runCatching { DownloadKind.valueOf(o.optString("k")) }.getOrDefault(DownloadKind.PAGE)
            )
        }
    }.getOrDefault(emptyList())

    private fun decodeReplies(json: String): List<ForumReply> = runCatching {
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ForumReply(o.optString("a"), o.optString("t"), o.optString("c"))
        }
    }.getOrDefault(emptyList())
}
