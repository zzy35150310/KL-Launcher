package com.kl.launcher.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kl.launcher.data.AppContainer
import com.kl.launcher.data.prefs.AppSettings
import com.kl.launcher.ui.components.MinecraftBackdrop
import com.kl.launcher.ui.screens.AboutScreen
import com.kl.launcher.ui.screens.DownloadsScreen
import com.kl.launcher.ui.screens.FavoritesScreen
import com.kl.launcher.ui.screens.ForumScreen
import com.kl.launcher.ui.screens.HomeScreen
import com.kl.launcher.ui.screens.IntlDetailScreen
import com.kl.launcher.ui.screens.IntlScreen
import com.kl.launcher.ui.screens.ModCenterScreen
import com.kl.launcher.ui.screens.ProfileScreen
import com.kl.launcher.ui.screens.ProScreen
import com.kl.launcher.ui.screens.ResourceDetailScreen
import com.kl.launcher.ui.screens.SettingsScreen
import com.kl.launcher.ui.screens.ThreadDetailScreen
import com.kl.launcher.ui.screens.VersionDownloadScreen
import com.kl.launcher.ui.screens.VersionsScreen
import com.kl.launcher.ui.screens.WebViewScreen
import com.kl.launcher.ui.theme.CreeperGreen
import com.kl.launcher.ui.theme.KLLauncherTheme
import kotlinx.coroutines.launch
import com.kl.launcher.ui.theme.Surface1
import com.kl.launcher.ui.theme.TextSecondary

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val TABS = listOf(
    Tab("home", "首页", Icons.Filled.Home),
    Tab("forum", "论坛", Icons.Filled.List),
    Tab("mods", "模组", Icons.Filled.Star),
    Tab("downloads", "下载", Icons.Filled.KeyboardArrowDown),
    Tab("profile", "我的", Icons.Filled.Person)
)

