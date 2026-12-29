package com.example.cybermind.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "task_records")
data class TaskRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goal: String,
    val mode: String,
    val status: String,
    val providerUsed: String,
    val totalSteps: Int,
    val completedSteps: Int,
    val durationMs: Long,
    val summary: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val actionType: String,
    val targetLabel: String,
    val reasoning: String,
    val succeeded: Boolean,
    val latencyMs: Long,
    val riskLevel: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "memory_entries")
data class MemoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyPhrase: String,
    val valueText: String,
    val category: String, // "preference", "cached_pattern", "observation"
    val hitCount: Int = 1,
    val updatedAtMs: Long = System.currentTimeMillis(),
)
