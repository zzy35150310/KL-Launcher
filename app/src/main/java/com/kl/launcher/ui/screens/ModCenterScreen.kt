package com.kl.launcher.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.db.LibraryEntity
import com.kl.launcher.data.db.ResourceCategory
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.EmptyState
import com.kl.launcher.ui.components.LocalImage
import com.kl.launcher.ui.components.ScreenHeader
import com.kl.launcher.ui.components.StatusPill
import com.kl.launcher.ui.theme.CreeperGreen
import com.kl.launcher.ui.theme.Diamond
import com.kl.launcher.ui.theme.Gold
import com.kl.launcher.ui.theme.OutlineDim
import com.kl.launcher.ui.theme.Surface2
import com.kl.launcher.ui.theme.TextDim
import com.kl.launcher.ui.theme.TextPrimary
import com.kl.launcher.ui.theme.TextSecondary
import com.kl.launcher.util.Format
import kotlinx.coroutines.launch

@Composable
fun ModCenterScreen(container: AppContainer, onOpenResource: (Long) -> Unit, bottomPadding: androidx.compose.ui.unit.Dp) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var category by remember { mutableStateOf("ALL") }
    var query by remember { mutableStateOf("") }
    var showUrlDialog by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val all by container.database.library().observeAll().collectAsState(initial = emptyList())

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            var ok = 0
            var fail = 0
            var lastMessage = ""
            uris.forEach { uri ->
                val result = container.library.import(uri)
                if (result.ok) ok++ else fail++
                lastMessage = result.message
                result.inspection?.warnings?.takeIf { it.isNotEmpty() }?.let {
                    lastMessage += "（${it.first()}）"
                }
            }
            importing = false
            snackbar.showSnackbar(if (fail == 0) "成功导入 $ok 个资源" else "$lastMessage（成功 $ok / 失败 $fail）")
        }
    }

    val filtered = all.filter { item ->
        (category == "ALL" || item.category == category) &&
            (query.isBlank() || item.title.contains(query, true) || item.fileName.contains(query, true))
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0F0C))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)
        ) {
            ScreenHeader("模组中心", "本地资源库 · 导入 / 安装 / 管理", actions = {
                IconButton(onClick = { showUrlDialog = true }) { Icon(Icons.Filled.Share, "从链接下载", tint = Diamond) }
                IconButton(onClick = {
                    picker.launch(arrayOf(
                        "application/octet-stream",
                        "application/zip",
                        "application/x-minecraft-mcpack",
                        "application/x-minecraft-mcaddon",
                        "application/x-minecraft-mcworld"
                    ))
                }) { Icon(Icons.Filled.Add, "导入资源", tint = CreeperGreen) }
            })

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索资源标题 / 文件名", color = TextDim) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextDim) },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CreeperGreen,
                    unfocusedBorderColor = OutlineDim,
                    focusedContainerColor = Surface2,
                    unfocusedContainerColor = Surface2
                )
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ALL") + ResourceCategory.all) { c ->
                    val label = if (c == "ALL") "全部" else ResourceCategory.label(c)
                    val selected = category == c
                    Box(
                        Modifier
                            .background(
                                if (selected) CreeperGreen else Surface2,
                                RoundedCornerShape(4.dp)
                            )
                            .border(1.dp, if (selected) CreeperGreen else OutlineDim, RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clickable { category = c }
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color(0xFF07130B) else TextSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (importing) {
                Text("正在校验并导入…", style = MaterialTheme.typography.labelSmall, color = Gold)
            }
            Text(
                "共 ${filtered.size} 个资源 · 文件保存在应用私有目录，不上传服务器",
                style = MaterialTheme.typography.labelSmall,
                color = TextDim
            )
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyState(
                    "资源库还是空的",
                    "点击右上角 + 从文件管理器导入 .mcpack / .mcaddon / .mcworld，或用链接按钮粘贴 HTTPS 直链下载。内置浏览只展示论坛公开帖子，不代替你下载需要登录的附件。"
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    items(filtered, key = { it.id }) { item ->
                        ResourceRow(item, onClick = { onOpenResource(item.id) })
                    }
                    item { Spacer(Modifier.height(bottomPadding)) }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))

        if (showUrlDialog) {
            UrlDownloadDialog(
                container = container,
                onDismiss = { showUrlDialog = false },
                onStarted = { msg ->
                    showUrlDialog = false
                    scope.launch { snackbar.showSnackbar(msg) }
                }
            )
        }
    }
}

@Composable
fun ResourceRow(item: LibraryEntity, onClick: () -> Unit) {
    BlockCard(
        Modifier.fillMaxWidth(),
        accent = when (item.category) {
            ResourceCategory.MAP -> Gold
            ResourceCategory.TEXTURE -> Diamond
            ResourceCategory.ADDON -> Color(0xFF9C7BFF)
            else -> CreeperGreen
        },
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LocalImage(item.iconPath, 52)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(ResourceCategory.label(item.category), CreeperGreen)
                    if (!item.packVersion.isNullOrBlank()) StatusPill("v${item.packVersion}", TextSecondary)
                    if (item.favorite) StatusPill("★", Gold)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "${Format.bytes(item.sizeBytes)} · ${item.fileName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text("›", color = TextSecondary, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun UrlDownloadDialog(
    container: AppContainer,
    onDismiss: () -> Unit,
    onStarted: (String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141A15),
        title = { Text("从直链下载", color = TextPrimary) },
        text = {
            Column {
                Text(
                    "仅支持 https:// 直链，服务器需支持 HTTP Range 才能断点续传。需要登录的论坛附件请在网页中登录后自行下载。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; if (fileName.isBlank()) fileName = container.downloads.guessName(it) },
                    label = { Text("HTTPS 文件地址") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("保存文件名（含扩展名）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = Color(0xFFE57373), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val u = url.trim()
                    if (!u.startsWith("https://")) {
                        error = "只允许 HTTPS 地址"
                        return@Button
                    }
                    scope.launch {
                        val id = container.downloads.enqueue(u, fileName, fileName)
                        onStarted("已加入下载队列 #$id")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B))
            ) { Text("开始下载") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) }
        }
    )
}

