package com.kl.launcher.data

import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import com.kl.launcher.data.db.AppDatabase
import com.kl.launcher.data.db.DownloadEntity
import com.kl.launcher.data.db.DownloadStatus
import com.kl.launcher.data.prefs.SettingsRepository
import com.kl.launcher.download.DownloadService
import com.kl.launcher.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class DownloadRepository(
    private val context: Context,
    private val dao: com.kl.launcher.data.db.DownloadDao,
    private val settings: SettingsRepository
) {

    fun observeAll(): Flow<List<DownloadEntity>> = dao.observeAll()

    suspend fun enqueue(url: String, fileName: String, title: String): Long = withContext(Dispatchers.IO) {
        val clean = fileName.trim().ifBlank { guessName(url) }
        val entity = DownloadEntity(
            url = url.trim(),
            fileName = clean,
            title = title.ifBlank { clean },
            status = DownloadStatus.QUEUED
        )
        val id = dao.insert(entity)
        val wifiOnly = settings.settings.first().downloadWifiOnly
        ContextCompat.startForegroundService(context, DownloadService.intent(context, DownloadService.ACTION_START, id, wifiOnly))
        id
    }

    suspend fun pause(id: Long) = withContext(Dispatchers.IO) {
        context.startService(DownloadService.intent(context, DownloadService.ACTION_PAUSE, id))
    }

    suspend fun resume(id: Long) = withContext(Dispatchers.IO) {
        val wifiOnly = settings.settings.first().downloadWifiOnly
        ContextCompat.startForegroundService(context, DownloadService.intent(context, DownloadService.ACTION_RESUME, id, wifiOnly))
    }

    suspend fun retry(id: Long) = withContext(Dispatchers.IO) {
        val wifiOnly = settings.settings.first().downloadWifiOnly
        ContextCompat.startForegroundService(context, DownloadService.intent(context, DownloadService.ACTION_RETRY, id, wifiOnly))
    }

    suspend fun cancel(id: Long) = withContext(Dispatchers.IO) {
        context.startService(DownloadService.intent(context, DownloadService.ACTION_CANCEL, id))
    }

    suspend fun removeRecord(id: Long) = withContext(Dispatchers.IO) {
        dao.byId(id)?.localPath?.let { runCatching { File(it).delete() } }
        dao.delete(id)
    }

    suspend fun clearCompleted() = withContext(Dispatchers.IO) {
        dao.clearCompleted()
    }

    fun guessName(url: String): String {
        val path = Uri.parse(url).lastPathSegment ?: ""
        val cleaned = path.substringBefore('?').replace(Regex("[^A-Za-z0-9._\\-\\u4e00-\\u9fa5]"), "_")
        return if (cleaned.contains('.')) cleaned else "${cleaned.ifBlank { "resource_${UUID.randomUUID().toString().take(6)}" }}.bin"
    }

    fun progressText(d: DownloadEntity): String = when (d.status) {
        DownloadStatus.COMPLETED -> Format.bytes(d.bytes)
        DownloadStatus.FAILED -> d.error ?: "失败"
        DownloadStatus.PAUSED -> "已暂停 · ${Format.bytes(d.bytes)}"
        DownloadStatus.CANCELED -> "已取消"
        DownloadStatus.RUNNING -> "${Format.bytes(d.bytes)} / ${Format.bytes(d.totalBytes)}"
        else -> "等待中"
    }
}
