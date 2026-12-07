package com.kl.launcher.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.prefs.AppSettings
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.CreeperLogo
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ProfileScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsState(initial = AppSettings())
    val library by container.database.library().observeAll().collectAsState(initial = emptyList())
    val downloads by container.downloads.observeAll().collectAsState(initial = emptyList())
    val recent by container.database.history().observeRecent().collectAsState(initial = emptyList())
    var editName by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf(settings.nickname) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val target = File(context.filesDir, "avatar_${System.currentTimeMillis()}.img")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { input.copyTo(it) }
                    }
                    target.absolutePath
                }.getOrNull()
            }
            container.settings.setAvatar(saved)
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0F0C)).statusBarsPadding().padding(horizontal = 16.dp)) {
        ScreenHeader("我的", "本地用户 · 数据不上传", actions = {
            TextButton(onClick = { onNavigate("settings") }) {
                Icon(Icons.Filled.Settings, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
        })

        BlockCard(Modifier.fillMaxWidth(), accent = CreeperGreen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(64.dp).background(Surface2, CircleShape).clickable { avatarPicker.launch(arrayOf("image/*")) },
                    contentAlignment = Alignment.Center
                ) {
                    LocalImage(settings.avatarPath, 64, Modifier)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(settings.nickname, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("点击头像更换 · 本地保存", style = MaterialTheme.typography.labelSmall, color = TextDim)
                    Spacer(Modifier.height(6.dp))
                    StatusPill("LOCAL USER", CreeperGreen)
                }
                TextButton(onClick = { nameDraft = settings.nickname; editName = true }) { Text("改名", color = Diamond) }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCell("资源", library.size.toString(), Modifier.weight(1f))
                StatCell("收藏", library.count { it.favorite }.toString(), Modifier.weight(1f))
                StatCell("下载", downloads.size.toString(), Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BlockCard(Modifier.weight(1f), onClick = { onNavigate("favorites") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Favorite, null, tint = Gold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("我的收藏", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                }
            }
            BlockCard(Modifier.weight(1f), onClick = { onNavigate("settings") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.List, null, tint = Diamond, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("设置中心", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("最近浏览", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        if (recent.isEmpty()) {
            Text("还没有浏览记录。去论坛看看公开帖子吧。", style = MaterialTheme.typography.bodyMedium, color = TextDim, modifier = Modifier.padding(vertical = 12.dp))
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(recent, key = { it.id }) { h ->
                BlockCard(Modifier.fillMaxWidth(), accent = OutlineDim, onClick = { onNavigate("web|${h.url}") }) {
                    Text(h.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${h.subtitle ?: ""} · ${Format.date(h.at)}", style = MaterialTheme.typography.labelSmall, color = TextDim)
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CreeperLogo(36)
                    Spacer(Modifier.height(6.dp))
                    Text("KL Launcher 1.0.0", style = MaterialTheme.typography.labelSmall, color = TextDim)
                    Text("非官方项目 · 与 Mojang / Microsoft 无关联", style = MaterialTheme.typography.labelSmall, color = TextDim)
                }
                Spacer(Modifier.height(bottomPadding))
            }
        }
    }

    if (editName) {
        AlertDialog(
            onDismissRequest = { editName = false },
            containerColor = Color(0xFF141A15),
            title = { Text("修改昵称", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(20) },
                    singleLine = true,
                    label = { Text("昵称") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch { container.settings.setNickname(nameDraft) }
                        editName = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B))
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editName = false }) { Text("取消", color = TextSecondary) } }
        )
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = CreeperGreen)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextDim)
    }
}
