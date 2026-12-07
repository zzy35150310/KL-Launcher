package com.kl.launcher.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.intl.INTL_CATEGORIES
import com.kl.launcher.data.intl.IntlItem
import com.kl.launcher.data.intl.IntlResult
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.EmptyState
import com.kl.launcher.ui.components.InfoRow
import com.kl.launcher.ui.components.RiskNote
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

/**
 * 国际版资源列表：分类切换 + 分页加载。数据来自 mcpedl.org（MCPEDL 公开镜像）。
 */
@Composable
fun IntlScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var categoryIndex by remember { mutableStateOf(0) }
    var page by remember { mutableStateOf(1) }
    var items by remember { mutableStateOf<List<IntlItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(cat: Int, p: Int, append: Boolean) {
        scope.launch {
            loading = true
            error = null
            val catDef = INTL_CATEGORIES[cat]
            when (val r = container.intl.list(catDef, p)) {
                is IntlResult.Ok -> {
                    items = if (append) items + r.value.filter { n -> items.none { it.url == n.url } } else r.value
                    page = p
                }
                is IntlResult.Error -> {
                    error = r.message
                    if (!append) items = emptyList()
                }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load(0, 1, false) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0F0C))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            ScreenHeader("国际资源", "MCPEDL 镜像 · 直链直出，不用自己找链接", onBack = onBack)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(INTL_CATEGORIES) { cat ->
                    val index = INTL_CATEGORIES.indexOf(cat)
                    val selected = index == categoryIndex
                    Box(
                        Modifier
                            .background(if (selected) CreeperGreen else Surface2, RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clickable {
                                if (index != categoryIndex) {
                                    categoryIndex = index
                                    items = emptyList()
                                    load(index, 1, false)
                                }
                            }
                    ) {
                        Text(
                            cat.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color(0xFF07130B) else TextSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            when {
                loading && items.isEmpty() -> Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CreeperGreen, strokeWidth = 2.dp)
                }
                error != null && items.isEmpty() -> EmptyState(
                    "拉取失败",
                    "${error}\n\n这个镜像是国外站点，网络不通时请换网络或稍后再试。"
                )
                items.isEmpty() -> EmptyState("没有内容", "换个分类试试")
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(items.chunked(2)) { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowItems.forEach { item ->
                                IntlCard(item) { onOpenDetail(item.url) }
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                            TextButton(onClick = { load(categoryIndex, page + 1, true) }, enabled = !loading) {
                                Text(if (loading) "加载中…" else "加载更多", color = Diamond)
                            }
                        }
                    }
                    item {
                        RiskNote("资源来自 MCPEDL 社区（第三方镜像站），版权归原作者；下载后由 Minecraft 自行导入，本项目不修改游戏文件。")
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.IntlCard(item: IntlItem, onClick: () -> Unit) {
    BlockCard(Modifier.weight(1f), accent = OutlineDim, onClick = onClick) {
        Text(
            item.title,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text("MCPEDL · 国际版基岩", style = MaterialTheme.typography.labelSmall, color = TextDim)
    }
}

/** 国际资源详情：概览 + 逐个文件的下载按钮（点下载时才去换真实直链） */
@Composable
fun IntlDetailScreen(
    container: AppContainer,
    url: String,
    onBack: () -> Unit,
    onOpenWeb: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard: ClipboardManager = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }
    var detail by remember { mutableStateOf<com.kl.launcher.data.intl.IntlDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyFileId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(url) {
        when (val r = container.intl.detail(url)) {
            is IntlResult.Ok -> detail = r.value
            is IntlResult.Error -> error = r.message
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0F0C))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            ScreenHeader(
                detail?.title ?: "资源详情",
                "MCPEDL · 直链下载",
                onBack = onBack,
                actions = {
                    TextButton(onClick = { onOpenWeb(url) }) { Text("原帖", color = Diamond) }
                }
            )
            val d = detail
            if (d == null && error == null) {
                Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CreeperGreen, strokeWidth = 2.dp)
                }
            } else if (error != null) {
                EmptyState("打不开这个资源", "$error\n\n可以直接用「原帖」在网页里看。")
            } else if (d != null) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    item {
                        BlockCard(Modifier.fillMaxWidth(), accent = CreeperGreen) {
                            Text(d.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            if (d.author.isNotBlank()) InfoRow("作者", d.author)
                            if (d.published.isNotBlank()) InfoRow("发布时间", d.published)
                            InfoRow("文件数", "${d.files.size} 个")
                            if (d.summary.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    d.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(url))
                                    scope.launch { snackbar.showSnackbar("已复制资源页链接") }
                                }) { Text("复制链接", color = TextSecondary) }
                                TextButton(onClick = { onOpenWeb(url) }) { Text("浏览器打开", color = TextSecondary) }
                            }
                        }
                    }
                    if (d.files.isEmpty()) {
                        item { EmptyState("没有可下载的文件", "这个页面可能只给了网盘外链，点「原帖」进去看。") }
                    } else {
                        items(d.files) { file ->
                            BlockCard(Modifier.fillMaxWidth(), accent = OutlineDim) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (file.version.isNotBlank()) {
                                            Text("适配 ${file.version}", style = MaterialTheme.typography.labelSmall, color = TextDim)
                                        }
                                    }
                                    StatusPill(file.kindLabel.take(8), if (file.kindLabel.contains("Texture", true)) Gold else Diamond)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        onClick = {
                                            if (busyFileId != null) return@Button
                                            busyFileId = file.fileId
                                            scope.launch {
                                                when (val r = container.intl.resolve(file)) {
                                                    is IntlResult.Ok -> {
                                                        container.downloads.enqueue(r.value.url, r.value.fileName, file.name)
                                                        snackbar.showSnackbar("已加入下载：${r.value.fileName}")
                                                    }
                                                    is IntlResult.Error -> snackbar.showSnackbar(r.message)
                                                }
                                                busyFileId = null
                                            }
                                        },
                                        enabled = busyFileId == null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CreeperGreen,
                                            contentColor = Color(0xFF07130B),
                                            disabledContainerColor = Surface2,
                                            disabledContentColor = TextDim
                                        ),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            if (busyFileId == file.fileId) "取直链中…" else "下载",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    TextButton(onClick = {
                                        if (busyFileId != null) return@TextButton
                                        busyFileId = file.fileId
                                        scope.launch {
                                            when (val r = container.intl.resolve(file)) {
                                                is IntlResult.Ok -> {
                                                    clipboard.setText(AnnotatedString(r.value.url))
                                                    snackbar.showSnackbar("已复制直链，可粘进浏览器或下载器")
                                                }
                                                is IntlResult.Error -> snackbar.showSnackbar(r.message)
                                            }
                                            busyFileId = null
                                        }
                                    }) { Text("复制直链", color = TextSecondary) }
                                }
                            }
                        }
                    }
                    item {
                        RiskNote("下载的是 .mcpack / .mcaddon / .mcworld，装进游戏是「导入内容」，不会替换或修改游戏本体。")
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}
