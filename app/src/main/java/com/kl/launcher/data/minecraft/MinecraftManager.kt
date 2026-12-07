package com.kl.launcher.data.minecraft

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 支持的两类基岩版客户端：国际版与网易代理的中国版 */
enum class Edition(val label: String) {
    NONE("未安装"),
    GLOBAL("国际版（Google Play）"),
    CN("网易中国版")
}

data class MinecraftInfo(
    val edition: Edition = Edition.NONE,
    val packageName: String? = null,
    val installed: Boolean = false,
    val versionName: String? = null,
    val versionCode: Long = 0,
    val lastUpdateTime: Long = 0,
    val installer: String? = null,
    val launchable: Boolean = false
)

enum class RunningState { RUNNING, NOT_RUNNING, UNKNOWN }

data class RunningResult(val state: RunningState, val detail: String)

enum class LaunchResult { SUCCESS, NOT_INSTALLED, BLOCKED }

class MinecraftManager(private val context: Context) {

    companion object {
        /** 国际基岩版（Google Play 分发） */
        const val PACKAGE = "com.mojang.minecraftpe"

        /** 网易中国版的常见包名，带渠道后缀 */
        const val CN_OFFICIAL = "com.netease.mc.aligames"
        val CN_PACKAGES = listOf(
            "com.netease.mc",
            "com.netease.mc.aligames",
            "com.netease.mc.huawei",
            "com.netease.mc.uc",
            "com.netease.mc.mi",
            "com.netease.mc.vivo",
            "com.netease.mc.oppo",
            "com.netease.mc.tencent",
            "com.netease.mc.taptap"
        )

        const val CN_WEBSITE = "https://mc.163.com/"
        const val GLOBAL_WEBSITE = "https://www.minecraft.net/zh-hans"

        /** 国内可用的应用商店包名，只用来显示安装渠道名 */
        private val STORE_NAMES = mapOf(
            "com.android.vending" to "Google Play",
            "com.tencent.android.qqdownloader" to "应用宝",
            "com.huawei.appmarket" to "华为应用市场",
            "com.xiaomi.market" to "小米应用商店",
            "com.oppo.market" to "OPPO 软件商店",
            "com.heytap.market" to "OPPO 软件商店",
            "com.vivo.appstore" to "vivo 应用商店",
            "com.bbk.appstore" to "vivo 应用商店",
            "com.samsung.android.vending" to "三星应用商店",
            "com.sec.android.app.samsungapps" to "三星应用商店",
            "com.taobao.appcenter" to "阿里应用分发",
            "com.ali.mob.assistant" to "阿里应用分发"
        )

        fun storeName(installer: String?): String? = installer?.let { STORE_NAMES[it] }
    }

    /** 当前检测到的客户端包名（优先国际版，其次中国版渠道包） */
    private fun resolvePackage(): String? {
        val pm = context.packageManager
        if (installed(pm, PACKAGE)) return PACKAGE
        return CN_PACKAGES.firstOrNull { installed(pm, it) }
    }

