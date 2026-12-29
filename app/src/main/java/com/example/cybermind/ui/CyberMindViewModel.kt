package com.example.cybermind.ui

import android.app.Application
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cybermind.accessibility.AccessibilityBridge
import com.example.cybermind.ai.ExternalProviderConfig
import com.example.cybermind.core.AgentPlan
import com.example.cybermind.core.AgentState
import com.example.cybermind.core.ChatMessage
import com.example.cybermind.core.CyberMindContainer
import com.example.cybermind.core.DiagnosticsItem
import com.example.cybermind.core.FeatureStatus
import com.example.cybermind.core.OperatingMode
import com.example.cybermind.core.PendingConfirmation
import com.example.cybermind.monitoring.PerformanceMetrics
import com.example.cybermind.multitouch.TouchSlotState
import com.example.cybermind.overlay.FloatingOverlayService
import com.example.cybermind.overlay.OverlayStateBridge
import com.example.cybermind.permissions.PermissionItemState
import com.example.cybermind.permissions.PermissionKind
import com.example.cybermind.storage.ActionLogEntity
import com.example.cybermind.storage.MemoryEntryEntity
import com.example.cybermind.storage.TaskRecordEntity
import com.example.cybermind.vision.ScreenCaptureBridge
import com.example.cybermind.vision.ScreenCaptureService
import com.example.cybermind.vision.ScreenSnapshot
import com.example.cybermind.voice.VoiceDiagnostics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import com.example.cybermind.ai.NexusAiProvider
import com.example.cybermind.multitouch.GamingControlRole
import com.example.cybermind.multitouch.TouchLayoutPreset

enum class MainTab(val titleAr: String) {
    HOME("الرئيسية"),
    CONSOLE("المهام"),
    GAMING("الألعاب"),
    PERMISSIONS("الصلاحيات"),
    DIAGNOSTICS("الإعدادات"),
}

class CyberMindViewModel(application: Application) : AndroidViewModel(application) {
    private val container = CyberMindContainer.get(application)

    val operatingMode: StateFlow<OperatingMode> = container.executionEngine.operatingMode
    val agentState: StateFlow<AgentState> = container.executionEngine.agentState
    val activePlan: StateFlow<AgentPlan?> = container.executionEngine.activePlan
    val statusMessage: StateFlow<String> = container.executionEngine.statusMessage
    val pendingConfirmation: StateFlow<PendingConfirmation?> = container.executionEngine.pendingConfirmation
    val lastError: StateFlow<String?> = container.executionEngine.lastError
    val isPaused: StateFlow<Boolean> = container.executionEngine.isPaused

    val isOnline: StateFlow<Boolean> = container.networkMonitor.isOnline
    val isAccessibilityConnected: StateFlow<Boolean> = AccessibilityBridge.isConnected
    val latestScreenSnapshot: StateFlow<ScreenSnapshot?> = AccessibilityBridge.latestSnapshot
    val isOverlayRunning: StateFlow<Boolean> = OverlayStateBridge.isRunning
    val orbSizeDp: StateFlow<Int> = OverlayStateBridge.orbSizeDp
    val orbOpacity: StateFlow<Float> = OverlayStateBridge.orbOpacity
    val isCapturingScreen: StateFlow<Boolean> = ScreenCaptureBridge.isCapturing
    val touchSlots: StateFlow<List<TouchSlotState>> = container.sixFingerController.slots
    val activePreset: StateFlow<TouchLayoutPreset> = container.sixFingerController.activePreset
    val pointerTargetCount: StateFlow<Int> = container.sixFingerController.pointerCountTarget
    val touchSensitivity: StateFlow<Float> = container.sixFingerController.sensitivity
    val performanceMetrics: StateFlow<PerformanceMetrics> = container.performanceMonitor.metrics
    val voiceState: StateFlow<VoiceDiagnostics> = container.voiceManager.state