@Composable
fun AppRoot(container: AppContainer) {
    val settings by container.settings.settings.collectAsState(initial = AppSettings())
    KLLauncherTheme(themeMode = settings.themeMode) {
        val nav = rememberNavController()
        val context = LocalContext.current
        val webScope = rememberCoroutineScope()
        val backStack by nav.currentBackStackEntryAsState()
        val route = backStack?.destination?.route
        val showBar = TABS.any { it.route == route }

        val isLandscape =
            androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE

        Box(Modifier.fillMaxSize()) {
            MinecraftBackdrop()
            Row(Modifier.fillMaxSize()) {
                if (isLandscape && showBar) {
                    NavigationRail(
                        containerColor = Surface1,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(8.dp))
                        TABS.forEach { tab ->
                            val selected = route == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    nav.navigate(tab.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) CreeperGreen else TextSecondary
                                    )
                                },
                                label = {
                                    Text(
                                        tab.label,
                                        color = if (selected) CreeperGreen else TextSecondary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                Box(Modifier.weight(1f).navigationBarsPadding()) {
                    NavHost(nav, startDestination = "home", modifier = Modifier.fillMaxSize()) {
                        composable("home") {
                            HomeScreen(container, onNavigate = { nav.navigate(it) }, bottomPadding = 0.dp)
                        }
                        composable("forum") {
                            ForumScreen(
                                container,
                                onOpenThread = { nav.navigate("thread/${it.threadId}") },
                                onOpenWeb = { nav.navigate("web/${Uri.encode(it)}") },
                                bottomPadding = 0.dp
                            )
                        }
                        composable("mods") {
                            ModCenterScreen(container, onOpenResource = { nav.navigate("resource/$it") }, bottomPadding = 0.dp)
                        }
                        composable("intl") {
                            IntlScreen(
                                container,
                                onBack = { nav.popBackStack() },
                                onOpenDetail = { nav.navigate("intlDetail/${Uri.encode(it)}") }
                            )
                        }
                        composable("intlDetail/{url}") { entry ->
                            val url = Uri.decode(entry.arguments?.getString("url") ?: "")
                            IntlDetailScreen(
                                container,
                                url = url,
                                onBack = { nav.popBackStack() },
                                onOpenWeb = { nav.navigate("web/${Uri.encode(it)}") }
                            )
                        }
                        composable("downloads") {
                            DownloadsScreen(container, bottomPadding = 0.dp)
                        }
                        composable("profile") {
                            ProfileScreen(
                                container,
                                onNavigate = { target ->
                                    if (target.startsWith("web|")) nav.navigate("web/${Uri.encode(target.removePrefix("web|"))}")
                                    else nav.navigate(target)
                                },
                                bottomPadding = 0.dp
                            )
                        }
                        composable("versionDownload") { entry ->
                            VersionDownloadScreen(
                                container = container,
                                onBack = { nav.popBackStack() },
                                onOpenWeb = { nav.navigate("web/${Uri.encode(it)}") }
                            )
                        }
                        composable("versions") {
                            VersionsScreen(container, onBack = { nav.popBackStack() })
                        }
                        composable("pro") {
                            ProScreen(
                                container,
                                onBack = { nav.popBackStack() },
                                onLaunchGame = { container.minecraft.launch() }
                            )
                        }
                        composable("thread/{threadId}") { entry ->
                            val id = entry.arguments?.getString("threadId") ?: ""
                            ThreadDetailScreen(
                                container,
                                threadId = id,
                                fallbackUrl = com.kl.launcher.data.forum.ForumClient.threadUrl(id),
                                onBack = { nav.popBackStack() },
                                onOpenWeb = { nav.navigate("web/${Uri.encode(it)}") }
                            )
                        }
                        composable("web/{url}") { entry ->
                            val url = Uri.decode(entry.arguments?.getString("url") ?: "")
                            WebViewScreen(
                                url = url,
                                onDownload = { dlUrl, name ->
                                    webScope.launch { container.downloads.enqueue(dlUrl, name, name) }
                                },
                                title = when {
                                    url.contains("search.php") -> "论坛搜索"
                                    url.contains("thread-") -> "论坛帖子"
                                    url.contains("forum-") -> "论坛版块"
                                    url.contains("mcpedl") -> "MCPEDL 资源页"
                                    url.contains("mcapks") -> "游戏下载 · MCAPKS"
                                    else -> "论坛网页"
                                },
                                onBack = { nav.popBackStack() },
                                onOpenExternal = { u ->
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                                }
                            )
                        }
                        composable("resource/{id}") { entry ->
                            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                            ResourceDetailScreen(
                                container, id,
                                onBack = { nav.popBackStack() },
                                onDeleted = { nav.popBackStack() }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                container,
                                onBack = { nav.popBackStack() },
                                onNavigate = { nav.navigate(it) },
                                onOpenWeb = { nav.navigate("web/${Uri.encode(it)}") }
                            )
                        }
                        composable("favorites") {
                            FavoritesScreen(
                                container,
                                onBack = { nav.popBackStack() },
                                onOpenThread = { id ->
                                    if (id.isBlank()) nav.navigate("web/${Uri.encode(com.kl.launcher.data.forum.ForumClient.homeUrl())}")
                                    else nav.navigate("thread/$id")
                                },
                                onOpenResource = { nav.navigate("resource/$it") }
                            )
                        }
                        composable("about") {
                            AboutScreen(container, onBack = { nav.popBackStack() }, onOpenWeb = { nav.navigate("web/${Uri.encode(it)}") })
                        }
                    }
                }
                if (!isLandscape && showBar) {
                    NavigationBar(containerColor = Surface1, tonalElevation = 0.dp) {
                        TABS.forEach { tab ->
                            val selected = route == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    nav.navigate(tab.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) CreeperGreen else TextSecondary
                                    )
                                },
                                label = {
                                    Text(
                                        tab.label,
                                        color = if (selected) CreeperGreen else TextSecondary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CreeperGreen,
                                    selectedTextColor = CreeperGreen,
                                    indicatorColor = Color(0xFF1F3325),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }
            }
        }
    }
}
