package com.kl.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.minecraft.LaunchResult
import com.kl.launcher.data.minecraft.MinecraftInfo
import com.kl.launcher.data.minecraft.RunningResult
import com.kl.launcher.data.minecraft.RunningState
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.CreeperLogo
import com.kl.launcher.ui.components.InfoRow
import com.kl.launcher.ui.components.LocalImage
import com.kl.launcher.ui.components.MinecraftBackdrop
import com.kl.launcher.ui.components.RiskNote
import com.kl.launcher.ui.components.SectionHeader
import com.kl.launcher.ui.components.StatusPill
import com.kl.launcher.ui.theme.CreeperGreen
import com.kl.launcher.ui.theme.Diamond
import com.kl.launcher.ui.theme.Gold
import com.kl.launcher.ui.theme.Redstone
import com.kl.launcher.ui.theme.Surface2
import com.kl.launcher.ui.theme.TextDim
import com.kl.launcher.ui.theme.TextPrimary
import com.kl.launcher.ui.theme.TextSecondary
import com.kl.launcher.util.Format
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(container: AppContainer, onNavigate: (String) -> Unit, bottomPadding: androidx.compose.ui.unit.Dp) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var info by remember { mutableStateOf(MinecraftInfo()) }
    var running by remember { mutableStateOf(RunningResult(RunningState.UNKNOWN, "检测中")) }
    var nickname by remember { mutableStateOf("史蒂夫") }
    var avatar by remember { mutableStateOf<String?>(null) }
    var hasUsage by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var downloadCount by remember { mutableStateOf(0) }

    suspend fun refresh() {
        info = container.minecraft.info()
        hasUsage = container.minecraft.hasUsageAccess()
        running = container.minecraft.runningState()
        val s = container.settings.settings.first()
        nickname = s.nickname
        avatar = s.avatarPath
        downloadCount = container.database.downloads().activeCount()
    }

    LaunchedEffect(Unit) { refresh() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 620.dp
        MinecraftBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPadding)
        ) {
            Spacer(Modifier.height(10.dp))
            HeaderBar(nickname, avatar, onNavigate)
            Spacer(Modifier.height(8.dp))

            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(0.56f)) {
                        HeroCard(
                            info = info,
                            running = running,
                            message = message,
                            scope = scope,
                            container = container,
                            onMessage = { message = it },
                            onNavigate = onNavigate,
                            onRefresh = { scope.launch { refresh() } }
                        )
                        SectionHeader("快捷入口", "全部功能都在这里")
                        QuickGrid(downloadCount, onNavigate)
                    }
                    Column(Modifier.weight(0.44f)) {
                        StatusCard(info, running, hasUsage, container)
                        Spacer(Modifier.height(10.dp))
                        RiskNote("KL Launcher 是非官方第三方启动器，与 Mojang / Microsoft 无关联：不修改官方 APK、不绕过正版验证。游戏安装包由 MCAPKS 等第三方站点提供，能否装、装完怎么用请自行判断；论坛内容来自苦力怕论坛公开页面。")
                        Spacer(Modifier.height(10.dp))
                        Footer()
                        Spacer(Modifier.height(24.dp))
                    }
                }
            } else {
                HeroCard(
                    info = info,
                    running = running,
                    message = message,
                    scope = scope,
                    container = container,
                    onMessage = { message = it },
                    onNavigate = onNavigate,
                    onRefresh = { scope.launch { refresh() } }
                )
                SectionHeader("快捷入口", "全部功能都在这里")
                QuickGrid(downloadCount, onNavigate)
                StatusCard(info, running, hasUsage, container)
                Spacer(Modifier.height(10.dp))
                RiskNote("KL Launcher 是非官方第三方启动器，与 Mojang / Microsoft 无关联：不修改官方 APK、不绕过正版验证。游戏安装包由 MCAPKS 等第三方站点提供，能否装、装完怎么用请自行判断；论坛内容来自苦力怕论坛公开页面。")
                Spacer(Modifier.height(10.dp))
                Footer()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HeaderBar(nickname: String, avatar: String?, onNavigate: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "KL LAUNCHER",
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Text("基岩版增强启动器 · 苦力怕论坛整合", style = MaterialTheme.typography.labelSmall, color = TextDim)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).background(Surface2, CircleShape).clickable { onNavigate("profile") },
                contentAlignment = Alignment.Center
            ) {
                LocalImage(avatar, 36, Modifier)
            }
            Spacer(Modifier.width(6.dp))
            Text(nickname, style = MaterialTheme.typography.labelSmall, color = TextDim)
            IconButton(onClick = { onNavigate("settings") }) {
                Icon(Icons.Filled.Settings, "设置", tint = TextSecondary)
            }
        }
    }
}

