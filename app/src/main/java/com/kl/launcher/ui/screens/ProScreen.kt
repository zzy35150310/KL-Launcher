package com.kl.launcher.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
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
    OfficialServer("Hypixel", "play.hypixel.net", "SMP / 小游戏，需正版微软账号"),
    OfficialServer("The Hive", "play.hivebedrock.network", "小游戏合集，需正版微软账号"),
    OfficialServer("CubeCraft", "play.cubecraft.net", "小游戏与生存，需正版微软账号"),
    OfficialServer("Galaxite", "play.galaxite.net", "竞技小游戏，需正版微软账号"),
    OfficialServer("NetherGames", "play.nethergames.org", "空岛 / 床战 / 小游戏"),
    OfficialServer("Mineville", "play.mineville.org", "生存与小游戏"),
    OfficialServer("Lifeboat", "play.lbsg.net", "老牌小游戏服"),
    OfficialServer("Zeqa", "play.zeqa.net", "1v1 竞技 / 练习")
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
                        Spacer(Modifier.height(10.dp))
                        InstallApkCard(container) { message = it }
                    }
                    Column(Modifier.weight(0.48f)) {
                        Spacer(Modifier.height(8.dp))
                        SectionHeader("正版服务器", "点「连接」直接交给游戏，打不开就复制地址")
                        QuickConnectCard(container, clipboard) { message = it }
                        ServerCards(clipboard, container) { message = it }
                        Spacer(Modifier.height(8.dp))
                        RiskNote(RISK_TEXT + SERVER_TIP)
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
                    Spacer(Modifier.height(10.dp))
                    InstallApkCard(container) { message = it }
                    SectionHeader("正版服务器", "点「连接」直接交给游戏，打不开就复制地址")
                    QuickConnectCard(container, clipboard) { message = it }
                    ServerCards(clipboard, container) { message = it }
                    Spacer(Modifier.height(8.dp))
                    RiskNote(RISK_TEXT + SERVER_TIP)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

private const val SERVER_TIP =
    "服务器连接靠 minecraft:// 深链交给游戏处理；部分版本/渠道不支持该协议，此时会帮你复制地址，进游戏「服务器」里粘上即可。"

private const val RISK_TEXT =
    "国际版在安卓上只通过 Google Play 分发，国内网络与商店环境通常用不了，本启动器不提供任何绕过方式；" +
        "国内能正常获取的是网易代理的中国版。正版账号登录与校验都在游戏内完成，本项目不修改官方 APK。"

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
    val channel = MinecraftManager.storeName(info.installer) ?: info.installer
    BlockCard(Modifier.fillMaxWidth(), accent = if (info.installed) CreeperGreen else Gold) {
        Text(
            when (info.edition) {
                com.kl.launcher.data.minecraft.Edition.GLOBAL -> "国际版已安装"
                com.kl.launcher.data.minecraft.Edition.CN -> "网易中国版已安装"
                com.kl.launcher.data.minecraft.Edition.NONE -> "还没装 Minecraft"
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
                when (info.edition) {
                    com.kl.launcher.data.minecraft.Edition.GLOBAL -> "国际版"
                    com.kl.launcher.data.minecraft.Edition.CN -> "网易中国版"
                    com.kl.launcher.data.minecraft.Edition.NONE -> "未安装"
                },
                if (info.installed) CreeperGreen else Gold
            )
        }
        Spacer(Modifier.height(10.dp))
        InfoRow("包名", info.packageName ?: "—")
        InfoRow("版本号", info.versionName ?: "未安装", if (info.installed) TextPrimary else Redstone)
        InfoRow("安装渠道", channel ?: "侧载 / 未知来源")
        InfoRow("可启动", if (info.launchable) "是" else "否")
        if (info.edition == com.kl.launcher.data.minecraft.Edition.GLOBAL) {
            Spacer(Modifier.height(6.dp))
            Text(
                "国际版由 Google Play 分发，国内无法直接下载或更新；需要的话请自备网络环境与正版微软账号。",
                style = MaterialTheme.typography.labelSmall,
                color = Gold
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    container.minecraft.openStoreSearch("我的世界")
                    onMessage("已在本机应用商店搜索「我的世界」")
                },
                colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B)),
                shape = RoundedCornerShape(6.dp)
            ) { Text("商店搜正版", fontWeight = FontWeight.Bold) }
            TextButton(onClick = { onLaunchGame() }) { Text("启动游戏", color = Diamond) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { container.minecraft.openAppDetails(); onMessage("已打开应用信息") }) {
                Text("应用信息", color = TextSecondary)
            }
            TextButton(onClick = {
                container.minecraft.openWebsite(MinecraftManager.CN_WEBSITE)
                onMessage("已打开 mc.163.com")
            }) { Text("网易官网", color = TextSecondary) }
            TextButton(onClick = {
                container.minecraft.openWebsite(MinecraftManager.GLOBAL_WEBSITE)
                onMessage("已打开 minecraft.net")
            }) { Text("国际官网", color = TextSecondary) }
        }
        if (message != null) {
            Text(message, style = MaterialTheme.typography.labelSmall, color = Diamond)
        }
    }
}

