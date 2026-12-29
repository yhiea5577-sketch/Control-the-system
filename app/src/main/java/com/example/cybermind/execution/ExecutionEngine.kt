package com.example.cybermind.execution

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.example.cybermind.accessibility.AccessibilityBridge
import com.example.cybermind.ai.FirebaseAiClient
import com.example.cybermind.core.ActionType
import com.example.cybermind.core.AgentAction
import com.example.cybermind.core.AgentPlan
import com.example.cybermind.core.AgentState
import com.example.cybermind.core.OperatingMode
import com.example.cybermind.core.PendingConfirmation
import com.example.cybermind.core.StepStatus
import com.example.cybermind.memory.MemoryRepository
import com.example.cybermind.monitoring.PerformanceMonitor
import com.example.cybermind.multitouch.SixFingerController
import com.example.cybermind.networking.NetworkMonitor
import com.example.cybermind.ocr.LocalOcrEngine
import com.example.cybermind.offline.OfflineSilentEngine
import com.example.cybermind.safety.SafetyEngine
import com.example.cybermind.vision.ScreenCaptureBridge
import com.example.cybermind.vision.ScreenDiffAnalyzer
import com.example.cybermind.vision.ScreenSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Persistent autonomous execution engine combining screen perception, cognitive planning,
 * independent safety confirmation gate, high-speed local execution, recovery, and emergency stop.
 */