@Composable
private fun HeroCard(
    info: MinecraftInfo,
    running: RunningResult,
    message: String?,
    scope: CoroutineScope,
    container: AppContainer,
    onMessage: (String?) -> Unit,
    onNavigate: (String) -> Unit,
    onRefresh: () -> Unit
) {
    BlockCard(accent = CreeperGreen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CreeperLogo(54)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (info.installed) "Minecraft 已安装" else "尚未检测到 Minecraft",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (info.installed) "基岩版 ${info.versionName ?: "未知版本"}" else "请先通过官方渠道安装基岩版",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(if (info.installed) "READY" else "MISSING", if (info.installed) CreeperGreen else Redstone, filled = true)
                    StatusPill(
                        when (running.state) {
                            RunningState.RUNNING -> "前台运行中"
                            RunningState.NOT_RUNNING -> "未在前台"
                            RunningState.UNKNOWN -> "状态未知"
                        },
                        when (running.state) {
                            RunningState.RUNNING -> CreeperGreen
                            RunningState.NOT_RUNNING -> TextSecondary
                            RunningState.UNKNOWN -> Gold
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    when (container.minecraft.launch()) {
                        LaunchResult.SUCCESS -> onMessage("已发送启动请求")
                        LaunchResult.NOT_INSTALLED -> {
                            onMessage("还没装 Minecraft，去正版中心看获取方式")
                            onNavigate("pro")
                        }
                        LaunchResult.BLOCKED -> {
                            onMessage("系统阻止了启动，已打开应用信息页")
                            container.minecraft.openAppDetails()
                        }
                    }
                    onRefresh()
                },
                Modifier.weight(1f).height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B)),
                shape = RoundedCornerShape(6.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (info.installed) "启动游戏" else "获取 Minecraft", fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, null, Modifier.size(16.dp), tint = TextSecondary)
                Spacer(Modifier.width(4.dp))
                Text("重新检测", color = TextSecondary)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { onNavigate("versions") }) { Text("版本管理", color = TextSecondary) }
            TextButton(onClick = { onNavigate("pro") }) { Text("正版中心", color = Diamond) }
            TextButton(onClick = { container.minecraft.openAppDetails() }) { Text("应用信息", color = TextSecondary) }
        }
        if (message != null) {
            Text(message, style = MaterialTheme.typography.labelSmall, color = Diamond)
        }
    }
}

@Composable
private fun QuickGrid(downloadCount: Int, onNavigate: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickTile("苦力怕论坛", "公开内容 · 一键取资源", Icons.Filled.List, CreeperGreen, Modifier.weight(1f)) { onNavigate("forum") }
        QuickTile("国际资源", "MCPEDL · 直链直出", Icons.Filled.Place, Color(0xFF64B5F6), Modifier.weight(1f)) { onNavigate("intl") }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickTile("模组中心", "导入 / 安装资源", Icons.Filled.Star, Diamond, Modifier.weight(1f)) { onNavigate("mods") }
        QuickTile("下载管理", if (downloadCount > 0) "$downloadCount 个任务进行中" else "断点续传 / 粘贴链接", Icons.Filled.KeyboardArrowDown, Gold, Modifier.weight(1f)) { onNavigate("downloads") }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickTile("我的收藏", "帖子与资源", Icons.Filled.Favorite, Color(0xFFE57373), Modifier.weight(1f)) { onNavigate("favorites") }
        QuickTile("正版中心", "来源判定 · 服务器直连", Icons.Filled.CheckCircle, Color(0xFF9CCC65), Modifier.weight(1f)) { onNavigate("pro") }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickTile("游戏下载", "基岩版安装包 · MCAPKS", Icons.Filled.ShoppingCart, Color(0xFFFFB74D), Modifier.weight(1f)) {
            onNavigate("web/" + android.net.Uri.encode("https://mcapks.net/"))
        }
        QuickTile("设置中心", "主题 / 下载 / 存储", Icons.Filled.Settings, TextSecondary, Modifier.weight(1f)) { onNavigate("settings") }
    }
}

@Composable
private fun StatusCard(
    info: MinecraftInfo,
    running: RunningResult,
    hasUsage: Boolean,
    container: AppContainer
) {
    SectionHeader("游戏状态", "数据来自系统 PackageManager")
    BlockCard(accent = Diamond) {
        InfoRow("安装包", "com.mojang.minecraftpe")
        InfoRow("版本号", info.versionName ?: "未安装", if (info.installed) TextPrimary else Redstone)
        InfoRow("版本代码", if (info.versionCode > 0) info.versionCode.toString() else "—")
        InfoRow("安装来源", info.installer ?: "未知")
        InfoRow("最近更新", if (info.lastUpdateTime > 0) Format.time(info.lastUpdateTime) else "—")
        InfoRow(
            "运行判断",
            when (running.state) {
                RunningState.RUNNING -> "最近 15 分钟到过前台"
                RunningState.NOT_RUNNING -> "最近 15 分钟未到前台"
                RunningState.UNKNOWN -> "未授予使用情况访问权限"
            },
            if (running.state == RunningState.UNKNOWN) Gold else TextSecondary
        )
        if (!hasUsage) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { container.minecraft.openUsageAccessSettings() }) {
                Text("授予“使用情况访问”权限", color = Diamond)
            }
        }
    }
}

@Composable
private fun Footer() {
    Text(
        "KL Launcher 1.0.0 · 第二阶段（横屏 / 资源直取 / 正版中心）",
        style = MaterialTheme.typography.labelSmall,
        color = TextDim
    )
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    BlockCard(modifier, accent = accent, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).background(accent.copy(alpha = 0.12f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextDim)
            }
        }
    }
}
