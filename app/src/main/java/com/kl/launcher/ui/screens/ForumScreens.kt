package com.kl.launcher.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.db.FavoriteEntity
import com.kl.launcher.data.db.FavoriteType
import com.kl.launcher.data.db.HistoryEntity
import com.kl.launcher.data.forum.FORUM_CATEGORIES
import com.kl.launcher.data.forum.ForumClient
import com.kl.launcher.data.forum.ForumResult
import com.kl.launcher.data.forum.ForumThreadDetail
import com.kl.launcher.data.forum.ForumThreadItem
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.EmptyState
import com.kl.launcher.ui.components.RiskNote
import com.kl.launcher.ui.components.ScreenHeader
import com.kl.launcher.ui.components.ScreenHeader
import com.kl.launcher.ui.components.StatusPill
import com.kl.launcher.ui.theme.CreeperGreen
import com.kl.launcher.ui.theme.Diamond
import com.kl.launcher.ui.theme.Gold
import com.kl.launcher.ui.theme.OutlineDim
import com.kl.launcher.ui.theme.Redstone
import com.kl.launcher.ui.theme.Surface2
import com.kl.launcher.ui.theme.TextDim
import com.kl.launcher.ui.theme.TextPrimary
import com.kl.launcher.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun ForumScreen(
    container: AppContainer,
    onOpenThread: (ForumThreadItem) -> Unit,
    onOpenWeb: (String) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    var categoryId by remember { mutableStateOf(FORUM_CATEGORIES.first().id) }
    var threads by remember { mutableStateOf<List<ForumThreadItem>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var fetchedAt by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun load(reset: Boolean) {
        loading = true
        error = null
        val target = if (reset) 1 else page + 1
        when (val r = container.forum.loadForum(categoryId, target)) {
            is ForumResult.Ok -> {
                threads = if (reset) r.value.items else threads + r.value.items
                page = target
                fetchedAt = r.value.fetchedAt
            }
            is ForumResult.Error -> error = r.message
        }
        loading = false
    }

    LaunchedEffect(categoryId) { load(true) }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0F0C)).statusBarsPadding().padding(horizontal = 16.dp)) {
        ScreenHeader("苦力怕论坛", "只读浏览公开页面 · 请求间隔 3 秒", actions = {
            IconButton(onClick = { onOpenWeb(ForumClient.searchUrl()) }) { Icon(Icons.Filled.Search, "搜索", tint = TextSecondary) }
            IconButton(onClick = { onOpenWeb(ForumClient.homeUrl()) }) { Icon(Icons.Filled.List, "网页模式", tint = Diamond) }
        })

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FORUM_CATEGORIES, key = { it.id }) { cat ->
                val selected = cat.id == categoryId
                Box(
                    Modifier
                        .background(if (selected) CreeperGreen else Surface2, RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clickable { categoryId = cat.id }
                ) {
                    Text(cat.name, style = MaterialTheme.typography.labelLarge, color = if (selected) Color(0xFF07130B) else TextSecondary)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = CreeperGreen, trackColor = Surface2)
        Spacer(Modifier.height(6.dp))

        if (error != null) {
            BlockCard(Modifier.fillMaxWidth(), accent = Gold) {
                Text("暂时无法原生加载", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(error!!, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { scope.launch { load(true) } },
                        colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B))
                    ) { Text("重试") }
                    TextButton(onClick = { onOpenWeb(ForumClient.forumUrl(categoryId)) }) {
                        Text("用网页模式打开", color = Diamond)
                    }
                }
            }
        }

        if (!loading && threads.isEmpty() && error == null) {
            EmptyState("没有公开帖子", "换个分类试试，或使用网页模式浏览。")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(threads, key = { it.threadId }) { thread ->
                    ThreadRow(thread) { onOpenThread(thread) }
                }
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (loading) {
                            Text("正在请求公开页面…", color = TextDim, style = MaterialTheme.typography.labelSmall)
                        } else {
                            TextButton(onClick = { scope.launch { load(false) } }) {
                                Text("加载第 ${page + 1} 页", color = TextSecondary)
                            }
                        }
                        if (fetchedAt != null) {
                            Text(
                                "内容来自 klpbbs.com 公开页面 · ${com.kl.launcher.util.Format.date(fetchedAt!!)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextDim
                            )
                        }
                        Spacer(Modifier.height(bottomPadding))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadRow(thread: ForumThreadItem, onClick: () -> Unit) {
    BlockCard(Modifier.fillMaxWidth(), accent = if (thread.pinned) Gold else CreeperGreen, onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (thread.pinned) StatusPill("置顶", Gold)
                    if (thread.replies.isNotBlank()) StatusPill("回复 ${thread.replies}", TextSecondary)
                    if (thread.views.isNotBlank()) StatusPill("浏览 ${thread.views}", TextSecondary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    thread.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${thread.author} · ${thread.time}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDim
                )
            }
            Text("›", color = TextSecondary, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
fun ThreadDetailScreen(
    container: AppContainer,
    threadId: String,
    fallbackUrl: String,
    onBack: () -> Unit,
    onOpenWeb: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var message by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<ForumThreadDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var favorite by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }

    LaunchedEffect(threadId, refreshTick) {
        loading = true
        error = null
        when (val r = container.forum.loadThread(threadId, forceRefresh = refreshTick > 0)) {
            is ForumResult.Ok -> {
                detail = r.value
                container.database.history().insert(
                    HistoryEntity(
                        kind = "THREAD",
                        title = r.value.title,
                        subtitle = r.value.author,
                        url = r.value.sourceUrl
                    )
                )
            }
            is ForumResult.Error -> error = r.message
        }
        favorite = container.database.favorites().find(FavoriteType.THREAD, threadId) != null
        loading = false
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0F0C)).statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                "帖子详情",
                detail?.let { "${it.author} · ${it.publishedAt}" } ?: threadId,
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            val d = detail ?: return@launch
                            if (favorite) {
                                container.database.favorites().remove(FavoriteType.THREAD, threadId)
                            } else {
                                container.database.favorites().insert(
                                    FavoriteEntity(
                                        type = FavoriteType.THREAD,
                                        refId = threadId,
                                        title = d.title,
                                        subtitle = d.author,
                                        url = d.sourceUrl
                                    )
                                )
                            }
                            favorite = !favorite
                        }
                    }) {
                        Icon(
                            if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            "收藏",
                            tint = if (favorite) Gold else TextSecondary
                        )
                    }
                    IconButton(onClick = { onOpenWeb(detail?.sourceUrl ?: fallbackUrl) }) {
                        Icon(Icons.Filled.Share, "在论坛中打开", tint = Diamond)
                    }
                }
            )
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = CreeperGreen, trackColor = Surface2)

        if (error != null && detail == null) {
            Column(Modifier.padding(16.dp)) {
                RiskNote(error!!, Gold)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onOpenWeb(fallbackUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B))
                ) { Text("用网页模式打开") }
            }
        }

        detail?.let { d ->
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                BlockCard(Modifier.fillMaxWidth(), accent = CreeperGreen) {
                    Text(d.title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(d.author, Diamond)
                        if (d.publishedAt.isNotBlank()) StatusPill(d.publishedAt, TextSecondary)
                        if (d.cached) StatusPill("本地缓存", Gold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(d.content, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                    if (d.downloads.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("获取资源", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "能直下的会进应用下载队列；网盘链接需要你在网页里登录网盘再取文件。",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextDim
                        )
                        Spacer(Modifier.height(6.dp))
                        d.downloads.forEach { dl ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        dl.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        dl.kind.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (dl.kind) {
                                            com.kl.launcher.data.forum.DownloadKind.DIRECT,
                                            com.kl.launcher.data.forum.DownloadKind.ATTACHMENT -> CreeperGreen
                                            com.kl.launcher.data.forum.DownloadKind.NET_DISK -> Gold
                                            else -> TextDim
                                        }
                                    )
                                }
                                if (dl.autoDownloadable) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val name = container.downloads.guessName(dl.url)
                                                container.downloads.enqueue(dl.url, name, "${d.title} · ${dl.label}")
                                                message = "已加入下载队列：$name"
                                            }
                                        },
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CreeperGreen,
                                            contentColor = Color(0xFF07130B)
                                        ),
                                        shape = RoundedCornerShape(6.dp)
                                    ) { Text("下载") }
                                } else {
                                    TextButton(onClick = {
                                        clipboard.setText(AnnotatedString(dl.url))
                                        message = "链接已复制"
                                    }) { Text("复制", color = TextSecondary) }
                                    TextButton(onClick = { onOpenWeb(dl.url) }) { Text("打开", color = Diamond) }
                                }
                            }
                        }
                        if (message != null) {
                            Text(message!!, style = MaterialTheme.typography.labelSmall, color = Diamond)
                        }
                    }
                    if (d.attachments.isNotEmpty() && d.downloads.isEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("附件", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        d.attachments.take(8).forEach { att ->
                            TextButton(onClick = { onOpenWeb(att.url) }) {
                                Text("📎 ${att.name}", color = Diamond, maxLines = 1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (d.replies.isEmpty()) {
                    Text("暂未解析到公开回复，可能需要在论坛登录后查看。", style = MaterialTheme.typography.labelSmall, color = TextDim)
                } else {
                    Text("公开回复 · ${d.replies.size}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    d.replies.forEach { reply ->
                        BlockCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), accent = OutlineDim) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(reply.author, style = MaterialTheme.typography.labelLarge, color = Diamond)
                                Spacer(Modifier.width(8.dp))
                                Text(reply.time, style = MaterialTheme.typography.labelSmall, color = TextDim)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(reply.content, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                RiskNote("内容来自苦力怕论坛公开页面，版权归原作者与论坛所有。登录、积分下载、隐藏内容请前往官方网页操作。")
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { refreshTick++ }) { Text("刷新", color = TextSecondary) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(
    url: String,
    title: String,
    onBack: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onDownload: ((url: String, fileName: String) -> Unit)? = null
) {
    var currentUrl by remember { mutableStateOf(url) }
    var progress by remember { mutableStateOf(0) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val context = LocalContext.current

    BackHandler {
        if (webView?.canGoBack() == true) webView?.goBack() else onBack()
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0F0C)).statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title,
                currentUrl,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { onOpenExternal(currentUrl) }) {
                        Icon(Icons.Filled.Share, "浏览器打开", tint = Diamond)
                    }
                }
            )
        }
        LinearProgressIndicator(
            progress = { progress / 100f },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = CreeperGreen,
            trackColor = Surface2
        )
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.loadsImagesAutomatically = true
                    // 不加 App 后缀：123 云盘这类站点会拦「非浏览器」的 UA，导致下载按钮点了没反应
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            url?.let { currentUrl = it }
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }
                    }
                    // 网页里的下载交给 App 的下载队列，这样 APK 不会被浏览器安全策略拦掉，
                    // 也能断点续传、在「下载管理」里看到进度。
                    setDownloadListener { dlUrl, _, contentDisposition, mimetype, _ ->
                        if (dlUrl.startsWith("blob:") || dlUrl.startsWith("data:")) return@setDownloadListener
                        val name = android.webkit.URLUtil.guessFileName(dlUrl, contentDisposition, mimetype)
                        if (onDownload != null) onDownload(dlUrl, name)
                        else android.widget.Toast.makeText(
                            ctx, "这个链接需要复制到浏览器下载", android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                    loadUrl(url)
                    webView = this
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { }
        )
    }
}
