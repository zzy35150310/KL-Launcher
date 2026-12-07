package com.kl.launcher

import android.app.Application
import com.kl.launcher.data.AppContainer

class KLApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
