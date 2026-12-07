package com.kl.launcher.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Create
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.db.LibraryEntity
import com.kl.launcher.data.db.ResourceCategory
import com.kl.launcher.data.library.InstallChannel
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.InfoRow
import com.kl.launcher.ui.components.LocalImage
import com.kl.launcher.ui.components.RiskNote
import com.kl.launcher.ui.components.ScreenHeader
import com.kl.launcher.ui.components.StatusPill
import com.kl.launcher.ui.theme.CreeperGreen
import com.kl.launcher.ui.theme.Diamond
import com.kl.launcher.ui.theme.Gold
import com.kl.launcher.ui.theme.Redstone
import com.kl.launcher.ui.theme.TextDim
import com.kl.launcher.ui.theme.TextPrimary
import com.kl.launcher.ui.theme.TextSecondary
import com.kl.launcher.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ResourceDetailScreen(container: AppContainer, id: Long, onBack: () -> Unit, onDeleted: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var item by remember { mutableStateOf<LibraryEntity?>(null) }
    var showRisk by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        item = container.database.library().byId(id)
    }
    LaunchedEffect(id) { reload() }

    val entity = item
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val current = item ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        File(current.localPath).inputStream().use { it.copyTo(out) }
                    } != null
                }.getOrDefault(false)
            }
            message = if (ok) "已导出到所选位置" else "导出失败"
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0F0C))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "资源详情",
                subtitle = entity?.fileName,
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            entity?.let {
                                container.library.toggleFavorite(it)
                                reload()
                            }
                        }
                    }) {
                        Icon(
                            if (entity?.favorite == true) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            "收藏",
                            tint = if (entity?.favorite == true) Gold else TextSecondary
                        )
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Filled.Delete, "删除", tint = Redstone)
                    }
                }
            )

            if (entity == null) {
                Text("资源不存在或已删除", color = TextSecondary, modifier = Modifier.padding(24.dp))
                return@Column
            }

            BlockCard(accent = CreeperGreen) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LocalImage(entity.iconPath, 72)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(entity.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(ResourceCategory.label(entity.category), CreeperGreen, filled = true)
                            if (!entity.packVersion.isNullOrBlank()) StatusPill("版本 ${entity.packVersion}", TextSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { showRisk = true },
                    Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B)),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("在 Minecraft 中导入", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { container.library.shareIntent(entity)?.let { context.startActivity(it) } },
                        Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, null, Modifier.size(16.dp), tint = TextSecondary)
                        Spacer(Modifier.width(4.dp))
                        Text("分享", color = TextSecondary)
                    }
                    OutlinedButton(
                        onClick = { exportLauncher.launch(entity.fileName) },
                        Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Create, null, Modifier.size(16.dp), tint = TextSecondary)
                        Spacer(Modifier.width(4.dp))
                        Text("导出文件", color = TextSecondary)
                    }
                }
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message!!, color = Diamond, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Spacer(Modifier.height(12.dp))
            BlockCard(accent = Diamond) {
                Text("文件信息", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                InfoRow("分类", ResourceCategory.label(entity.category))
                InfoRow("大小", Format.bytes(entity.sizeBytes))
                InfoRow("最低游戏版本", entity.minEngine ?: "未声明")
                InfoRow("导入时间", Format.time(entity.importedAt))
                InfoRow("文件名", entity.fileName)
                InfoRow("SHA-256", entity.sha256 ?: "未计算")
                InfoRow("存储位置", entity.localPath)
            }

            Spacer(Modifier.height(12.dp))
            RiskNote(
                "安装会把文件通过系统 FileProvider 交给 Minecraft 自行校验并导入，启动器不会改动游戏核心文件，也无法直接写入游戏私有目录。导入失败时请使用“导出文件”，在系统文件管理器中点击该文件。"
            )
            Spacer(Modifier.height(20.dp))
        }

        if (showRisk) {
            AlertDialog(
                onDismissRequest = { showRisk = false },
                containerColor = Color(0xFF141A15),
                title = { Text("安装提示", color = TextPrimary) },
                text = {
                    Text(
                        "即将把 ${entity?.fileName} 交给 Minecraft 导入。\n\n只安装你信任来源的资源；第三方模组可能修改游戏行为或导致存档异常。KL Launcher 仅做文件传递，不修改游戏本体。",
                        color = TextSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showRisk = false
                            val outcome = entity?.let { container.library.install(it) }
                            message = outcome?.message
                            if (outcome?.channel != InstallChannel.FAILED) {
                                scope.launch { entity?.let { container.database.library().markInstalled(it.id) } }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B))
                    ) { Text("继续安装") }
                },
                dismissButton = { TextButton(onClick = { showRisk = false }) { Text("取消", color = TextSecondary) } }
            )
        }

        if (showDelete) {
            AlertDialog(
                onDismissRequest = { showDelete = false },
                containerColor = Color(0xFF141A15),
                title = { Text("删除资源", color = TextPrimary) },
                text = { Text("会同时删除应用私有目录中的文件，操作不可撤销。", color = TextSecondary) },
                confirmButton = {
                    Button(
                        onClick = {
                            showDelete = false
                            scope.launch {
                                entity?.let { container.library.delete(it) }
                                onDeleted()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Redstone)
                    ) { Text("删除") }
                },
                dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消", color = TextSecondary) } }
            )
        }
    }
}
