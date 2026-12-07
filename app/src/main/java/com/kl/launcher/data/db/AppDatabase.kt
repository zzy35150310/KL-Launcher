package com.kl.launcher.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DownloadEntity::class,
        LibraryEntity::class,
        FavoriteEntity::class,
        HistoryEntity::class,
        CachedThreadEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloads(): DownloadDao
    abstract fun library(): LibraryDao
    abstract fun favorites(): FavoriteDao
    abstract fun history(): HistoryDao
    abstract fun threads(): ThreadDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun build(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kl_launcher.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
