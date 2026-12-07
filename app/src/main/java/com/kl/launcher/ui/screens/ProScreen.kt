package com.kl.launcher.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.minecraft.MinecraftInfo
import com.kl.launcher.data.minecraft.MinecraftManager
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.InfoRow
import com.kl.launcher.ui.components.RiskNote
import com.kl.launcher.ui.components.ScreenHeader
import com.kl.launcher.ui.components.SectionHeader
import com.kl.launcher.ui.components.StatusPill
import com.kl.launcher.ui.theme.CreeperGreen
import com.kl.launcher.ui.theme.Diamond
import com.kl.launcher.ui.theme.Gold
import com.kl.launcher.ui.theme.OutlineDim
import com.kl.launcher.ui.theme.Redstone
import com.kl.launcher.ui.theme.TextDim
import com.kl.launcher.ui.theme.TextPrimary
import com.kl.launcher.ui.theme.TextSecondary

private data class OfficialServer(val name: String, val address: String, val note: String)

private val OFFICIAL_SERVERS = listOf(
    OfficialServer("Hypixel", "play.hypixel.net", "全球最大基岩版小游戏服，需正版微软账号"),
    OfficialServer("The Hive", "play.hivebedrock.network", "小游戏合集，需正版微软账号"),
    OfficialServer("CubeCraft", "play.cubecraft.net", "小游戏与生存，需正版微软账号"),
    OfficialServer("Galaxite", "play.galaxite.net", "竞技小游戏，需正版微软账号")
)

/** 正版中心：来源判定 + 官方渠道跳转 + 正版服务器列表 */
@Composable
fun ProScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onLaunchGame: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var info by remember { mutableStateOf(MinecraftInfo()) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { info = container.minecraft.info() }

    val official = info.installer == "com.android.vending"

    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
        val wide = maxWidth > 620.dp
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp)) {
                ScreenHeader("正版中心", "来源判定 · 官方渠道 · 正版服务器", onBack = onBack)
            }
            if (wide) {
                Row(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(0.52f)) {
                        Spacer(Modifier.height(8.dp))
                        ProStatusCard(
                            info = info,
                            official = official,
                            message = message,
                            context = context,
                            container = container,
                            onMessage = { message = it },
                            onLaunchGame = onLaunchGame
                        )
                    }
                    Column(Modifier.weight(0.48f)) {
                        Spacer(Modifier.height(8.dp))
                        SectionHeader("正版服务器", "复制地址，进游戏「服务器」里粘贴")
                        ServerCards(clipboard) { message = "已复制 $it" }
                        Spacer(Modifier.height(8.dp))
                        RiskNote(RISK_TEXT)
                        Spacer(Modifier.height(16.dp))
                    }
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(8.dp))
                    ProStatusCard(
                        info = info,
                        official = official,
                        message = message,
                        context = context,
                        container = container,
                        onMessage = { message = it },
                        onLaunchGame = onLaunchGame
                    )
                    SectionHeader("正版服务器", "复制地址，进游戏「服务器」里粘贴")
                    ServerCards(clipboard) { message = "已复制 $it" }
                    Spacer(Modifier.height(8.dp))
                    RiskNote(RISK_TEXT)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

private const val RISK_TEXT =
    "正版判定只看安装来源与版本信息，启动器无法代替游戏做微软账号登录或正版校验；" +
        "登录、联机与验证都在 Minecraft 内完成，本启动器不修改官方 APK、不绕过验证。"

@Composable
private fun ProStatusCard(
    info: MinecraftInfo,
    official: Boolean,
    message: String?,
    context: Context,
    container: AppContainer,
    onMessage: (String) -> Unit,
    onLaunchGame: () -> Unit
) {
    BlockCard(Modifier.fillMaxWidth(), accent = if (official) CreeperGreen else Gold) {
        Text(
            when {
                !info.installed -> "还没装 Minecraft"
                official -> "官方渠道版本"
                else -> "非官方渠道版本"
            },
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusPill(
                if (info.installed) "INSTALLED" else "MISSING",
                if (info.installed) CreeperGreen else Redstone,
                filled = true
            )
            StatusPill(
                if (official) "GOOGLE PLAY" else (info.installer ?: "来源未知"),
                if (official) CreeperGreen else Gold
            )
        }
        Spacer(Modifier.height(10.dp))
        InfoRow("版本号", info.versionName ?: "未安装", if (info.installed) TextPrimary else Redstone)
        InfoRow("安装来源", info.installer ?: "未知（可能是侧载包或第三方商店）")
        InfoRow("可启动", if (info.launchable) "是" else "否")

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    val uri = Uri.parse("market://details?id=${MinecraftManager.PACKAGE}")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        .onFailure {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://play.google.com/store/apps/details?id=${MinecraftManager.PACKAGE}")
                                )
                            )
                        }
                    onMessage("已打开官方商店页面")
                },
                colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B)),
                shape = RoundedCornerShape(6.dp)
            ) { Text("官方商店", fontWeight = FontWeight.Bold) }
            TextButton(onClick = { onLaunchGame() }) { Text("启动游戏", color = Diamond) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { container.minecraft.openAppDetails(); onMessage("已打开应用信息") }) {
                Text("应用信息", color = TextSecondary)
            }
            TextButton(onClick = { container.minecraft.openStorePage(); onMessage("已打开商店页面") }) {
                Text("商店更新", color = TextSecondary)
            }
        }
        if (message != null) {
            Text(message, style = MaterialTheme.typography.labelSmall, color = Diamond)
        }
    }
}

@Composable
private fun ServerCards(clipboard: ClipboardManager, onCopy: (String) -> Unit) {
    OFFICIAL_SERVERS.forEach { server ->
        BlockCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), accent = OutlineDim) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(server.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(server.address, style = MaterialTheme.typography.bodyMedium, color = Diamond)
                    Text(server.note, style = MaterialTheme.typography.labelSmall, color = TextDim)
                }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(server.address))
                    onCopy(server.address)
                }) { Text("复制", color = TextSecondary) }
            }
        }
    }
}
