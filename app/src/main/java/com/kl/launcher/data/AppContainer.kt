package com.kl.launcher.data

import android.content.Context
import com.kl.launcher.data.db.AppDatabase
import com.kl.launcher.data.forum.ForumClient
import com.kl.launcher.data.intl.McpedlClient
import com.kl.launcher.data.library.LibraryManager
import com.kl.launcher.data.mcapks.McapksClient
import com.kl.launcher.data.minecraft.MinecraftManager
import com.kl.launcher.data.prefs.SettingsRepository
import com.kl.launcher.data.server.SavedServers

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }

    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }

    val savedServers: SavedServers by lazy { SavedServers(appContext) }

    val minecraft: MinecraftManager by lazy { MinecraftManager(appContext) }

    val library: LibraryManager by lazy {
        LibraryManager(appContext, database.library(), MinecraftManager.PACKAGE)
    }

    val forum: ForumClient by lazy { ForumClient(database.threads()) }

    val intl: McpedlClient by lazy { McpedlClient() }

    val mcapks: McapksClient by lazy { McapksClient() }

    val downloads: DownloadRepository by lazy {
        DownloadRepository(appContext, database.downloads(), settings)
    }
}