class ExecutionEngine(
    private val context: Context,
    private val firebaseAi: FirebaseAiClient,
    private val offlineEngine: OfflineSilentEngine,
    private val safetyEngine: SafetyEngine,
    private val sixFingerController: SixFingerController,
    private val ocrEngine: LocalOcrEngine,
    private val memoryRepository: MemoryRepository,
    private val performanceMonitor: PerformanceMonitor,
    private val networkMonitor: NetworkMonitor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeJob: Job? = null
    private var confirmationDeferred: CompletableDeferred<Boolean>? = null

    private val _operatingMode = MutableStateFlow(OperatingMode.ONLINE_AUTONOMOUS)
    val operatingMode: StateFlow<OperatingMode> = _operatingMode.asStateFlow()

    private val _agentState = MutableStateFlow(AgentState.IDLE)
    val agentState: StateFlow<AgentState> = _agentState.asStateFlow()

    private val _activePlan = MutableStateFlow<AgentPlan?>(null)
    val activePlan: StateFlow<AgentPlan?> = _activePlan.asStateFlow()

    private val _statusMessage = MutableStateFlow("النظام جاهز لتنفيذ المهام الذاتية")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var activeTaskDbId: Long = -1L
    private var activeTaskCreatedAt: Long = 0L

    fun setOperatingMode(mode: OperatingMode) {
        _operatingMode.value = mode
        _statusMessage.value = when (mode) {
            OperatingMode.ONLINE_AUTONOMOUS -> "تم التبديل إلى الوضع المتصل الذاتي (صوت سوري + ذكاء سحابي)"
            OperatingMode.OFFLINE_SILENT -> "تم التبديل إلى الوضع الصامت دون إنترنت (بدون صوت أو شبكة)"
        }
    }

    fun toggleOperatingMode() {
        val next = if (_operatingMode.value == OperatingMode.ONLINE_AUTONOMOUS) {
            OperatingMode.OFFLINE_SILENT
        } else {
            OperatingMode.ONLINE_AUTONOMOUS
        }
        setOperatingMode(next)
    }

    fun clearError() {
        _lastError.value = null
        if (_agentState.value == AgentState.ERROR) {
            _agentState.value = AgentState.IDLE
        }
    }

    fun startAutonomousTask(goal: String, onSpeakAllowed: (String) -> Unit = {}) {
        val trimmed = goal.trim()
        if (trimmed.isBlank()) return
        emergencyStop(silent = true)

        activeJob = scope.launch {
            val taskStartMs = SystemClock.elapsedRealtime()
            _lastError.value = null
            _isPaused.value = false
            activeTaskCreatedAt = System.currentTimeMillis()

            try {
                // Step 1: Observe current screen
                _agentState.value = AgentState.PERCEIVING
                _statusMessage.value = "جاري قراءة الشاشة وتحليل العناصر..."
                val beforeSnapshot = AccessibilityBridge.captureCurrentScreen()
                if (beforeSnapshot != null) {
                    val ocr = ocrEngine.extractFromSnapshot(beforeSnapshot)
                    performanceMonitor.recordOcrLatency(ocr.latencyMs)
                }

                // Step 2: Plan (Online Gemini or Offline Silent Engine)
                _agentState.value = AgentState.THINKING
                val mode = _operatingMode.value
                val useOnline = mode == OperatingMode.ONLINE_AUTONOMOUS && networkMonitor.checkCurrentConnectivity()

                val plan = if (useOnline) {
                    _statusMessage.value = "جاري التفكير وبناء خطة (تحليل الشاشة محلي فقط دون رفع اللقطة)..."
                    val memories = memoryRepository.recallRelevant(trimmed)
                        .joinToString("; ") { "${it.keyPhrase}: ${it.valueText}" }
                    // Local-only privacy: screenshots are NEVER uploaded automatically.
                    val localFrame = ScreenCaptureBridge.lastFrame
                    val localBandsInfo = if (localFrame != null) {
                        val (bands, ms) = ocrEngine.analyzeBitmapBands(localFrame)
                        performanceMonitor.recordOcrLatency(ms)
                        "\nLocal CV Edge Bands: $bands (${ms}ms)"
                    } else ""
                    firebaseAi.generateExecutionPlan(
                        goal = trimmed,
                        screenContext = beforeSnapshot?.toCompactPromptContext().orEmpty() + localBandsInfo,
                        memoryHints = memories,
                        screenshot = null,
                    )
                } else {
                    if (mode == OperatingMode.ONLINE_AUTONOMOUS) {
                        _statusMessage.value = "لا يوجد اتصال — تحويل مؤقت للتنفيذ الصامت المحلي..."
                    } else {
                        _statusMessage.value = "وضع صامت: جاري إعداد خطة محلية خفيفة..."
                    }
                    offlineEngine.buildLocalPlan(trimmed, beforeSnapshot)
                }

                _activePlan.value = plan
                activeTaskDbId = memoryRepository.createTask(
                    goal = plan.goal,
                    mode = if (useOnline) OperatingMode.ONLINE_AUTONOMOUS.name else OperatingMode.OFFLINE_SILENT.name,
                    providerUsed = plan.providerUsed,
                    totalSteps = plan.steps.size,
                    summary = plan.summary,
                )

                if (useOnline) {
                    onSpeakAllowed("تكرم عينك، جهّزت خطة من ${plan.steps.size} خطوات وبلّشت التنفيذ.")
                }

                // Step 3: Execute steps sequentially with safety checks & verification
                var completedCount = 0
                var previousSnap: ScreenSnapshot? = beforeSnapshot

                for (i in plan.steps.indices) {
                    while (_isPaused.value) {
                        _agentState.value = AgentState.PAUSED
                        _statusMessage.value = "المهمة متوقفة مؤقتاً عند الخطوة ${i + 1}"
                        delay(250L)
                    }

                    val step = plan.steps[i]
                    updateStepStatus(i, StepStatus.RUNNING, "جاري التنفيذ...")
                    _agentState.value = AgentState.EXECUTING
                    _statusMessage.value = "خطوة ${i + 1}/${plan.steps.size}: ${step.title}"

                    // Independent Safety Gate
                    val riskPrompt = safetyEngine.evaluate(step.action)
                    if (riskPrompt != null) {
                        _agentState.value = AgentState.AWAITING_CONFIRMATION
                        _pendingConfirmation.value = riskPrompt
                        val deferred = CompletableDeferred<Boolean>()
                        confirmationDeferred = deferred
                        val approved = deferred.await()
                        _pendingConfirmation.value = null
                        if (!approved) {
                            updateStepStatus(i, StepStatus.SKIPPED, "رُفض بواسطة المستخدم (حماية الأمان)")
                            memoryRepository.logAction(
                                taskId = activeTaskDbId,
                                actionType = step.action.type.name,
                                targetLabel = step.action.targetLabel,
                                reasoning = "Blocked by user safety confirmation",
                                succeeded = false,
                                latencyMs = 0L,
                                riskLevel = step.action.riskLevel.name
                            )
                            continue
                        }
                    }

                    val actionStart = SystemClock.elapsedRealtime()
                    val (ok, note) = executeLocalAction(step.action, previousSnap)
                    val actionLatency = (SystemClock.elapsedRealtime() - actionStart).coerceAtLeast(1L)

                    memoryRepository.logAction(
                        taskId = activeTaskDbId,
                        actionType = step.action.type.name,
                        targetLabel = step.action.targetLabel.ifBlank { step.title },
                        reasoning = step.action.reasoning,
                        succeeded = ok,
                        latencyMs = actionLatency,
                        riskLevel = step.action.riskLevel.name
                    )

                    previousSnap = AccessibilityBridge.captureCurrentScreen() ?: previousSnap
                    if (ok) {
                        completedCount++
                        updateStepStatus(i, StepStatus.SUCCEEDED, note, actionLatency)
                    } else {
                        updateStepStatus(i, StepStatus.FAILED, note, actionLatency)
                    }
                    delay(200L)
                }

                val totalDuration = (SystemClock.elapsedRealtime() - taskStartMs).coerceAtLeast(1L)
                performanceMonitor.recordTaskDuration(totalDuration)
                val finalStatus = if (completedCount > 0) "COMPLETED" else "NEEDS_PERMISSION"

                memoryRepository.updateTaskProgress(
                    taskId = activeTaskDbId,
                    goal = plan.goal,
                    mode = plan.mode.name,
                    status = finalStatus,
                    providerUsed = plan.providerUsed,
                    totalSteps = plan.steps.size,
                    completedSteps = completedCount,
                    durationMs = totalDuration,
                    summary = plan.summary,
                    createdAtMs = activeTaskCreatedAt,
                )
                memoryRepository.rememberPattern(
                    keyPhrase = trimmed.take(40),
                    valueText = plan.summary,
                    category = "cached_pattern"
                )

                _agentState.value = AgentState.COMPLETED
                _statusMessage.value = "اكتملت المهمة: $completedCount من ${plan.steps.size} خطوة (${totalDuration}ms)"
                if (useOnline) {
                    onSpeakAllowed("خلصت المهمة بنجاح، نفذت $completedCount من ${plan.steps.size} خطوات.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "تعذّر إتمام المهمة."
                _lastError.value = msg
                _agentState.value = AgentState.ERROR
                _statusMessage.value = "حدث خطأ: $msg"
                if (activeTaskDbId > 0L) {
                    val p = _activePlan.value
                    memoryRepository.updateTaskProgress(
                        taskId = activeTaskDbId,
                        goal = trimmed,
                        mode = _operatingMode.value.name,
                        status = "ERROR",
                        providerUsed = p?.providerUsed ?: "—",
                        totalSteps = p?.steps?.size ?: 0,
                        completedSteps = p?.steps?.count { it.status == StepStatus.SUCCEEDED } ?: 0,
                        durationMs = (SystemClock.elapsedRealtime() - taskStartMs).coerceAtLeast(1L),
                        summary = msg,
                        createdAtMs = activeTaskCreatedAt,
                    )
                }
            }
        }
    }

    private suspend fun executeLocalAction(
        action: AgentAction,
        previousSnapshot: ScreenSnapshot?,
    ): Pair<Boolean, String> {
        val hasAccessibility = AccessibilityBridge.serviceInstance != null
        return when (action.type) {
            ActionType.READ_SCREEN -> {
                val snap = AccessibilityBridge.captureCurrentScreen()
                if (snap != null) {
                    val ocr = ocrEngine.extractFromSnapshot(snap)
                    performanceMonitor.recordOcrLatency(ocr.latencyMs)
                    val preview = ocr.regions.take(5).joinToString(" • ") { it.text.take(18) }
                    true to "قراءة ${snap.nodes.size} عنصر في ${snap.appLabel} (${ocr.latencyMs}ms): $preview"
                } else {
                    false to "خدمة إمكانية الوصول غير مفعّلة بعد لقراءة الشاشات الخارجية"
                }
            }
            ActionType.OPEN_APP -> {
                val launched = tryLaunchAppByName(action.targetLabel)
                launched to if (launched) "تم فتح ${action.targetLabel}" else "لم يُعثر على تطبيق باسم ${action.targetLabel}"
            }
            ActionType.TAP_TEXT -> {
                if (!hasAccessibility) return false to "فعّل إمكانية الوصول للنقر الذاتي"
                val ok = AccessibilityBridge.clickNodeByText(action.targetLabel)
                if (ok) {
                    true to "تم النقر على \"${action.targetLabel}\""
                } else {
                    // Fallback: partial match in latest Accessibility snapshot and tap node bounds center
                    val snap = AccessibilityBridge.captureCurrentScreen()
                    val node = snap?.nodes?.firstOrNull { n ->
                        n.displayLabel.contains(action.targetLabel, ignoreCase = true) ||
                            action.targetLabel.contains(n.displayLabel, ignoreCase = true)
                    }
                    if (node != null && node.bounds.width() > 0 && node.bounds.height() > 0) {
                        val dm = context.resources.displayMetrics
                        val nx = (node.bounds.centerX().toFloat() / dm.widthPixels.coerceAtLeast(1)).coerceIn(0.03f, 0.97f)
                        val ny = (node.bounds.centerY().toFloat() / dm.heightPixels.coerceAtLeast(1)).coerceIn(0.03f, 0.97f)
                        sixFingerController.tapNormalized(nx, ny, 0, node.displayLabel.take(14))
                    } else {
                        false to "العنصر \"${action.targetLabel}\" غير ظاهر حالياً"
                    }
                }
            }
            ActionType.TAP_COORD -> {
                sixFingerController.tapNormalized(action.x, action.y, 0, action.targetLabel.ifBlank { "نقر" })
            }
            ActionType.LONG_PRESS -> {
                sixFingerController.tapNormalized(action.x, action.y, 0, "ضغط مطوّل")
            }
            ActionType.DOUBLE_TAP -> {
                sixFingerController.tapNormalized(action.x, action.y, 0, "نقر مزدوج")
                delay(90L)
                sixFingerController.tapNormalized(action.x, action.y, 0, "نقر مزدوج")
            }
            ActionType.TYPE_TEXT -> {
                if (!hasAccessibility) return false to "فعّل إمكانية الوصول للكتابة الذاتية"
                val ok = AccessibilityBridge.typeTextIntoFocusedOrMatching(action.targetLabel, action.inputText)
                ok to if (ok) "تم إدخال النص: ${action.inputText.take(24)}" else "لم يُعثر على حقل إدخال قابل للكتابة"
            }
            ActionType.SCROLL_DOWN -> {
                sixFingerController.swipeNormalized(0.5f, 0.74f, 0.5f, 0.28f, label = "تمرير لأسفل")
            }
            ActionType.SCROLL_UP -> {
                sixFingerController.swipeNormalized(0.5f, 0.30f, 0.5f, 0.75f, label = "تمرير لأعلى")
            }
            ActionType.SWIPE -> {
                sixFingerController.swipeNormalized(action.x, action.y, action.endX, action.endY, action.durationMs)
            }
            ActionType.PINCH -> {
                sixFingerController.pinchNormalized()
            }
            ActionType.MULTI_TOUCH_WAVE -> {
                sixFingerController.executeSixPointWave(executeOnSystem = hasAccessibility)
            }
            ActionType.BACK -> {
                val ok = AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_BACK)
                ok to if (ok) "تم الرجوع" else "يتطلب إمكانية الوصول"
            }
            ActionType.HOME -> {
                val ok = AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_HOME)
                ok to if (ok) "تم فتح الشاشة الرئيسية" else "يتطلب إمكانية الوصول"
            }
            ActionType.RECENTS -> {
                val ok = AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_RECENTS)
                ok to if (ok) "تم عرض التطبيقات الأخيرة" else "يتطلب إمكانية الوصول"
            }
            ActionType.WAIT_STATE -> {
                delay(action.durationMs.coerceIn(300L, 3000L))
                true to "انتظار استقرار الواجهة"
            }
            ActionType.VERIFY -> {
                val after = AccessibilityBridge.captureCurrentScreen()
                val changed = ScreenDiffAnalyzer.hasMeaningfulChange(previousSnapshot, after)
                true to if (changed) "تم التحقق: الشاشة تغيّرت كما هو متوقع" else "تم فحص الشاشة الحالية"
            }
            ActionType.SUMMARIZE -> {
                val snap = AccessibilityBridge.captureCurrentScreen()
                if (snap != null) {
                    val ocr = ocrEngine.extractFromSnapshot(snap)
                    performanceMonitor.recordOcrLatency(ocr.latencyMs)
                    val textPreview = ocr.regions.take(10).joinToString(" | ") { it.text.take(24) }
                    true to "الشاشة: ${snap.appLabel} (${snap.clickableCount} زر، ${snap.editableCount} حقل) — $textPreview"
                } else {
                    false to "فعّل إمكانية الوصول لقراءة الشاشات الخارجية"
                }
            }
        }
    }

    private fun tryLaunchAppByName(name: String): Boolean {
        if (name.isBlank()) return false
        return runCatching {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
            val apps = pm.queryIntentActivities(mainIntent, 0)
            val match = apps.firstOrNull { info ->
                val label = info.loadLabel(pm).toString()
                label.contains(name, ignoreCase = true) ||
                    info.activityInfo.packageName.contains(name, ignoreCase = true)
            } ?: return false
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    fun respondToConfirmation(approved: Boolean) {
        confirmationDeferred?.complete(approved)
        confirmationDeferred = null
    }

    fun pauseTask() {
        _isPaused.value = true
        _agentState.value = AgentState.PAUSED
        _statusMessage.value = "تم إيقاف المهمة مؤقتاً"
    }

    fun resumeTask() {
        _isPaused.value = false
        if (activeJob?.isActive == true) {
            _agentState.value = AgentState.EXECUTING
            _statusMessage.value = "تم استئناف المهمة"
        }
    }

    fun emergencyStop(silent: Boolean = false) {
        confirmationDeferred?.complete(false)
        confirmationDeferred = null
        _pendingConfirmation.value = null
        activeJob?.cancel()
        activeJob = null
        _isPaused.value = false
        sixFingerController.cancelAndHide()
        if (!silent) {
            _agentState.value = AgentState.STOPPED
            _statusMessage.value = "تم الإيقاف الطارئ وإلغاء جميع الإيماءات فوراً"
        }
    }

    private fun updateStepStatus(index: Int, status: StepStatus, note: String, latencyMs: Long = 0L) {
        _activePlan.update { plan ->
            plan?.copy(
                steps = plan.steps.mapIndexed { idx, step ->
                    if (idx == index) step.copy(status = status, resultNote = note, latencyMs = latencyMs)
                    else step
                }
            )
        }
    }
}
