package com.example.cybermind.core

import android.content.Context
import com.example.cybermind.ai.FirebaseAiClient
import com.example.cybermind.ai.OpenAiCompatibleClient
import com.example.cybermind.execution.ExecutionEngine
import com.example.cybermind.memory.MemoryRepository
import com.example.cybermind.monitoring.PerformanceMonitor
import com.example.cybermind.multitouch.SixFingerController
import com.example.cybermind.networking.NetworkMonitor
import com.example.cybermind.ocr.LocalOcrEngine
import com.example.cybermind.offline.OfflineSilentEngine
import com.example.cybermind.permissions.PermissionCenterManager
import com.example.cybermind.safety.SafetyEngine
import com.example.cybermind.storage.CyberMindDatabase
import com.example.cybermind.voice.SyrianVoiceManager

/**
 * Lightweight manual DI container (no Hilt overhead) keeping startup fast for Helio G37 / 6 GB RAM.
 */
class CyberMindContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    val database: CyberMindDatabase by lazy { CyberMindDatabase.getInstance(appContext) }
    val memoryRepository: MemoryRepository by lazy {
        MemoryRepository(database.taskDao(), database.actionLogDao(), database.memoryDao())
    }
    val performanceMonitor: PerformanceMonitor by lazy { PerformanceMonitor(appContext) }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(appContext) }
    val safetyEngine: SafetyEngine by lazy { SafetyEngine() }
    val ocrEngine: LocalOcrEngine by lazy { LocalOcrEngine() }
    val offlineEngine: OfflineSilentEngine by lazy { OfflineSilentEngine() }
    val firebaseAiClient: FirebaseAiClient by lazy { FirebaseAiClient(performanceMonitor) }
    val externalAiClient: OpenAiCompatibleClient by lazy { OpenAiCompatibleClient(appContext) }
    val sixFingerController: SixFingerController by lazy { SixFingerController(appContext, performanceMonitor) }
    val permissionCenter: PermissionCenterManager by lazy { PermissionCenterManager(appContext) }
    val voiceManager: SyrianVoiceManager by lazy { SyrianVoiceManager(appContext) }

    val executionEngine: ExecutionEngine by lazy {
        ExecutionEngine(
            context = appContext,
            firebaseAi = firebaseAiClient,
            offlineEngine = offlineEngine,
            safetyEngine = safetyEngine,
            sixFingerController = sixFingerController,
            ocrEngine = ocrEngine,
            memoryRepository = memoryRepository,
            performanceMonitor = performanceMonitor,
            networkMonitor = networkMonitor,
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: CyberMindContainer? = null

        fun get(context: Context): CyberMindContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CyberMindContainer(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
