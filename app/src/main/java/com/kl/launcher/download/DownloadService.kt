package com.kl.launcher.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.kl.launcher.MainActivity
import com.kl.launcher.R
import com.kl.launcher.data.db.AppDatabase
import com.kl.launcher.data.db.DownloadDao
import com.kl.launcher.data.db.DownloadEntity
import com.kl.launcher.data.db.DownloadStatus
import com.kl.launcher.util.Format
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadService : Service() {

    companion object {
        const val ACTION_START = "com.kl.launcher.download.START"
        const val ACTION_PAUSE = "com.kl.launcher.download.PAUSE"
        const val ACTION_RESUME = "com.kl.launcher.download.RESUME"
        const val ACTION_CANCEL = "com.kl.launcher.download.CANCEL"
        const val ACTION_RETRY = "com.kl.launcher.download.RETRY"
        const val EXTRA_ID = "id"
        const val EXTRA_WIFI_ONLY = "wifi_only"
        private const val CHANNEL_ID = "kl_downloads"
        private const val NOTIFICATION_ID = 2101

        fun intent(context: Context, action: String, id: Long, wifiOnly: Boolean = true): Intent =
            Intent(context, DownloadService::class.java)
                .setAction(action)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_WIFI_ONLY, wifiOnly)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private lateinit var dao: DownloadDao
    private var wifiOnly = true

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    override fun onCreate() {
        super.onCreate()
        dao = AppDatabase.build(this).downloads()
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification("准备下载", 0, 0, true))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        wifiOnly = intent?.getBooleanExtra(EXTRA_WIFI_ONLY, true) ?: wifiOnly
        val action = intent?.action
        val id = intent?.getLongExtra(EXTRA_ID, -1L) ?: -1L
        when (action) {
            ACTION_START -> if (id > 0) launchTask(id)
            ACTION_RESUME -> if (id > 0) scope.launch {
                dao.updateStatus(id, DownloadStatus.QUEUED)
                launchTask(id)
            }
            ACTION_RETRY -> if (id > 0) scope.launch {
                val task = dao.byId(id) ?: return@launch
                // 保留已下字节：文件长度才是续传依据，清零会让进度条跳回 0
                dao.update(task.copy(error = null, status = DownloadStatus.QUEUED))
                launchTask(id)
            }
            ACTION_PAUSE -> if (id > 0) scope.launch {
                jobs.remove(id)?.cancel()
                dao.updateStatus(id, DownloadStatus.PAUSED)
                refreshNotification()
            }
            ACTION_CANCEL -> if (id > 0) scope.launch {
                jobs.remove(id)?.cancel()
                dao.byId(id)?.let { task ->
                    runCatching { partFile(task).delete() }
                }
                dao.updateStatus(id, DownloadStatus.CANCELED)
                refreshNotification()
            }
            null -> scope.launch {
                val tasks = dao.activeTasks()
                    .filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.RUNNING }
                if (tasks.isEmpty()) {
                    // 只是被叫起来干活，没有任务就撤，别挂一个空通知
                    stopSelf()
                    return@launch
                }
                tasks.forEach { launchTask(it.id) }
            }
        }
        return START_NOT_STICKY
    }

    private fun launchTask(id: Long) {
        if (jobs[id]?.isActive == true) return
        jobs[id] = scope.launch {
            val task = dao.byId(id) ?: return@launch
            if (!networkAllowed()) {
                dao.updateStatus(id, DownloadStatus.FAILED, "已开启仅 Wi-Fi 下载，当前为移动网络")
                refreshNotification()
                return@launch
            }
            runDownload(task)
        }
    }

    private suspend fun runDownload(task: DownloadEntity) {
        if (!task.url.startsWith("https://")) {
            dao.updateStatus(task.id, DownloadStatus.FAILED, "仅允许 HTTPS 下载")
            return
        }
        val part = partFile(task)
        part.parentFile?.mkdirs()
        var existing = if (part.exists()) part.length() else 0L
        if (task.totalBytes > 0 && existing > task.totalBytes) {
            part.delete()
            existing = 0
        }

        dao.updateStatus(task.id, DownloadStatus.RUNNING)
        notifyProgress(task.title, existing, task.totalBytes)

        var lastUiAt = 0L
        var lastBytes = existing
        var lastSpeedAt = System.currentTimeMillis()
        var speed = 0L
        var total = task.totalBytes

        try {
            val builder = Request.Builder()
                .url(task.url)
                .header("User-Agent", "KLLauncher/1.0 (Android)")
                .header("Accept", "*/*")
            if (existing > 0) {
                builder.header("Range", "bytes=$existing-")
                if (!task.etag.isNullOrBlank()) builder.header("If-Range", task.etag)
                else if (!task.lastModified.isNullOrBlank()) builder.header("If-Range", task.lastModified)
            }
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code} ${response.message}")
                val append = response.code == 206 && existing > 0
                if (!append) {
                    existing = 0
                    part.delete()
                }
                val body = response.body ?: throw IllegalStateException("服务器返回空内容")
                if (response.code == 206) {
                    total = response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                        ?: (body.contentLength() + existing).coerceAtLeast(0)
                } else {
                    total = body.contentLength().takeIf { it > 0 } ?: 0L
                }
                val etag = response.header("ETag")
                val lm = response.header("Last-Modified")
                dao.byId(task.id)?.let {
                    dao.update(
                        it.copy(
                            totalBytes = total,
                            etag = etag ?: it.etag,
                            lastModified = lm ?: it.lastModified,
                            status = DownloadStatus.RUNNING,
                            error = null
                        )
                    )
                }

                body.byteStream().use { input ->
                    RandomAccessFile(part, "rw").use { out ->
                        if (!append) out.setLength(0)
                        out.seek(existing)
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } > 0) {
                            if (!currentCoroutineContext().isActive) break
                            out.write(buffer, 0, read)
                            existing += read
                            val now = System.currentTimeMillis()
                            if (now - lastSpeedAt >= 1000) {
                                speed = ((existing - lastBytes) * 1000L) / (now - lastSpeedAt)
                                lastBytes = existing
                                lastSpeedAt = now
                            }
                            if (now - lastUiAt >= 700) {
                                lastUiAt = now
                                dao.updateProgress(task.id, existing, total)
                                notifyProgress(task.title, existing, total, speed)
                            }
                        }
                    }
                }
            }

            if (!currentCoroutineContext().isActive) return

            if (total > 0 && existing < total) {
                dao.updateStatus(task.id, DownloadStatus.FAILED, "连接中断，已下载 ${Format.bytes(existing)}，可继续")
                return
            }
            val now = System.currentTimeMillis()
            dao.updateProgress(task.id, existing, if (total > 0) total else existing, now)
            val out = finalFile(task)
            if (out.exists()) out.delete()
            if (part.exists() && part.renameTo(out)) {
                dao.markCompleted(task.id, out.absolutePath, existing, if (total > 0) total else existing, null, null, now)
            } else {
                dao.updateStatus(task.id, DownloadStatus.FAILED, "无法保存下载文件")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching {
                dao.updateStatus(task.id, DownloadStatus.FAILED, e.message ?: e.javaClass.simpleName)
            }
        } finally {
            jobs.remove(task.id)
            refreshNotification()
            if (jobs.isEmpty() && dao.activeCount() == 0) stopSelf()
        }
    }

    private fun partFile(task: DownloadEntity) =
        File(File(filesDir, "downloads"), "${task.id}_${sanitize(task.fileName)}.part")

    private fun finalFile(task: DownloadEntity) =
        File(File(filesDir, "downloads"), "${task.id}_${sanitize(task.fileName)}")

    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "_").take(150).ifBlank { "download.bin" }

    private fun networkAllowed(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return false
        if (!wifiOnly) return true
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "资源下载", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "显示 KL Launcher 的下载进度" }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        title: String,
        done: Long,
        total: Long,
        indeterminate: Boolean,
        speed: Long = 0
    ): android.app.Notification {
        val tap = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pct = if (total > 0) (done * 100 / total).toInt() else 0
        val text = if (indeterminate || total <= 0) {
            "已下载 ${Format.bytes(done)}"
        } else {
            "$pct%  ${Format.bytes(done)} / ${Format.bytes(total)}" + if (speed > 0) "  ·  ${Format.speed(speed)}" else ""
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_kl)
            .setContentTitle(title)
            .setContentText(text)
            .setProgress(100, pct, indeterminate || total <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(tap)
            .build()
    }

    private fun notifyProgress(title: String, done: Long, total: Long, speed: Long = 0) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(title, done, total, total <= 0, speed))
    }

    private fun refreshNotification() {
        scope.launch {
            val active = dao.activeTasks()
            if (active.isEmpty()) return@launch
            notifyProgress("下载中 · ${active.size} 个任务", active.sumOf { it.bytes }, active.sumOf { it.totalBytes })
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
