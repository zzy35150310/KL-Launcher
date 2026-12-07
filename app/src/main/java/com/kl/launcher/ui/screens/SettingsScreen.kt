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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kl.launcher.BuildConfig
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.forum.ForumClient
import com.kl.launcher.data.prefs.AppSettings
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.InfoRow
import com.kl.launcher.ui.components.RiskNote
import com.kl.launcher.ui.components.ScreenHeader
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
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenWeb: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsState(initial = AppSettings())
    var cacheSize by remember { mutableStateOf(0L) }
    var showUpdate by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }

    suspend fun refreshCache() {
        cacheSize = withContext(Dispatchers.IO) {
            context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }
    LaunchedEffect(Unit) { refreshCache() }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0F0C)).statusBarsPadding().padding(horizontal = 16.dp)) {
        ScreenHeader("设置中心", "主题 / 下载 / 存储 / 关于", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {

            BlockCard(Modifier.fillMaxWidth(), accent = CreeperGreen) {
                Text("外观主题", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("dark" to "深色", "light" to "浅色", "auto" to "自动").forEach { (mode, label) ->
                        val selected = settings.themeMode == mode
                        Box(
                            Modifier
                                .background(if (selected) CreeperGreen else Surface2, RoundedCornerShape(4.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .clickable { scope.launch { container.settings.setTheme(mode) } }
                        ) {
                            Text(label, color = if (selected) Color(0xFF07130B) else TextSecondary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = Diamond) {
                Text("下载与安装", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                SettingSwitch("仅 Wi-Fi 下载", "移动网络下不自动开始下载，可避免流量消耗", settings.downloadWifiOnly) {
                    scope.launch { container.settings.setWifiOnly(it) }
                }
                SettingSwitch("安装前风险提示", "每次把资源交给 Minecraft 前提醒第三方资源风险", settings.warnBeforeInstall) {
                    scope.launch { container.settings.setWarnInstall(it) }
                }
                SettingSwitch("论坛原生浏览", "关闭后论坛入口直接用官方网页模式", settings.forumNativeBrowse) {
                    scope.launch { container.settings.setForumNative(it) }
                }
            }

            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = Gold) {
                Text("存储", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                InfoRow("下载目录", "应用私有 downloads/（无需存储权限）")
                InfoRow("资源库目录", "应用私有 library/")
                InfoRow("缓存占用", Format.bytes(cacheSize))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                                }
                                refreshCache()
                                toast = "缓存已清理"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Surface2, contentColor = TextPrimary)
                    ) { Text("清理缓存") }
                    TextButton(onClick = { onNavigate("downloads") }) { Text("下载管理", color = Diamond) }
                }
                Spacer(Modifier.height(6.dp))
                RiskNote("Android 10+ 分区存储下，启动器不能直接写入 Minecraft 的私有目录，因此资源以“交给系统/Minecraft 导入”或“导出文件”方式处理。", Gold)
            }

            Spacer(Modifier.height(10.dp))
            BlockCard(Modifier.fillMaxWidth(), accent = OutlineDim) {
                Text("关于与支持", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                SettingLink("关于 KL Launcher", "版本、技术栈与免责声明") { onNavigate("about") }
                SettingLink("检查更新", "当前版本 v${BuildConfig.VERSION_NAME}") { showUpdate = true }
                SettingLink("反馈入口", "前往苦力怕论坛站务区反馈（官方网页）") {
                    onOpenWeb("https://klpbbs.com/forum.php?forumlist=1&mobile=2")
                }
                SettingLink("论坛网页版", "登录、搜索、下载附件都在官方网页完成") {
                    onOpenWeb(ForumClient.homeUrl())
                }
            }

            if (toast != null) {
                Spacer(Modifier.height(8.dp))
                Text(toast!!, color = CreeperGreen, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showUpdate) {
        AlertDialog(
            onDismissRequest = { showUpdate = false },
            containerColor = Color(0xFF141A15),
            title = { Text("检查更新", color = TextPrimary) },
            text = {
                Text(
                    "当前版本：${BuildConfig.VERSION_NAME}（versionCode ${BuildConfig.VERSION_CODE}）\n\n" +
                        "更新清单服务属于第二阶段（官方网站），目前尚未部署，因此这里不会伪造“已是最新版本”的结论。\n\n" +
                        "现阶段请从你获取 APK 的同一渠道更新。",
                    color = TextSecondary
                )
            },
            confirmButton = { TextButton(onClick = { showUpdate = false }) { Text("知道了", color = CreeperGreen) } }
        )
    }
}

@Composable
private fun SettingSwitch(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(desc, style = MaterialTheme.typography.labelSmall, color = TextDim)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CreeperGreen,
                checkedTrackColor = CreeperGreen.copy(alpha = 0.4f),
                uncheckedThumbColor = TextDim,
                uncheckedTrackColor = Surface2
            )
        )
    }
}

@Composable
private fun SettingLink(title: String, desc: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(desc, style = MaterialTheme.typography.labelSmall, color = TextDim)
        }
        Text("›", color = TextSecondary, style = MaterialTheme.typography.headlineMedium)
    }
}
