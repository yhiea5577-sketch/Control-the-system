package com.example.cybermind.memory

import com.example.cybermind.storage.ActionLogDao
import com.example.cybermind.storage.ActionLogEntity
import com.example.cybermind.storage.MemoryDao
import com.example.cybermind.storage.MemoryEntryEntity
import com.example.cybermind.storage.TaskDao
import com.example.cybermind.storage.TaskRecordEntity
import kotlinx.coroutines.flow.Flow

class MemoryRepository(
    private val taskDao: TaskDao,
    private val actionLogDao: ActionLogDao,
    private val memoryDao: MemoryDao,
) {
    val tasks: Flow<List<TaskRecordEntity>> = taskDao.observeTasks()
    val recentLogs: Flow<List<ActionLogEntity>> = actionLogDao.observeRecentLogs()
    val memories: Flow<List<MemoryEntryEntity>> = memoryDao.observeAll()

    suspend fun createTask(
        goal: String,
        mode: String,
        providerUsed: String,
        totalSteps: Int,
        summary: String,
    ): Long = taskDao.insertTask(
        TaskRecordEntity(
            goal = goal,
            mode = mode,
            status = "RUNNING",
            providerUsed = providerUsed,
            totalSteps = totalSteps,
            completedSteps = 0,
            durationMs = 0L,
            summary = summary,
        )
    )

    suspend fun updateTaskProgress(
        taskId: Long,
        goal: String,
        mode: String,
        status: String,
        providerUsed: String,
        totalSteps: Int,
        completedSteps: Int,
        durationMs: Long,
        summary: String,
        createdAtMs: Long,
    ) {
        taskDao.updateTask(
            TaskRecordEntity(
                id = taskId,
                goal = goal,
                mode = mode,
                status = status,
                providerUsed = providerUsed,
                totalSteps = totalSteps,
                completedSteps = completedSteps,
                durationMs = durationMs,
                summary = summary,
                createdAtMs = createdAtMs,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun logAction(
        taskId: Long,
        actionType: String,
        targetLabel: String,
        reasoning: String,
        succeeded: Boolean,
        latencyMs: Long,
        riskLevel: String,
    ) {
        actionLogDao.insertLog(
            ActionLogEntity(
                taskId = taskId,
                actionType = actionType,
                targetLabel = targetLabel,
                reasoning = reasoning,
                succeeded = succeeded,
                latencyMs = latencyMs,
                riskLevel = riskLevel,
            )
        )
    }

    suspend fun rememberPattern(keyPhrase: String, valueText: String, category: String = "cached_pattern") {
        val existing = memoryDao.searchByKeyword(keyPhrase.take(32)).firstOrNull {
            it.keyPhrase.equals(keyPhrase, ignoreCase = true)
        }
        if (existing != null) {
            memoryDao.incrementHit(existing.id)
        } else {
            memoryDao.upsert(
                MemoryEntryEntity(
                    keyPhrase = keyPhrase,
                    valueText = valueText,
                    category = category,
                )
            )
        }
    }

    suspend fun recallRelevant(query: String): List<MemoryEntryEntity> =
        memoryDao.searchByKeyword(query.take(24))

    suspend fun deleteMemory(id: Long) = memoryDao.deleteById(id)

    suspend fun deleteTask(id: Long) = taskDao.deleteTask(id)

    suspend fun clearLogs() = actionLogDao.clearAll()
}
