package com.example.cybermind.monitoring

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PerformanceMetrics(
    val startupTimeMs: Long = 0L,
    val lastTouchLatencyMs: Long = 0L,
    val lastAiLatencyMs: Long = 0L,
    val lastOcrLatencyMs: Long = 0L,
    val lastTaskDurationMs: Long = 0L,
    val appRamUsedMb: Long = 0L,
    val deviceTotalRamMb: Long = 0L,
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val cpuAbi: String = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
    val maxGestureStrokes: Int = 1,
    val maxGestureDurationMs: Long = 60_000L,
    val totalActionsExecuted: Int = 0,
    val totalAiRequests: Int = 0,
    val estimatedQuotaUsed: Int = 0,
)

class PerformanceMonitor(private val context: Context) {
    private val processStartMs = SystemClock.elapsedRealtime()
    private val _metrics = MutableStateFlow(PerformanceMetrics())
    val metrics: StateFlow<PerformanceMetrics> = _metrics.asStateFlow()

    fun markStartupComplete() {
        val elapsed = (SystemClock.elapsedRealtime() - processStartMs).coerceAtLeast(1L)
        _metrics.update { it.copy(startupTimeMs = elapsed) }
        refreshMemorySnapshot()
    }

    fun recordTouchLatency(ms: Long) {
        _metrics.update {
            it.copy(
                lastTouchLatencyMs = ms,
                totalActionsExecuted = it.totalActionsExecuted + 1
            )
        }
    }

    fun recordAiLatency(ms: Long) {
        _metrics.update {
            it.copy(
                lastAiLatencyMs = ms,
                totalAiRequests = it.totalAiRequests + 1,
                estimatedQuotaUsed = it.estimatedQuotaUsed + 1
            )
        }
    }

    fun recordOcrLatency(ms: Long) {
        _metrics.update { it.copy(lastOcrLatencyMs = ms) }
    }

    fun recordTaskDuration(ms: Long) {
        _metrics.update { it.copy(lastTaskDurationMs = ms) }
    }

    fun updateGestureCapabilities(maxStrokes: Int, maxDurationMs: Long) {
        _metrics.update {
            it.copy(maxGestureStrokes = maxStrokes, maxGestureDurationMs = maxDurationMs)
        }
    }

    fun refreshMemorySnapshot() {
        val runtime = Runtime.getRuntime()
        val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val totalRamMb = info.totalMem / (1024L * 1024L)
        _metrics.update {
            it.copy(
                appRamUsedMb = usedMb,
                deviceTotalRamMb = totalRamMb,
            )
        }
    }
}
