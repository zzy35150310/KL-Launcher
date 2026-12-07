package com.kl.launcher.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "kl_settings")

data class AppSettings(
    val themeMode: String = "dark",
    val nickname: String = "史蒂夫",
    val avatarPath: String? = null,
    val downloadWifiOnly: Boolean = true,
    val warnBeforeInstall: Boolean = true,
    val forumNativeBrowse: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val NICKNAME = stringPreferencesKey("nickname")
        val AVATAR = stringPreferencesKey("avatar_path")
        val WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val WARN_INSTALL = booleanPreferencesKey("warn_before_install")
        val FORUM_NATIVE = booleanPreferencesKey("forum_native_browse")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { p ->
        AppSettings(
            themeMode = p[Keys.THEME] ?: "dark",
            nickname = p[Keys.NICKNAME] ?: "史蒂夫",
            avatarPath = p[Keys.AVATAR],
            downloadWifiOnly = p[Keys.WIFI_ONLY] ?: true,
            warnBeforeInstall = p[Keys.WARN_INSTALL] ?: true,
            forumNativeBrowse = p[Keys.FORUM_NATIVE] ?: true
        )
    }

    suspend fun setTheme(mode: String) = context.settingsStore.edit { it[Keys.THEME] = mode }

    suspend fun setNickname(name: String) = context.settingsStore.edit {
        it[Keys.NICKNAME] = name.ifBlank { "史蒂夫" }.take(20)
    }

    suspend fun setAvatar(path: String?) = context.settingsStore.edit {
        if (path == null) it.remove(Keys.AVATAR) else it[Keys.AVATAR] = path
    }

    suspend fun setWifiOnly(value: Boolean) = context.settingsStore.edit { it[Keys.WIFI_ONLY] = value }

    suspend fun setWarnInstall(value: Boolean) = context.settingsStore.edit { it[Keys.WARN_INSTALL] = value }

    suspend fun setForumNative(value: Boolean) = context.settingsStore.edit { it[Keys.FORUM_NATIVE] = value }
}
