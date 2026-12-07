package com.kl.launcher.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED','RUNNING','PAUSED') ORDER BY createdAt ASC")
    suspend fun activeTasks(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun byId(id: Long): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadEntity): Long

    @Update
    suspend fun update(entity: DownloadEntity)

    @Query("UPDATE downloads SET bytes = :bytes, totalBytes = :total, updatedAt = :now WHERE id = :id")
    suspend fun updateProgress(id: Long, bytes: Long, total: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET status = :status, error = :error, updatedAt = :now WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, error: String? = null, now: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET localPath = :path, bytes = :bytes, totalBytes = :total, etag = :etag, lastModified = :lm, status = 'COMPLETED', updatedAt = :now WHERE id = :id")
    suspend fun markCompleted(id: Long, path: String, bytes: Long, total: Long, etag: String?, lm: String?, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM downloads WHERE status = 'COMPLETED'")
    suspend fun clearCompleted()

    @Query("SELECT COUNT(*) FROM downloads WHERE status IN ('QUEUED','RUNNING','PAUSED')")
    suspend fun activeCount(): Int
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM library ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<LibraryEntity>>

    @Query("SELECT * FROM library WHERE id = :id")
    suspend fun byId(id: Long): LibraryEntity?

    @Query("SELECT * FROM library WHERE category = :category ORDER BY importedAt DESC")
    fun observeByCategory(category: String): Flow<List<LibraryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: LibraryEntity): Long

    @Update
    suspend fun update(entity: LibraryEntity)

    @Query("DELETE FROM library WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE library SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE library SET lastInstallAt = :at WHERE id = :id")
    suspend fun markInstalled(id: Long, at: Long = System.currentTimeMillis())

    @Query("SELECT * FROM library ORDER BY importedAt DESC")
    suspend fun all(): List<LibraryEntity>
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE type = :type AND refId = :refId LIMIT 1")
    suspend fun find(type: String, refId: String): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE type = :type AND refId = :refId")
    suspend fun remove(type: String, refId: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY at DESC LIMIT 60")
    fun observeRecent(): Flow<List<HistoryEntity>>

    @Insert
    suspend fun insert(entity: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM history")
    suspend fun clear()
}

@Dao
interface ThreadDao {
    @Query("SELECT * FROM forum_threads WHERE threadId = :id")
    suspend fun byId(id: String): CachedThreadEntity?

    @Upsert
    suspend fun upsert(entity: CachedThreadEntity)

    @Query("DELETE FROM forum_threads WHERE cachedAt < :before")
    suspend fun prune(before: Long)
}