    val tasksHistory: StateFlow<List<TaskRecordEntity>> = container.memoryRepository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentLogs: StateFlow<List<ActionLogEntity>> = container.memoryRepository.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntryEntity>> = container.memoryRepository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _permissions = MutableStateFlow<List<PermissionItemState>>(emptyList())
    val permissions: StateFlow<List<PermissionItemState>> = _permissions.asStateFlow()

    private val _voiceLocale = MutableStateFlow("ar-SY")
    val voiceLocale: StateFlow<String> = _voiceLocale.asStateFlow()

    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                isUser = false,
                text = "أهلاً بك في NEXUS AI! أدعم الأوامر العربية والإنجليزية، تحليل الشاشة محلياً دون رفع اللقطات، التحكم اللمسي حتى 7 أصابع، ووضع الألعاب. كيف أساعدك؟",
                providerTag = "NEXUS Core"
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _externalProviderConfig = MutableStateFlow(container.externalAiClient.loadConfig())
    val externalProviderConfig: StateFlow<ExternalProviderConfig> = _externalProviderConfig.asStateFlow()

    private val _sixFingerPreviewMessage = MutableStateFlow<String?>(null)
    val sixFingerPreviewMessage: StateFlow<String?> = _sixFingerPreviewMessage.asStateFlow()

    init {
        refreshPermissions()
        container.voiceManager.initTts()
        container.performanceMonitor.markStartupComplete()
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        if (tab == MainTab.PERMISSIONS) refreshPermissions()
        if (tab == MainTab.DIAGNOSTICS) container.performanceMonitor.refreshMemorySnapshot()
    }

    fun refreshPermissions() {
        _permissions.value = container.permissionCenter.loadAllPermissions()
    }

    fun settingsIntentFor(kind: PermissionKind): Intent? =
        container.permissionCenter.createSettingsIntent(kind)

    fun setOperatingMode(mode: OperatingMode) {
        container.executionEngine.setOperatingMode(mode)
        if (mode == OperatingMode.OFFLINE_SILENT) {
            container.voiceManager.interruptSpeech()
            container.voiceManager.stopListening()
        }
    }

    fun toggleOperatingMode() {
        val next = if (operatingMode.value == OperatingMode.ONLINE_AUTONOMOUS) {
            OperatingMode.OFFLINE_SILENT
        } else {
            OperatingMode.ONLINE_AUTONOMOUS
        }
        setOperatingMode(next)
    }

    fun startTask(goal: String) {
        val offline = operatingMode.value == OperatingMode.OFFLINE_SILENT
        container.executionEngine.startAutonomousTask(
            goal = goal,
            onSpeakAllowed = { spoken ->
                if (!offline) container.voiceManager.speakIfAllowed(spoken, isOfflineSilentMode = false)
            }
        )
        _selectedTab.value = MainTab.CONSOLE
    }

    fun pauseTask() = container.executionEngine.pauseTask()
    fun resumeTask() = container.executionEngine.resumeTask()

    fun emergencyStop() {
        container.voiceManager.interruptSpeech()
        container.voiceManager.stopListening()
        container.executionEngine.emergencyStop()
    }

    fun respondToConfirmation(approved: Boolean) = container.executionEngine.respondToConfirmation(approved)

    fun clearTaskError() = container.executionEngine.clearError()

    fun setVoiceLocale(localeTag: String) {
        _voiceLocale.value = localeTag
    }

    fun updateOverlayAppearance(sizeDp: Int, opacity: Float) {
        OverlayStateBridge.updateAppearance(sizeDp, opacity)
    }

    fun selectGamingPreset(preset: TouchLayoutPreset) = container.sixFingerController.applyPreset(preset)
    fun selectPointerTarget(count: Int) = container.sixFingerController.setPointerCountTarget(count)
    fun setTouchSensitivity(value: Float) = container.sixFingerController.setSensitivity(value)
    fun moveGamingSlot(index: Int, x: Float, y: Float) = container.sixFingerController.moveSlot(index, x, y)

