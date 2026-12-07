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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.db.DownloadEntity
import com.kl.launcher.data.db.DownloadStatus
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.EmptyState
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
import com.kl.launcher.util.Format
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DownloadsScreen(container: AppContainer, bottomPadding: androidx.compose.ui.unit.Dp) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val all by container.downloads.observeAll().collectAsState(initial = emptyList())
    var filter by remember { mutableStateOf("ALL") }
    var newTask by remember { mutableStateOf(false) }

    val shown = all.filter {
        when (filter) {
            "ACTIVE" -> DownloadStatus.isActive(it.status) && it.status != DownloadStatus.PAUSED
            "PAUSED" -> it.status == DownloadStatus.PAUSED
            "DONE" -> it.status == DownloadStatus.COMPLETED
            "FAILED" -> it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELED
            else -> true
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0F0C))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            ScreenHeader("下载管理", "支持 HTTP Range 断点续传", actions = {
                IconButton(onClick = { newTask = true }) { Icon(Icons.Filled.Add, "新建下载", tint = CreeperGreen) }
            })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf("ALL" to "全部", "ACTIVE" to "下载中", "PAUSED" to "已暂停", "DONE" to "已完成", "FAILED" to "失败")
                items(tabs) { (key, label) ->
                    val selected = filter == key
                    Box(
                        Modifier
                            .background(if (selected) CreeperGreen else Surface2, RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clickableSimple { filter = key }
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color(0xFF07130B) else TextSecondary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (shown.isEmpty()) {
                EmptyState("没有下载任务", "用右上角 + 粘贴 HTTPS 直链下载资源。已完成的任务可以一键导入模组中心。")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    items(shown, key = { it.id }) { task ->
                        DownloadCard(task, container, snackbar)
                    }
                    item { Spacer(Modifier.height(bottomPadding)) }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
        if (newTask) {
            NewDownloadDialog(container, onDismiss = { newTask = false }, onStarted = {
                newTask = false
                scope.launch { snackbar.showSnackbar(it) }
            })
        }
    }
}

@Composable
private fun DownloadCard(task: DownloadEntity, container: AppContainer, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    val (statusText, statusColor) = when (task.status) {
        DownloadStatus.RUNNING -> "下载中" to CreeperGreen
        DownloadStatus.QUEUED -> "排队中" to Diamond
        DownloadStatus.PAUSED -> "已暂停" to Gold
        DownloadStatus.COMPLETED -> "已完成" to CreeperGreen
        DownloadStatus.FAILED -> "失败" to Redstone
        DownloadStatus.CANCELED -> "已取消" to TextDim
        else -> task.status to TextSecondary
    }
    BlockCard(Modifier.fillMaxWidth(), accent = statusColor) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(task.fileName, style = MaterialTheme.typography.labelSmall, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StatusPill(statusText, statusColor)
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { Format.percent(task.bytes, task.totalBytes) },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = statusColor,
            trackColor = Surface2
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                when (task.status) {
                    DownloadStatus.COMPLETED -> Format.bytes(task.bytes)
                    else -> "${Format.bytes(task.bytes)} / ${if (task.totalBytes > 0) Format.bytes(task.totalBytes) else "未知"}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextDim
            )
            if (!task.error.isNullOrBlank()) {
                Text(task.error!!, style = MaterialTheme.typography.labelSmall, color = Redstone, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            when (task.status) {
                DownloadStatus.RUNNING, DownloadStatus.QUEUED -> TextButton(onClick = { scope.launch { container.downloads.pause(task.id) } }) { Text("暂停", color = Gold) }
                DownloadStatus.PAUSED -> TextButton(onClick = { scope.launch { container.downloads.resume(task.id); snackbar.showSnackbar("已继续下载") } }) { Text("继续", color = CreeperGreen) }
                DownloadStatus.FAILED -> TextButton(onClick = { scope.launch { container.downloads.retry(task.id) } }) { Text("重试", color = Diamond) }
                DownloadStatus.COMPLETED -> TextButton(onClick = {
                    scope.launch {
                        val path = task.localPath
                        if (path == null) {
                            snackbar.showSnackbar("文件路径缺失")
                        } else {
                            val r = container.library.importLocal(File(path), task.fileName)
                            snackbar.showSnackbar(r.message)
                        }
                    }
                }) { Text("导入模组中心", color = CreeperGreen) }
                else -> {}
            }
            if (DownloadStatus.isActive(task.status)) {
                TextButton(onClick = { scope.launch { container.downloads.cancel(task.id) } }) { Text("取消", color = Redstone) }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                scope.launch {
                    if (DownloadStatus.isActive(task.status)) container.downloads.cancel(task.id)
                    container.downloads.removeRecord(task.id)
                }
            }) { Icon(Icons.Filled.Delete, "删除记录", tint = TextDim, modifier = Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun NewDownloadDialog(container: AppContainer, onDismiss: () -> Unit, onStarted: (String) -> Unit) {
    var url by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141A15),
        title = { Text("新建下载", color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        if (fileName.isBlank()) fileName = container.downloads.guessName(it)
                    },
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
                    Text(error!!, color = Redstone, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text("仅支持 HTTPS；不代替你下载需要论坛登录的附件。", style = MaterialTheme.typography.labelSmall, color = TextDim)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!url.trim().startsWith("https://")) {
                        error = "只允许 HTTPS 地址"
                        return@Button
                    }
                    scope.launch {
                        val id = container.downloads.enqueue(url.trim(), fileName, fileName)
                        onStarted("已加入下载队列 #$id")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B))
            ) { Text("开始下载") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) } }
    )
}

private fun Modifier.clickableSimple(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
