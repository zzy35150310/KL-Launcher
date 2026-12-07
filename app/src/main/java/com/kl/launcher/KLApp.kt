package com.kl.launcher

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import com.kl.launcher.data.AppContainer
import com.kl.launcher.download.DownloadService

class KLApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 进程被杀过之后，队列里未完成的任务要自己接回来，否则卡片会停在「下载中」却没人下
        runCatching {
            ContextCompat.startForegroundService(this, Intent(this, DownloadService::class.java))
        }
    }
}