    fun triggerGamingRole(role: GamingControlRole) {
        viewModelScope.launch {
            val (_, note) = container.sixFingerController.triggerGamingRole(role)
            _sixFingerPreviewMessage.value = note
        }
    }

    fun selectAiProvider(provider: NexusAiProvider) {
        container.externalAiClient.setActiveProvider(provider)
        val loaded = ExternalProviderConfig(
            activeProvider = provider,
            baseUrl = container.externalAiClient.loadProviderBaseUrl(provider),
            modelName = container.externalAiClient.loadProviderModel(provider),
            apiKey = container.externalAiClient.loadProviderKey(provider),
            allowAutoScreenshotUpload = false,
        )
        _externalProviderConfig.value = loaded
    }

    fun runSixFingerWaveDemo() {
        viewModelScope.launch {
            val hasService = AccessibilityBridge.serviceInstance != null
            val (_, note) = container.sixFingerController.executeSixPointWave(
                count = pointerTargetCount.value,
                executeOnSystem = hasService
            )
            _sixFingerPreviewMessage.value = note
        }
    }

    fun toggleOverlayService() {
        val ctx = getApplication<Application>()
        if (OverlayStateBridge.isRunning.value) {
            ctx.stopService(Intent(ctx, FloatingOverlayService::class.java))
        } else if (Settings.canDrawOverlays(ctx)) {
            val intent = Intent(ctx, FloatingOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        } else {
            _selectedTab.value = MainTab.PERMISSIONS
        }
    }

    fun startMediaProjectionService(resultCode: Int, data: Intent) {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, ScreenCaptureService::class.java).apply {
            putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureService.EXTRA_DATA_INTENT, data)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(intent)
        } else {
            ctx.startService(intent)
        }
    }

    fun stopMediaProjectionService() {
        val ctx = getApplication<Application>()
        ctx.startService(Intent(ctx, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_STOP
        })
    }

    fun inspectCurrentScreenNow(): String {
        val snap = AccessibilityBridge.captureCurrentScreen()
        return if (snap != null) {
            val ocr = container.ocrEngine.extractFromSnapshot(snap)
            container.performanceMonitor.recordOcrLatency(ocr.latencyMs)
            val preview = ocr.regions.take(12).joinToString(" • ") { it.text }
            "التطبيق: ${snap.appLabel}\nعناصر قابلة للنقر: ${snap.clickableCount} | حقول كتابة: ${snap.editableCount}\nOCR: ${ocr.latencyMs}ms\nالنصوص: $preview"
        } else {
            "خدمة إمكانية الوصول غير مفعّلة حالياً. فعّلها من تبويب الصلاحيات لقراءة الشاشة والتحكم بها محلياً."
        }
    }

    fun sendSyrianMessage(userText: String) {
        val clean = userText.trim()
        if (clean.isBlank()) return

        // Fast voice/text command interception works both Online and Offline
        val lower = clean.lowercase()
        when {
            lower == "وقف" || lower == "توقف" || lower == "stop" -> {
                pauseTask()
                appendInstantReply("تمام، وقّفت المهمة مؤقتاً.")
                return
            }
            lower == "كمل" || lower == "استئناف" || lower == "resume" -> {
                resumeTask()
                appendInstantReply("ماشي الحال، كمّلت التنفيذ.")
                return
            }
            lower == "إلغاء" || lower == "الغي" || lower == "إيقاف طارئ" -> {
                emergencyStop()
                appendInstantReply("تم الإيقاف الطارئ فوراً.")
                return
            }
            lower.contains("وضع صامت") || lower.contains("اوفلاين") -> {
                setOperatingMode(OperatingMode.OFFLINE_SILENT)
                _chatMessages.update {
                    it + ChatMessage(isUser = true, text = clean) + ChatMessage(
                        isUser = false,
                        text = "تم التحويل للوضع الصامت دون إنترنت: يمكنك الكتابة والاستماع المحلي وقراءة الشاشة والتحكم بها بدون أي ردود صوتية.",
                        providerTag = "نظام محلي"
                    )
                }
                return
            }
            lower.contains("اقرأ الشاشة") || lower.contains("شوف الشاشة") -> {
                val report = inspectCurrentScreenNow()
                _chatMessages.update {
                    it + ChatMessage(isUser = true, text = clean) + ChatMessage(
                        isUser = false,
                        text = report,
                        providerTag = "NEXUS Vision (محلي)"
                    )
                }
                container.voiceManager.speakIfAllowed(
                    report.take(180),
                    isOfflineSilentMode = operatingMode.value == OperatingMode.OFFLINE_SILENT
                )
                return
            }
        }

        // In Offline Silent Mode or when internet is off, execute typed/dictated text locally with ZERO TTS
        if (operatingMode.value == OperatingMode.OFFLINE_SILENT || !isOnline.value) {
            _chatError.value = null
            _chatMessages.update {
                it + ChatMessage(isUser = true, text = clean) + ChatMessage(
                    isUser = false,
                    text = "تم تحويل الأمر \"$clean\" للتنفيذ المحلي الصامت (بدون شبكة أو ردود صوتية).",
                    providerTag = "Local Silent Engine"
                )
            }
            container.executionEngine.startAutonomousTask(goal = clean)
            return
        }

        _chatError.value = null
        val historySnapshot = _chatMessages.value.map { it.isUser to it.text }
        val userMsg = ChatMessage(isUser = true, text = clean)
        val placeholderId = java.util.UUID.randomUUID().toString()
        _chatMessages.update {
            it + userMsg + ChatMessage(id = placeholderId, isUser = false, text = "", isStreaming = true)
        }

        viewModelScope.launch {
            _isChatStreaming.value = true
            try {
                val activeCfg = container.externalAiClient.loadConfig()
                val screenContext = AccessibilityBridge.captureCurrentScreen()?.toCompactPromptContext(18).orEmpty()
                val systemPrompt = if (_voiceLocale.value.startsWith("en")) {
                    "You are NEXUS AI, a concise autonomous Android assistant."
                } else {
                    "إنت NEXUS AI، مساعد أندرويد ذكي ومختصر بالعربية."
                }
                if (activeCfg.activeProvider.requiresApiKey && activeCfg.apiKey.isNotBlank()) {
                    val contextualPrompt = if (screenContext.isNotBlank()) {
                        "سياق الشاشة المحلي (دون رفع صورة):\n$screenContext\n\nالطلب: $clean"
                    } else {
                        clean
                    }
                    val reply = container.externalAiClient.chatCompletion(
                        prompt = contextualPrompt,
                        systemPrompt = systemPrompt,
                        overrideProvider = activeCfg.activeProvider
                    )
                    _chatMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == placeholderId) {
                                msg.copy(text = reply, isStreaming = false, providerTag = "${activeCfg.activeProvider.displayName} • ${activeCfg.modelName}")
                            } else msg
                        }
                    }
                    container.voiceManager.speakIfAllowed(
                        reply,
                        isOfflineSilentMode = operatingMode.value == OperatingMode.OFFLINE_SILENT
                    )
                } else {
                    val (fullReply, modelUsed) = container.firebaseAiClient.streamSyrianConversation(
                        historyPairs = historySnapshot,
                        userMessage = clean,
                        screenContext = screenContext,
                        onChunk = { partial ->
                            _chatMessages.update { list ->
                                list.map { msg ->
                                    if (msg.id == placeholderId) msg.copy(text = partial, isStreaming = true) else msg
                                }
                            }
                        }
                    )
                    if (fullReply.isBlank()) {
                        _chatMessages.update { list -> list.filterNot { it.id == placeholderId } }
                        _chatError.value = "أعاد النموذج رداً فارغاً."
                    } else {
                        _chatMessages.update { list ->
                            list.map { msg ->
                                if (msg.id == placeholderId) {
                                    msg.copy(text = fullReply, isStreaming = false, providerTag = modelUsed)
                                } else msg
                            }
                        }
                        container.voiceManager.speakIfAllowed(
                            fullReply,
                            isOfflineSilentMode = operatingMode.value == OperatingMode.OFFLINE_SILENT
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                tryExternalFallbackOrReport(placeholderId, clean, "انتهت مهلة الاتصال بمزوّد الذكاء الاصطناعي.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                tryExternalFallbackOrReport(placeholderId, clean, e.localizedMessage ?: "تعذّر التواصل مع مزوّد الذكاء الاصطناعي.")
            } finally {
                _isChatStreaming.value = false
            }
        }
    }

    private suspend fun tryExternalFallbackOrReport(placeholderId: String, userText: String, primaryError: String) {
        val fallbackProvider = container.externalAiClient.findFirstConfiguredExternalProvider()
        if (fallbackProvider != null && fallbackProvider != container.externalAiClient.loadConfig().activeProvider) {
            runCatching {
                val modelLabel = container.externalAiClient.loadProviderModel(fallbackProvider)
                val reply = container.externalAiClient.chatCompletion(
                    prompt = userText,
                    systemPrompt = "إنت NEXUS AI، رد باختصار ووضوح.",
                    overrideProvider = fallbackProvider
                )
                _chatMessages.update { list ->
                    list.map { msg ->
                        if (msg.id == placeholderId) {
                            msg.copy(text = reply, isStreaming = false, providerTag = "${fallbackProvider.displayName} • $modelLabel")
                        } else msg
                    }
                }
                container.voiceManager.speakIfAllowed(
                    reply,
                    isOfflineSilentMode = operatingMode.value == OperatingMode.OFFLINE_SILENT
                )
            }.onFailure { extErr ->
                _chatMessages.update { list -> list.filterNot { it.id == placeholderId } }
                _chatError.value = "$primaryError | المزوّد الاحتياطي (${fallbackProvider.displayName}): ${extErr.localizedMessage}"
            }
        } else {
            _chatMessages.update { list -> list.filterNot { it.id == placeholderId } }
            _chatError.value = primaryError
        }
    }

    private fun appendInstantReply(reply: String) {
        _chatMessages.update {
            it + ChatMessage(isUser = false, text = reply, providerTag = "أمر فوري محلي")
        }
        container.voiceManager.speakIfAllowed(
            reply,
            isOfflineSilentMode = operatingMode.value == OperatingMode.OFFLINE_SILENT
        )
    }

    fun startVoiceListening() {
        val preferOffline = operatingMode.value == OperatingMode.OFFLINE_SILENT || !isOnline.value
        _chatError.value = null
        container.voiceManager.startListening(
            preferOffline = preferOffline,
            localeTag = _voiceLocale.value,
            onResult = { spoken -> sendSyrianMessage(spoken) },
            onError = { err -> _chatError.value = err }
        )
    }

    fun interruptVoice() {
        container.voiceManager.interruptSpeech()
        container.voiceManager.stopListening()
    }

    fun saveExternalProvider(config: ExternalProviderConfig) {
        container.externalAiClient.saveConfig(config)
        _externalProviderConfig.value = config
    }

    fun clearLogs() {
        viewModelScope.launch { container.memoryRepository.clearLogs() }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch { container.memoryRepository.deleteTask(id) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { container.memoryRepository.deleteMemory(id) }
    }

    fun buildHonestStatusMatrix(): List<DiagnosticsItem> {
        val m = performanceMetrics.value
        val v = voiceState.value
        return listOf(
            DiagnosticsItem(
                titleAr = "الواجهة العائمة ثلاثية الأبعاد والقائمة الشعاعية",
                detailAr = "كرة WindowManager قابلة للسحب وتحفظ موقعها مع 7 عناصر تحكم سريعة.",
                status = if (Settings.canDrawOverlays(getApplication())) FeatureStatus.FULLY_IMPLEMENTED else FeatureStatus.REQUIRES_PERMISSION,
            ),
            DiagnosticsItem(
                titleAr = "محرك اللمس المتعدد (6–7 أصابع) ووضع الألعاب",
                detailAr = "يعرض حتى 7 مؤشرات قابلة للسحب ويستخدم التزامن الحقيقي أو الجدولة المتتابعة حسب قدرة الجهاز الفعلية.",
                status = FeatureStatus.DEVICE_DEPENDENT,
                metric = "${m.maxGestureStrokes} مسار متزامن"
            ),
            DiagnosticsItem(
                titleAr = "الذكاء السحابي Gemini (Firebase AI Logic)",
                detailAr = "تخطيط JSON منظم وتدفق مباشر عبر gemini-4-hydrogen مع تحويل احتياطي تلقائي إلى gemini-3.5-flash-lite.",
                status = FeatureStatus.FULLY_IMPLEMENTED,
                metric = if (m.lastAiLatencyMs > 0) "${m.lastAiLatencyMs}ms" else "جاهز"
            ),
            DiagnosticsItem(
                titleAr = "خدمة إمكانية الوصول وقراءة الشاشة",
                detailAr = "فحص شجرة العناصر، النقر، الكتابة، والتمرير السريع محلياً دون جولات سحابية.",
                status = if (isAccessibilityConnected.value) FeatureStatus.FULLY_IMPLEMENTED else FeatureStatus.REQUIRES_PERMISSION,
            ),
            DiagnosticsItem(
                titleAr = "التعرّف الصوتي والنطق السوري (ar-SY)",
                detailAr = v.statusNoteAr,
                status = if (v.exactSyrianVoiceFound) FeatureStatus.FULLY_IMPLEMENTED else FeatureStatus.DEVICE_DEPENDENT,
                metric = v.selectedLocaleTag
            ),
            DiagnosticsItem(
                titleAr = "الوضع الصامت دون إنترنت",
                detailAr = "تنفيذ محلي خفيف عبر Accessibility وذاكرة Room دون شبكة أو صوت نهائياً.",
                status = FeatureStatus.FULLY_IMPLEMENTED,
            ),
            DiagnosticsItem(
                titleAr = "التقاط الشاشة المحلي MediaProjection",
                detailAr = "تحليل محلي بالكامل (دون رفع الصور تلقائياً) ويتطلب موافقة صريحة لكل جلسة وفق قيود Android 14.",
                status = if (isCapturingScreen.value) FeatureStatus.FULLY_IMPLEMENTED else FeatureStatus.REQUIRES_PERMISSION,
            ),
            DiagnosticsItem(
                titleAr = "OCR المحلي الخفيف",
                detailAr = "استخراج فوري عبر شجرة Accessibility مع تحليل تباين الأسطر. حزمة ML Kit القابلة للتنزيل اختيارية لتخفيف الرام.",
                status = FeatureStatus.PARTIALLY_IMPLEMENTED,
                metric = if (m.lastOcrLatencyMs > 0) "${m.lastOcrLatencyMs}ms" else "خفيف"
            ),
            DiagnosticsItem(
                titleAr = "التقاط صوت التطبيقات الأخرى (Playback Capture)",
                detailAr = "يحترم التطبيقات التي تمنع التسجيل وفق سياسات أندرويد والأمان.",
                status = FeatureStatus.PLATFORM_RESTRICTED,
            ),
        )
    }

    override fun onCleared() {
        container.voiceManager.release()
        container.networkMonitor.release()
        super.onCleared()
    }
}
