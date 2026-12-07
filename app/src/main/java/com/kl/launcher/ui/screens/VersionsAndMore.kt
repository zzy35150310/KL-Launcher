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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.db.ResourceCategory
import com.kl.launcher.data.forum.ForumClient
import com.kl.launcher.data.minecraft.LaunchResult
import com.kl.launcher.data.minecraft.MinecraftInfo
import com.kl.launcher.data.minecraft.RunningResult
import com.kl.launcher.data.minecraft.RunningState
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.EmptyState
import com.kl.launcher.ui.components.InfoRow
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
import kotlinx.coroutines.launch

@Composable
fun VersionsScreen(container: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf(MinecraftInfo()) }
    var running by remember { mutableStateOf(RunningResult(RunningState.UNKNOWN, "未知")) }
    var message by remember { mutableStateOf<String?>(null) }
    var hasUsage by remember { mutableStateOf(false) }

    suspend fun refresh() {
        info = container.minecraft.info()
        running = container.minecraft.runningState()
        hasUsage = container.minecraft.hasUsageAccess()
    }
    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0F0C)).statusBarsPadding().padding(horizontal = 16.dp)) {
        ScreenHeader("版本管理", "检测 / 启动 / 兼容性", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            BlockCard(Modifier.fillMaxWidth(), accent = if (info.installed) CreeperGreen else Redstone) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (info.installed) "已安装的基岩版" else "未检测到游戏", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(info.versionName ?: "com.mojang.minecraftpe", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    StatusPill(if (info.installed) "INSTALLED" else "MISSING", if (info.installed) CreeperGreen else Redstone, filled = true)
                }
                Spacer(Modifier.height(10.dp))
                InfoRow("版本名称", info.versionName ?: "—")
                InfoRow("versionCode", if (info.versionCode > 0) info.versionCode.toString() else "—")
                InfoRow("安装来源", info.installer ?: "未知（侧载或系统未记录）")
                InfoRow("最近更新", if (info.lastUpdateTime > 0) Format.time(info.lastUpdateTime) else "—")
                InfoRow("可启动", if (info.launchable) "是（存在 Launcher Intent）" else "否")
                InfoRow(
                    "运行状态",
                    when (running.state) {
                        RunningState.RUNNING -> "可能正在前台运行"
                        RunningState.NOT_RUNNING -> "未在前台"
                        RunningState.UNKNOWN -> "无使用情况权限，无法判断"
                    },
                    if (running.state == RunningState.UNKNOWN) Gold else TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        when (container.minecraft.launch()) {
                            LaunchResult.SUCCESS -> message = "启动请求已发送"
                            LaunchResult.NOT_INSTALLED -> {
                                message = "未安装，正在打开官方商店页"
                                container.minecraft.openStorePage()
                            }
                            LaunchResult.BLOCKED -> {
                                message = "系统拦截，已打开应用信息页"
                                container.minecraft.openAppDetails()
                            }
                        }
                        scope.launch { refresh() }
                    },
                    Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B))
                ) { Text("启动游戏") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { container.minecraft.openStorePage() }) { Text("官方商店页", color = Diamond) }
                    TextButton(onClick = { container.minecraft.openAppDetails() }) { Text("应用信息", color = TextSecondary) }
                    TextButton(onClick = { scope.launch { refresh() } }) { Text("重新检测", color = TextSecondary) }
                }
                if (message != null) Text(message!!, color = Diamond, style = MaterialTheme.typography.labelSmall)
            }

            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = Diamond) {
                Text("启动兼容性检查", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                CheckLine(info.installed, "游戏已安装（PackageManager 可查询）")
                CheckLine(info.launchable, "存在公开的 Launcher Activity")
                CheckLine(hasUsage, "已授予“使用情况访问”权限（仅用于判断运行状态）")
                if (!hasUsage) {
                    TextButton(onClick = { container.minecraft.openUsageAccessSettings() }) {
                        Text("去授予权限", color = Diamond)
                    }
                }
                Spacer(Modifier.height(6.dp))
                RiskNote("启动器只能通过系统 Intent 启动游戏；如果系统或 ROM 拦截，会回退到应用信息页，不会伪造“启动成功”。", Gold)
            }

            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = Gold) {
                Text("可用版本", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "KLLauncher 不分发、不托管、不修改 Minecraft 本体，因此这里不会列出“下载游戏安装包”的按钮。" +
                        "版本安装与更新请使用 Google Play 或你所在地区的官方应用商店。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                Text("官方包名：com.mojang.minecraftpe", style = MaterialTheme.typography.labelSmall, color = TextDim)
            }

            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = CreeperGreen) {
                Text("版本说明", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "启动器读取的是系统安装信息（版本名、版本代码、更新时间、安装器），不会修改 APK，也无法获取游戏内部的版本清单。" +
                        "不同渠道包（Google Play / 亚马逊 / 国内商店）版本号可能不同，以系统显示为准。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CheckLine(ok: Boolean, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (ok) "✔" else "✖", color = if (ok) CreeperGreen else Redstone, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(8.dp))
        Text(text, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun FavoritesScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenThread: (String) -> Unit,
    onOpenResource: (Long) -> Unit
) {
    val favs by container.database.favorites().observeAll().collectAsState(initial = emptyList())
    val library by container.database.library().observeAll().collectAsState(initial = emptyList())
    val favResources = library.filter { it.favorite }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0F0C)).statusBarsPadding().padding(horizontal = 16.dp)) {
        ScreenHeader("我的收藏", "帖子与本地资源", onBack = onBack)
        if (favs.isEmpty() && favResources.isEmpty()) {
            EmptyState("还没有收藏", "在帖子详情点 ♥ 收藏帖子，在资源详情收藏资源。")
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (favs.isNotEmpty()) {
                    Text("论坛帖子 · ${favs.size}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    favs.forEach { f ->
                        BlockCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), accent = Gold, onClick = {
                            val id = Regex("thread-(\\d+)").find(f.url)?.groupValues?.get(1)
                            if (id != null) onOpenThread(id) else onOpenThread("")
                        }) {
                            Text(f.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${f.subtitle ?: ""} · ${Format.date(f.createdAt)}", style = MaterialTheme.typography.labelSmall, color = TextDim)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (favResources.isNotEmpty()) {
                    Text("本地资源 · ${favResources.size}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    favResources.forEach { r ->
                        BlockCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), accent = Diamond, onClick = { onOpenResource(r.id) }) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${ResourceCategory.label(r.category)} · ${Format.bytes(r.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = TextDim)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun AboutScreen(container: AppContainer, onBack: () -> Unit, onOpenWeb: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0F0C)).statusBarsPadding().padding(horizontal = 16.dp)) {
        ScreenHeader("关于", "KL Launcher 第一阶段", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            BlockCard(Modifier.fillMaxWidth(), accent = CreeperGreen) {
                Text("KL Launcher", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text("Minecraft 基岩版启动器 + 苦力怕论坛整合 + 模组管理", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                InfoRow("版本", "1.0.0（第一阶段）")
                InfoRow("最低系统", "Android 8.0 (API 26)")
                InfoRow("技术栈", "Kotlin · Compose · Material3 · Room · OkHttp · Jsoup")
            }
            Spacer(Modifier.height(10.dp))
            RiskNote(
                "本项目是非官方第三方工具，与 Mojang Studios、Microsoft、苦力怕论坛官方均无隶属或授权关系。" +
                    "不提供游戏本体、不修改官方 APK、不绕过正版验证、不提供私服或开服能力。",
                Gold
            )
            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = Diamond) {
                Text("数据与版权", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "论坛帖子、资源与附件版权归原作者及苦力怕论坛所有。启动器仅读取公开页面用于浏览，不绕过登录、验证码、权限或反爬限制。" +
                        "需要登录的搜索、附件下载与回复请前往官方网页。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onOpenWeb(ForumClient.homeUrl()) }) { Text("打开苦力怕论坛", color = Diamond) }
            }
            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = com.kl.launcher.ui.theme.OutlineDim) {
                Text("开源许可", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "OkHttp（Apache-2.0）、Jsoup（MIT）、AndroidX / Jetpack Compose（Apache-2.0）、Room（Apache-2.0）。" +
                        "本应用自身代码可按你的需要用于学习与二次开发。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = CreeperGreen) {
                Text("隐私", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "本地昵称、头像、收藏、下载记录仅保存在设备本地数据库；启动器不收集论坛账号密码，不读取论坛 Cookie。" +
                        "下载使用 HTTPS，日志不记录敏感信息。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