@Composable
private fun ServerCards(clipboard: ClipboardManager, container: AppContainer, onMessage: (String) -> Unit) {
    OFFICIAL_SERVERS.forEach { server ->
        BlockCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), accent = OutlineDim) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(server.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(server.address, style = MaterialTheme.typography.bodyMedium, color = Diamond)
                    Text(server.note, style = MaterialTheme.typography.labelSmall, color = TextDim)
                }
                TextButton(onClick = {
                    if (container.minecraft.openServer(server.address)) {
                        onMessage("已把 ${server.name} 交给游戏连接")
                    } else {
                        clipboard.setText(AnnotatedString(server.address))
                        onMessage("游戏没接这个连接协议，已复制 ${server.address}，进游戏手动添加")
                    }
                }) { Text("连接", color = CreeperGreen) }
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(server.address))
                    onMessage("已复制 ${server.address}")
                }) { Text("复制", color = TextSecondary) }
            }
        }
    }
}

/** 粘贴 IP / 带端口的地址 / minecraft:// 连接链接，一键交给游戏 */
@Composable
private fun QuickConnectCard(
    container: AppContainer,
    clipboard: ClipboardManager,
    onMessage: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    BlockCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), accent = Diamond) {
        Text("用链接直接连", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(
            "支持 play.xxx.net、play.xxx.net:19132，也支持 minecraft://connect?serverUrl=… 这种连接链接",
            style = MaterialTheme.typography.labelSmall,
            color = TextDim
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            singleLine = true,
            placeholder = { Text("粘贴服务器地址或连接链接", color = TextDim) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    val address = input.trim()
                    if (address.isBlank()) {
                        onMessage("先粘一个地址进来")
                    } else if (container.minecraft.openServer(address)) {
                        onMessage("已交给游戏连接")
                    } else {
                        clipboard.setText(AnnotatedString(address))
                        onMessage("没能直接唤起游戏，地址已复制")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CreeperGreen, contentColor = Color(0xFF07130B)),
                shape = RoundedCornerShape(6.dp)
            ) { Text("连接", fontWeight = FontWeight.Bold) }
            TextButton(onClick = {
                val text = clipboard.getText()?.text?.trim().orEmpty()
                if (text.isBlank()) onMessage("剪贴板是空的") else input = text
            }) { Text("读剪贴板", color = TextSecondary) }
        }
    }
}

/** 用户自备的安装包：只做包名校验 + 交给系统安装器，启动器不提供任何下载源 */
@Composable
private fun InstallApkCard(container: AppContainer, onMessage: (String) -> Unit) {
    var picked by remember { mutableStateOf<Uri?>(null) }
    var pkgName by remember { mutableStateOf<String?>(null) }
    var version by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        picked = uri
        val info = container.minecraft.inspectApk(uri)
        if (info == null) {
            pkgName = null
            version = null
            onMessage("读不出这个文件，可能不是有效的 APK")
        } else {
            pkgName = info.packageName
            version = info.versionName
            onMessage("已读取安装包信息")
        }
    }

    BlockCard(Modifier.fillMaxWidth(), accent = Diamond) {
        Text("安装本地安装包", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(
            "选你手上已有的 .apk，这里只校验包名和版本，再交给系统安装器。启动器不提供下载源、不改包、不代签名。",
            style = MaterialTheme.typography.labelSmall,
            color = TextDim
        )
        Spacer(Modifier.height(8.dp))
        if (pkgName != null) {
            InfoRow("包名", pkgName!!)
            InfoRow("版本号", version ?: "未知")
            InfoRow(
                "判定",
                when {
                    pkgName == MinecraftManager.PACKAGE -> "基岩版国际安装包"
                    pkgName!!.startsWith("com.netease.mc") -> "网易中国版安装包"
                    else -> "其他应用，不是 Minecraft"
                },
                if (pkgName == MinecraftManager.PACKAGE || pkgName!!.startsWith("com.netease.mc")) CreeperGreen else Redstone
            )
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { picker.launch(arrayOf("application/vnd.android.package-archive")) },
                shape = RoundedCornerShape(6.dp)
            ) { Text("选择 APK", color = Diamond) }
            TextButton(
                onClick = {
                    val uri = picked
                    when {
                        uri == null -> onMessage("先选一个 APK 文件")
                        !container.minecraft.installApk(uri) ->
                            onMessage("系统没让安装，去设置里允许「安装未知应用」再试")
                        else -> onMessage("已交给系统安装器")
                    }
                },
                enabled = picked != null
            ) { Text("安装", color = if (picked != null) CreeperGreen else TextDim) }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "装完回到这里点「重新检测」，能直接启动并进服务器。正版账号的登录与购买校验都在游戏内完成。",
            style = MaterialTheme.typography.labelSmall,
            color = Gold
        )
    }
}
