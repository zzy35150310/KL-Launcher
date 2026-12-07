package com.kl.launcher.ui.screens

import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.mcapks.McArch
import com.kl.launcher.data.mcapks.McDownloadSource
import com.kl.launcher.data.mcapks.McVersion
import com.kl.launcher.ui.components.BlockCard
import com.kl.launcher.ui.components.EmptyState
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
import kotlinx.coroutines.launch

/**
 * 版本下载：按本机架构自动筛出能装的基岩版，选版本 → 给出对应架构的网盘地址。
 *
 * 站点只提供网盘链接，没有 APK 直链，所以最后一步是跳到网盘页面，
 * 网盘里再点下载。这里能做的是把「哪个版本 / 哪个架构」替用户选对。
 */
@Composable
fun VersionDownloadScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenWeb: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    val abi = remember { Build.SUPPORTED_ABIS?.toList() ?: emptyList() }
    val myArch = remember { McArch.fromAbis(abi) }

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var versions by remember { mutableStateOf<List<McVersion>>(emptyList()) }
    var onlyStable by remember { mutableStateOf(false) }

    // 选中某个版本后，装它的下载来源
    var picked by remember { mutableStateOf<McVersion?>(null) }
    var sources by remember { mutableStateOf<List<McDownloadSource>>(emptyList()) }
    var srcLoading by remember { mutableStateOf(false) }
    var srcError by remember { mutableStateOf<String?>(null) }
    var srcArch by remember { mutableStateOf(myArch) }

    fun loadSources(v: McVersion, type: String) {
        scope.launch {
            srcLoading = true
            srcError = null
            sources = emptyList()
            runCatching { container.mcapks.downloads(v.version, type) }
                .onSuccess { list ->
                    // 123 云盘实测免登录可直接下（另外几家要登录或客户端），排到最前面
                    sources = list.sortedBy { if (it.name.contains("123")) 0 else 1 }
                }
                .onFailure { srcError = it.message ?: "取不到下载地址" }
            srcLoading = false
        }
    }

    LaunchedEffect(Unit) {
        runCatching { container.mcapks.versions() }
            .onSuccess { versions = it }
            .onFailure { error = it.message ?: "拉不到版本列表" }
        loading = false
    }

    val shown = remember(versions, onlyStable) {
        if (onlyStable) versions.filter { !it.beta } else versions
    }
    val latestStable = remember(versions) { versions.firstOrNull { !it.beta } }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F0C))
            .statusBarsPadding()
    ) {
        Row(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                "版本下载",
                "按你的机型自动筛选 · 数据来自 MCAPKS",
                onBack = onBack
            )
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── 本机信息 ──
            item {
                BlockCard(accent = Diamond) {
                    Text(
                        "这台机器",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    InfoRow("架构", McArch.label(myArch), CreeperGreen)
                    InfoRow("原始 ABI", abi.joinToString(", ").ifBlank { "未知" })
                    InfoRow("系统", "Android ${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）")
                    InfoRow("机型", "${Build.MANUFACTURER} ${Build.MODEL}")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "下面的版本已经按 ${McArch.label(myArch)} 筛选，列出的下载地址都是这个架构的包。",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            // ── 一键推荐 ──
            if (latestStable != null) {
                item {
                    BlockCard(accent = CreeperGreen) {
                        Text(
                            "推荐",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "最新正式版 ${latestStable.version}",
                            color = TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${latestStable.date} · ${latestStable.size}",
                            color = TextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                picked = latestStable
                                srcArch = myArch
                                loadSources(latestStable, myArch)
                            }) {
                                Text("取下载地址", color = CreeperGreen)
                            }
                        }
                    }
                }
            }

            // ── 筛选 ──
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SwitchChip("全部", !onlyStable) { onlyStable = false }
                    SwitchChip("只要正式版", onlyStable) { onlyStable = true }
                    Spacer(Modifier.weight(1f))
                    Text("${shown.size} 个", color = TextDim, fontSize = 12.sp)
                }
            }

            // ── 选中的版本 → 下载来源 ──
            if (picked != null) {
                item {
                    val v = picked!!
                    BlockCard(accent = Gold) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "版本 ${v.version}",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(8.dp))
                            if (v.beta) Badge("测试版", Gold)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { picked = null; sources = emptyList() }) {
                                Text("收起", color = TextDim)
                            }
                        }
                        Text("${v.date} · ${v.size}", color = TextDim, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))

                        // 架构切换：默认本机的，另一个留着备用
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SwitchChip(
                                if (myArch == "v8a") "arm64-v8a（本机）" else "arm64-v8a",
                                srcArch == "v8a"
                            ) { srcArch = "v8a"; loadSources(v, "v8a") }
                            SwitchChip(
                                if (myArch == "v7a") "armeabi-v7a（本机）" else "armeabi-v7a",
                                srcArch == "v7a"
                            ) { srcArch = "v7a"; loadSources(v, "v7a") }
                        }
                        Spacer(Modifier.height(10.dp))

                        when {
                            srcLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    Modifier.width(16.dp).height(16.dp),
                                    color = CreeperGreen,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("正在取地址…", color = TextDim, fontSize = 13.sp)
                            }

                            srcError != null -> Text(
                                srcError!!,
                                color = Color(0xFFE57373),
                                fontSize = 13.sp
                            )

                            sources.isEmpty() -> Text("这个版本没有该架构的包", color = TextDim, fontSize = 13.sp)

                            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                sources.forEach { s ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(Surface2, RoundedCornerShape(8.dp))
                                            .clickable { onOpenWeb(s.url) }
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(s.name, color = TextPrimary, fontSize = 14.sp)
                                                if (s.name.contains("123")) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Badge("免登录可下", CreeperGreen)
                                                }
                                            }
                                            Text(
                                                s.url,
                                                color = TextDim,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (s.password != null) {
                                                Text("提取码 ${s.password}", color = Gold, fontSize = 11.sp)
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        TextButton(onClick = {
                                            clip.setText(
                                                AnnotatedString(
                                                    if (s.password != null) s.url + " 提取码 " + s.password else s.url
                                                )
                                            )
                                        }) { Text("复制", color = Diamond, fontSize = 12.sp) }
                                        TextButton(onClick = { onOpenWeb(s.url) }) {
                                            Text("打开", color = CreeperGreen, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "123 云盘那条不用登录，点开就能下；夸克 / 百度 / 迅雷 / UC 要登录或用它们自己的客户端。下载会进本应用的下载管理，完成后由系统安装器装。",
                            color = TextDim,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // ── 版本列表 ──
            when {
                loading -> item {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 30.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = CreeperGreen, strokeWidth = 2.dp)
                    }
                }

                error != null -> item {
                    EmptyState("版本列表没拉到", error!!)
                }

                shown.isEmpty() -> item { EmptyState("没有版本", "换个筛选条件试试") }

                else -> items(shown) { v ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                if (picked?.version == v.version) Surface2 else Color(0xFF121713),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                picked = v
                                srcArch = myArch
                                loadSources(v, myArch)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    v.version,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (v.beta) {
                                    Spacer(Modifier.width(8.dp))
                                    Badge("测试版", Gold)
                                }
                            }
                            Text("${v.date} · ${v.size}", color = TextDim, fontSize = 11.sp)
                        }
                        Text("选它", color = CreeperGreen, fontSize = 13.sp)
                    }
                }
            }

            item {
                RiskNote(
                    "安装包由 MCAPKS 收录的网盘提供，本站不托管文件、不修改安装包。" +
                            "装完的游戏与 Mojang / Microsoft 的授权关系由你自行负责。"
                )
            }
        }
    }
}

@Composable
private fun SwitchChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(
                if (on) CreeperGreen.copy(alpha = 0.18f) else Color.Transparent,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = if (on) CreeperGreen else TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Box(
        Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, color = color, fontSize = 10.sp)
    }
}
