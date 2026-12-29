package com.example.cybermind.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TaskRecordEntity::class,
        ActionLogEntity::class,
        MemoryEntryEntity::class,
    ],
    version = 1,
    exportSchema = false
)
abstract class CyberMindDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun actionLogDao(): ActionLogDao
    abstract fun memoryDao(): MemoryDao

    companion object {
        @Volatile
        private var INSTANCE: CyberMindDatabase? = null

        fun getInstance(context: Context): CyberMindDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CyberMindDatabase::class.java,
                    "cybermind_local.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
