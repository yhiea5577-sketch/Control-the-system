package com.example.cybermind.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM task_records ORDER BY updatedAtMs DESC LIMIT 50")
    fun observeTasks(): Flow<List<TaskRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskRecordEntity): Long

    @Update
    suspend fun updateTask(task: TaskRecordEntity)

    @Query("DELETE FROM task_records WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("SELECT COUNT(*) FROM task_records")
    fun observeTaskCount(): Flow<Int>
}

@Dao
interface ActionLogDao {
    @Query("SELECT * FROM action_logs ORDER BY timestampMs DESC LIMIT 100")
    fun observeRecentLogs(): Flow<List<ActionLogEntity>>

    @Query("SELECT * FROM action_logs WHERE taskId = :taskId ORDER BY timestampMs ASC")
    fun observeLogsForTask(taskId: Long): Flow<List<ActionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActionLogEntity): Long

    @Query("DELETE FROM action_logs")
    suspend fun clearAll()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_entries ORDER BY updatedAtMs DESC LIMIT 60")
    fun observeAll(): Flow<List<MemoryEntryEntity>>

    @Query("SELECT * FROM memory_entries WHERE keyPhrase LIKE '%' || :query || '%' ORDER BY hitCount DESC LIMIT 5")
    suspend fun searchByKeyword(query: String): List<MemoryEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MemoryEntryEntity): Long

    @Query("UPDATE memory_entries SET hitCount = hitCount + 1, updatedAtMs = :now WHERE id = :id")
    suspend fun incrementHit(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM memory_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}
