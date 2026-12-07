package com.kl.launcher.data.minecraft

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MinecraftInfo(
    val packageName: String = MinecraftManager.PACKAGE,
    val installed: Boolean = false,
    val versionName: String? = null,
    val versionCode: Long = 0,
    val lastUpdateTime: Long = 0,
    val installer: String? = null,
    val launchable: Boolean = false
)

enum class RunningState { RUNNING, NOT_RUNNING, UNKNOWN }

data class RunningResult(val state: RunningState, val detail: String)

class MinecraftManager(private val context: Context) {

    companion object {
        const val PACKAGE = "com.mojang.minecraftpe"
    }

    fun isInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun info(): MinecraftInfo {
        val pm = context.packageManager
        return try {
            val pkg = if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(PACKAGE, 0)
            }
            val launch = pm.getLaunchIntentForPackage(PACKAGE)
            MinecraftInfo(
                installed = true,
                versionName = pkg.versionName,
                versionCode = if (Build.VERSION.SDK_INT >= 28) pkg.longVersionCode else pkg.versionCode.toLong(),
                lastUpdateTime = pkg.lastUpdateTime,
                installer = installerOf(pm),
                launchable = launch != null
            )
        } catch (e: Exception) {
            MinecraftInfo(installed = false)
        }
    }

    private fun installerOf(pm: PackageManager): String? = try {
        if (Build.VERSION.SDK_INT >= 30) {
            pm.getInstallSourceInfo(PACKAGE).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(PACKAGE)
        }
    } catch (e: Exception) {
        null
    }

    fun launch(): LaunchResult {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage(PACKAGE)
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

    fun openStorePage() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PACKAGE"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$PACKAGE"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openAppDetails() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", PACKAGE, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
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
        try {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    /**
     * Android 5.0+ 不允许第三方读取其它应用进程，只能通过 UsageStats 判断"最近是否到过前台"。
     * 没有权限时如实返回 UNKNOWN，不猜测。
     */
    fun runningState(windowMillis: Long = 15 * 60 * 1000L): RunningResult {
        if (!isInstalled()) return RunningResult(RunningState.NOT_RUNNING, "未安装")
        if (!hasUsageAccess()) return RunningResult(RunningState.UNKNOWN, "未授予使用情况访问权限")
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = usm.queryEvents(end - windowMillis, end)
        var lastForeground = 0L
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != PACKAGE) continue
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

sealed class LaunchResult {
    data object SUCCESS : LaunchResult()
    data object NOT_INSTALLED : LaunchResult()
    data object BLOCKED : LaunchResult()
}
