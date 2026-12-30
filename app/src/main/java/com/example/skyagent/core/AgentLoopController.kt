package com.example.skyagent.core

import com.example.skyagent.accessibility.SkydiveAccessibilityService
import com.example.skyagent.ai.MultiProviderApiClient
import com.example.skyagent.data.AgentActionType
import com.example.skyagent.data.AgentCommand
import com.example.skyagent.data.AgentLogEntry
import com.example.skyagent.data.AgentStatus
import com.example.skyagent.data.AgentUiState
import com.example.skyagent.data.ApprovalMatrix
import com.example.skyagent.data.LogSeverity
import com.example.skyagent.data.PendingApproval
import com.example.skyagent.data.SettingsRepository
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class AgentLoopController(
    private val settingsRepository: SettingsRepository,
    val apiClient: MultiProviderApiClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val idCounter = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private var loopJob: Job? = null
    private var approvalDeferred: CompletableDeferred<Boolean>? = null

    private val _state = MutableStateFlow(AgentUiState())
    val state: StateFlow<AgentUiState> = _state.asStateFlow()

    fun setOverlayRunning(running: Boolean) {
        _state.update { it.copy(isOverlayRunning = running) }
    }

    fun updateActivePackage(packageName: String) {
        _state.update { it.copy(activePackageName = packageName) }
        if (loopJob?.isActive == true && settingsRepository.isPackageProtected(packageName)) {
            pauseForProtectedApp(packageName)
        }
    }

    fun setListeningState(listening: Boolean, promptHint: String = "تحدث الآن بأمرك بالعربية…") {
        if (listening) {
            _state.update {
                it.copy(
                    status = AgentStatus.LISTENING,
                    statusMessageAr = promptHint
                )
            }
        } else if (_state.value.status == AgentStatus.LISTENING) {
            _state.update {
                it.copy(
                    status = AgentStatus.IDLE,
                    statusMessageAr = "اضغط «تحدث» لإصدار أمر صوتي جديد."
                )
            }
        }
    }

    fun setTransientMessage(status: AgentStatus, messageAr: String) {
        _state.update {
            it.copy(
                status = status,
                statusMessageAr = messageAr
            )
        }
    }

    fun clearLogs() {
        _state.update { it.copy(logs = emptyList(), lastReasonAr = "") }
    }

    fun startGoal(rawGoal: String) {
        val goal = rawGoal.trim()
        if (goal.isBlank()) {
            setTransientMessage(AgentStatus.ERROR, "لم ألتقط أمراً واضحاً. حاول التحدث أو الكتابة مجدداً.")
            return
        }

        emergencyStop(silent = true)

        val config = settingsRepository.activeConfig.value
        if (config.apiKey.isBlank()) {
            val msg = "يرجى إدخال مفتاح API في تبويب «ربط API» قبل تشغيل الوكيل."
            appendLog("تنبيه إعداد", msg, LogSeverity.ERROR)
            _state.update {
                it.copy(
                    status = AgentStatus.ERROR,
                    statusMessageAr = msg,
                    currentGoal = goal
                )
            }
            return
        }

        val service = SkydiveAccessibilityService.instance
        if (service == null) {
            val msg = "خدمة إمكانية الوصول غير مفعّلة. فعّلها من تبويب «الصلاحيات»."
            appendLog("صلاحية مفقودة", msg, LogSeverity.ERROR)
            _state.update {
                it.copy(
                    status = AgentStatus.ERROR,
                    statusMessageAr = msg,
                    currentGoal = goal
                )
            }
            return
        }

        _state.update {
            it.copy(
                status = AgentStatus.THINKING,
                statusMessageAr = "بدأت تنفيذ: «$goal»",
                currentGoal = goal,
                stepCount = 0,
                pendingApproval = null
            )
        }
        appendLog("مهمة جديدة", goal, LogSeverity.INFO)

        loopJob = scope.launch {
            val history = mutableListOf<String>()
            val maxSteps = _state.value.maxSteps

            try {
                for (step in 1..maxSteps) {
                    val activeService = SkydiveAccessibilityService.instance
                        ?: throw IllegalStateException("انقطعت خدمة إمكانية الوصول أثناء التنفيذ.")

                    val snapshot = activeService.captureScreenSnapshot()
                    _state.update {
                        it.copy(
                            activePackageName = snapshot.packageName,
                            stepCount = step,
                            status = AgentStatus.THINKING,
                            statusMessageAr = "الخطوة $step: قراءة الشاشة والتفكير…"
                        )
                    }

                    if (settingsRepository.isPackageProtected(snapshot.packageName)) {
                        pauseForProtectedApp(snapshot.packageName)
                        return@launch
                    }

                    val commandResult = apiClient.requestNextAction(
                        config = settingsRepository.activeConfig.value,
                        goal = goal,
                        history = history,
                        snapshot = snapshot
                    )

                    val command = commandResult.getOrElse { err ->
                        val msg = err.message ?: "تعذّر الحصول على أمر من النموذج."
                        appendLog("خطأ الذكاء الاصطناعي", msg, LogSeverity.ERROR)
                        _state.update {
                            it.copy(
                                status = AgentStatus.ERROR,
                                statusMessageAr = msg,
                                pendingApproval = null
                            )
                        }
                        return@launch
                    }

                    _state.update { it.copy(lastReasonAr = command.reason) }

                    if (command.action == AgentActionType.DONE) {
                        appendLog("اكتملت المهمة", command.reason, LogSeverity.DONE)
                        _state.update {
                            it.copy(
                                status = AgentStatus.COMPLETED,
                                statusMessageAr = command.reason.ifBlank { "تم إنجاز المهمة بنجاح." },
                                pendingApproval = null
                            )
                        }
                        return@launch
                    }

                    if (requiresApproval(command.action, settingsRepository.approvalMatrix.value)) {
                        val deferred = CompletableDeferred<Boolean>()
                        approvalDeferred = deferred
                        val approval = PendingApproval(
                            id = idCounter.getAndIncrement(),
                            command = command,
                            titleAr = "هل تسمح بـ: ${command.action.labelAr}؟",
                            detailAr = "${command.describeForUserAr()}\nالسبب: ${command.reason}"
                        )
                        _state.update {
                            it.copy(
                                status = AgentStatus.AWAITING_APPROVAL,
                                statusMessageAr = "بانتظار موافقتك على: ${command.action.labelAr}",
                                pendingApproval = approval
                            )
                        }

                        val allowed = deferred.await()
                        approvalDeferred = null
                        _state.update { it.copy(pendingApproval = null) }

                        if (!allowed) {
                            appendLog("تم رفض الإجراء", "${command.describeForUserAr()} — ${command.reason}", LogSeverity.DENIED)
                            _state.update {
                                it.copy(
                                    status = AgentStatus.STOPPED,
                                    statusMessageAr = "تم رفض الإجراء وإيقاف المهمة بأمان."
                                )
                            }
                            return@launch
                        }
                    }

                    // Double-check protected app immediately before dispatching gesture
                    val currentPkg = activeService.currentPackageName()
                    if (settingsRepository.isPackageProtected(currentPkg)) {
                        pauseForProtectedApp(currentPkg)
                        return@launch
                    }

                    _state.update {
                        it.copy(
                            status = AgentStatus.EXECUTING,
                            statusMessageAr = command.reason.ifBlank { command.describeForUserAr() }
                        )
                    }

                    val executed = executeCommand(activeService, command)
                    if (!executed) {
                        val failMsg = "تعذّر تنفيذ الإجراء: ${command.describeForUserAr()}"
                        appendLog("فشل التنفيذ", failMsg, LogSeverity.ERROR)
                        history.add("FAILED: ${command.action.jsonName} (${command.reason})")
                    } else {
                        appendLog(command.action.labelAr, command.reason, LogSeverity.EXECUTED)
                        history.add("${command.action.jsonName}(${command.x},${command.y}) ${command.text} -> ${command.reason}")
                    }

                    delay(750L)
                }

                val limitMsg = "توقف الوكيل بعد الوصول للحد الأقصى للخطوات ($maxSteps) حفاظاً على الأمان."
                appendLog("حد الأمان", limitMsg, LogSeverity.INFO)
                _state.update {
                    it.copy(
                        status = AgentStatus.COMPLETED,
                        statusMessageAr = limitMsg,
                        pendingApproval = null
                    )
                }
            } catch (_: CancellationException) {
                // Handled gracefully by emergencyStop()
            } catch (e: Exception) {
                val msg = e.message ?: "حدث خطأ غير متوقع أثناء التشغيل."
                appendLog("خطأ نظام", msg, LogSeverity.ERROR)
                _state.update {
                    it.copy(
                        status = AgentStatus.ERROR,
                        statusMessageAr = msg,
                        pendingApproval = null
                    )
                }
            } finally {
                approvalDeferred = null
                _state.update { it.copy(pendingApproval = null) }
            }
        }
    }

    fun approvePendingAction() {
        approvalDeferred?.complete(true)
    }

    fun denyPendingAction() {
        approvalDeferred?.complete(false)
    }

    fun emergencyStop(silent: Boolean = false) {
        apiClient.cancelActiveRequest()
        approvalDeferred?.complete(false)
        approvalDeferred = null
        loopJob?.cancel()
        loopJob = null

        if (!silent) {
            appendLog("إيقاف طارئ", "تم إيقاف الوكيل فوراً بأمر المستخدم.", LogSeverity.BLOCKED)
            _state.update {
                it.copy(
                    status = AgentStatus.STOPPED,
                    statusMessageAr = "تم الإيقاف الطارئ فوراً.",
                    pendingApproval = null
                )
            }
        } else {
            _state.update { it.copy(pendingApproval = null) }
        }
    }

    private fun pauseForProtectedApp(packageName: String) {
        apiClient.cancelActiveRequest()
        approvalDeferred?.complete(false)
        approvalDeferred = null
        loopJob?.cancel()
        loopJob = null

        val msg = "تم إيقاف الوكيل تلقائياً لحمايتك داخل تطبيق محمي: $packageName"
        appendLog("تطبيق محمي", msg, LogSeverity.BLOCKED)
        _state.update {
            it.copy(
                status = AgentStatus.PAUSED_PROTECTED,
                statusMessageAr = msg,
                pendingApproval = null,
                activePackageName = packageName
            )
        }
    }

    private fun requiresApproval(action: AgentActionType, matrix: ApprovalMatrix): Boolean =
        when (action) {
            AgentActionType.TAP -> matrix.confirmTap
            AgentActionType.TYPE -> matrix.confirmType
            AgentActionType.SWIPE -> matrix.confirmSwipe
            AgentActionType.BACK, AgentActionType.HOME -> matrix.confirmNavigation
            AgentActionType.DONE -> false
        }

    private suspend fun executeCommand(
        service: SkydiveAccessibilityService,
        command: AgentCommand
    ): Boolean = when (command.action) {
        AgentActionType.TAP -> service.performTap(command.x.toFloat(), command.y.toFloat())
        AgentActionType.TYPE -> service.performType(
            command.x.toFloat(),
            command.y.toFloat(),
            command.text
        )
        AgentActionType.SWIPE -> service.performSwipe(
            command.x.toFloat(),
            command.y.toFloat(),
            command.x2.toFloat(),
            command.y2.toFloat()
        )
        AgentActionType.BACK -> service.performGlobalBack()
        AgentActionType.HOME -> service.performGlobalHome()
        AgentActionType.DONE -> true
    }

    private fun appendLog(titleAr: String, reasonAr: String, severity: LogSeverity) {
        val entry = AgentLogEntry(
            id = idCounter.getAndIncrement(),
            timeFormatted = timeFormat.format(Date()),
            titleAr = titleAr,
            reasonAr = reasonAr,
            severity = severity
        )
        _state.update {
            it.copy(logs = (listOf(entry) + it.logs).take(40))
        }
    }
}