    private fun installed(pm: PackageManager, pkg: String): Boolean = try {
        pm.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun isInstalled(): Boolean = resolvePackage() != null

    fun info(): MinecraftInfo {
        val pm = context.packageManager
        val pkgName = resolvePackage() ?: return MinecraftInfo()
        return try {
            val pkg = if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkgName, 0)
            }
            val launch = pm.getLaunchIntentForPackage(pkgName)
            MinecraftInfo(
                edition = if (pkgName == PACKAGE) Edition.GLOBAL else Edition.CN,
                packageName = pkgName,
                installed = true,
                versionName = pkg.versionName,
                versionCode = if (Build.VERSION.SDK_INT >= 28) pkg.longVersionCode else pkg.versionCode.toLong(),
                lastUpdateTime = pkg.lastUpdateTime,
                installer = installerOf(pm, pkgName),
                launchable = launch != null
            )
        } catch (e: Exception) {
            MinecraftInfo()
        }
    }

    private fun installerOf(pm: PackageManager, pkg: String): String? = try {
        if (Build.VERSION.SDK_INT >= 30) {
            pm.getInstallSourceInfo(pkg).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(pkg)
        }
    } catch (e: Exception) {
        null
    }

    fun launch(): LaunchResult {
        val pkgName = resolvePackage() ?: return LaunchResult.NOT_INSTALLED
        val intent = context.packageManager.getLaunchIntentForPackage(pkgName)
            ?: return LaunchResult.NOT_INSTALLED
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            LaunchResult.SUCCESS
        } catch (e: SecurityException) {
            LaunchResult.BLOCKED
        } catch (e: Exception) {
            LaunchResult.BLOCKED
        }
    }

    /**
     * 应用商店「搜索」而不是直达 Google Play：国内手机默认商店是应用宝/华为/小米等，
     * market://search 会被系统路由到本机商店；没有商店再退回浏览器看官网。
     */
    fun openStoreSearch(keyword: String = "我的世界") {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$keyword"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (tryStart(market)) return
        openWebsite(if (info().edition == Edition.CN) CN_WEBSITE else CN_WEBSITE)
    }

    /** 保持旧调用点可用：语义已改为「在本机商店搜索我的世界」 */
    fun openStorePage() = openStoreSearch()

    /**
     * 尝试把服务器地址交给游戏直接连接（minecraft:// 深链）。
     * 基岩版对深链的支持因版本/渠道而异，打不开就返回 false，由界面复制地址兜底。
     */
    fun openServer(address: String): Boolean {
        val cleaned = address.trim()
            .removePrefix("minecraft://")
            .removePrefix("connect")
            .removePrefix("?")
        val host = if (cleaned.contains("serverUrl=")) {
            cleaned.substringAfter("serverUrl=").substringBefore('&').trim()
        } else {
            cleaned.substringBefore(':').substringBefore(' ').trim()
        }
        if (host.isBlank()) return false
        val port = Regex("serverPort=([0-9]{2,5})").find(cleaned)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex(":([0-9]{2,5})").find(cleaned)?.groupValues?.get(1)?.toIntOrNull()
            ?: 19132

        val pkg = resolvePackage()
        val withPort = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("minecraft://connect?serverUrl=$host&serverPort=$port")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (pkg != null) withPort.setPackage(pkg)
        if (tryStart(withPort)) return true

        val plain = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("minecraft://connect?serverUrl=$host")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return tryStart(plain)
    }

    /**
     * 读取用户选择的本地安装包信息，只做判断与展示，不代下载、不代签名。
     */
    fun inspectApk(uri: Uri): PackageInfo? = try {
        val cache = java.io.File(context.cacheDir, "apk_inspect")
        cache.mkdirs()
        val target = java.io.File(cache, "inspect.apk")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { out -> input.copyTo(out) }
        }
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        pm.getPackageArchiveInfo(target.absolutePath, 0)
    } catch (e: Exception) {
        null
    }

    /** 把用户自己的 APK 交给系统安装器；失败说明当前设备不允许安装未知来源 */
    fun installApk(uri: Uri): Boolean {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return tryStart(intent)
    }

    fun openWebsite(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        tryStart(intent)
    }

    fun openAppDetails(pkg: String? = null) {
        val target = pkg ?: resolvePackage() ?: PACKAGE
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", target, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        tryStart(intent)
    }

    private fun tryStart(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        tryStart(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Android 5.0+ 不允许第三方读取其它应用进程，只能通过 UsageStats 判断"最近是否到过前台"。
     * 没有权限时如实返回 UNKNOWN，不猜测。
     */
    fun runningState(windowMillis: Long = 15 * 60 * 1000L): RunningResult {
        val pkgName = resolvePackage() ?: return RunningResult(RunningState.NOT_RUNNING, "未安装")
        if (!hasUsageAccess()) return RunningResult(RunningState.UNKNOWN, "未授予使用情况访问权限")
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = usm.queryEvents(end - windowMillis, end)
        var lastForeground = 0L
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != pkgName) continue
            val type = event.eventType
            val resumed = type == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 && type == UsageEvents.Event.ACTIVITY_RESUMED)
            if (resumed && event.timeStamp > lastForeground) lastForeground = event.timeStamp
        }
        if (lastForeground == 0L) {
            return RunningResult(RunningState.NOT_RUNNING, "最近 15 分钟未进入前台")
        }
        val fmt = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(lastForeground))
        val state = if (end - lastForeground < 15 * 60 * 1000L) RunningState.RUNNING else RunningState.NOT_RUNNING
        val detail = if (state == RunningState.RUNNING) "最近前台活动 $fmt" else "上次前台活动 $fmt"
        return RunningResult(state, detail)
    }
}
