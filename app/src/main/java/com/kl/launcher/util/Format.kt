package com.kl.launcher.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {

    fun bytes(value: Long): String {
        if (value <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var v = value.toDouble()
        var i = 0
        while (v >= 1024 && i < units.lastIndex) {
            v /= 1024.0
            i++
        }
        return if (i == 0) "${value} B" else String.format(Locale.US, "%.2f %s", v, units[i])
    }

    fun speed(bytesPerSecond: Long): String = "${bytes(bytesPerSecond)}/s"

    fun time(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(millis))

    fun date(millis: Long): String =
        SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(millis))

    fun remaining(total: Long, done: Long, bytesPerSecond: Long): String {
        if (bytesPerSecond <= 0 || total <= 0) return "计算中"
        val left = (total - done).coerceAtLeast(0)
        val sec = left / bytesPerSecond
        return when {
            sec < 60 -> "${sec} 秒"
            sec < 3600 -> "${sec / 60} 分 ${sec % 60} 秒"
            else -> "${sec / 3600} 小时 ${(sec % 3600) / 60} 分"
        }
    }

    fun percent(done: Long, total: Long): Float =
        if (total <= 0) 0f else (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}
