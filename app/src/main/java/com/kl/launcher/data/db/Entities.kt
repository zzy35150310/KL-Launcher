package com.kl.launcher.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object DownloadStatus {
    const val QUEUED = "QUEUED"
    const val RUNNING = "RUNNING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val CANCELED = "CANCELED"

    fun isActive(s: String) = s == QUEUED || s == RUNNING || s == PAUSED
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val title: String,
    val totalBytes: Long = 0,
    val bytes: Long = 0,
    val status: String = DownloadStatus.QUEUED,
    val error: String? = null,
    val etag: String? = null,
    val lastModified: String? = null,
    val localPath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

object ResourceCategory {
    const val MOD = "MOD"
    const val TEXTURE = "TEXTURE"
    const val MAP = "MAP"
    const val ADDON = "ADDON"
    const val SHADER = "SHADER"
    const val OTHER = "OTHER"

    val all = listOf(MOD, TEXTURE, MAP, ADDON, SHADER, OTHER)

    fun label(c: String): String = when (c) {
        MOD -> "游戏模组"
        TEXTURE -> "材质包"
        MAP -> "地图"
        ADDON -> "附加包"
        SHADER -> "光影资源"
        else -> "其他资源"
    }
}

@Entity(
    tableName = "library",
    indices = [Index("category"), Index(value = ["localPath"], unique = true)]
)
data class LibraryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val fileName: String,
    val category: String,
    val localPath: String,
    val sizeBytes: Long,
    val sha256: String? = null,
    val packVersion: String? = null,
    val minEngine: String? = null,
    val author: String? = null,
    val sourceUrl: String? = null,
    val iconPath: String? = null,
    val favorite: Boolean = false,
    val note: String? = null,
    val importedAt: Long = System.currentTimeMillis(),
    val lastInstallAt: Long = 0L
)

@Entity(
    tableName = "favorites",
    indices = [Index(value = ["type", "refId"], unique = true)]
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val refId: String,
    val title: String,
    val subtitle: String? = null,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

object FavoriteType {
    const val THREAD = "THREAD"
    const val RESOURCE = "RESOURCE"
}

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val title: String,
    val subtitle: String? = null,
    val url: String,
    val at: Long = System.currentTimeMillis()
)

@Entity(tableName = "forum_threads")
data class CachedThreadEntity(
    @PrimaryKey val threadId: String,
    val title: String,
    val author: String,
    val publishedAt: String,
    val content: String,
    val repliesJson: String,
    val downloadsJson: String = "[]",
    val sourceUrl: String,
    val cachedAt: Long
)
