package com.example.cybermind.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cybermind.core.AgentPlan
import com.example.cybermind.core.AgentState
import com.example.cybermind.core.ChatMessage
import com.example.cybermind.core.OperatingMode
import com.example.cybermind.core.StepStatus
import com.example.cybermind.core.TaskStep
import com.example.cybermind.storage.TaskRecordEntity
import com.example.cybermind.voice.VoiceDiagnostics
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SilentAmber
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedEmerald

@Composable
fun ConsoleAndVoiceScreen(
    operatingMode: OperatingMode,
    agentState: AgentState,
    activePlan: AgentPlan?,
    statusMessage: String,
    isPaused: Boolean,
    lastError: String?,
    tasksHistory: List<TaskRecordEntity>,
    chatMessages: List<ChatMessage>,
    isChatStreaming: Boolean,
    chatError: String?,
    voiceState: VoiceDiagnostics,
    voiceLocale: String,
    onSelectVoiceLocale: (String) -> Unit,
    onStartTask: (String) -> Unit,
    onPauseTask: () -> Unit,
    onResumeTask: () -> Unit,
    onEmergencyStop: () -> Unit,
    onClearError: () -> Unit,
    onDeleteTask: (Long) -> Unit,
    onSendChat: (String) -> Unit,
    onStartMic: () -> Unit,
    onInterruptVoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Autonomous Tasks, 1 = Syrian Voice

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("subtab_tasks")
            ) {
                Text("المهام الذاتية")
            }
            SegmentedButton(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("subtab_voice")
            ) {
                Text("المحادثة السورية")
            }
        }

        if (subTab == 0) {
            AutonomousTasksPanel(
                operatingMode = operatingMode,
                agentState = agentState,
                activePlan = activePlan,
                statusMessage = statusMessage,
                isPaused = isPaused,
                lastError = lastError,
                tasksHistory = tasksHistory,
                onStartTask = onStartTask,
                onPauseTask = onPauseTask,
                onResumeTask = onResumeTask,
                onEmergencyStop = onEmergencyStop,
                onClearError = onClearError,
                onDeleteTask = onDeleteTask,
            )
        } else {
            SyrianVoicePanel(
                operatingMode = operatingMode,
                chatMessages = chatMessages,
                isChatStreaming = isChatStreaming,
                chatError = chatError,
                voiceState = voiceState,
                voiceLocale = voiceLocale,
                onSelectVoiceLocale = onSelectVoiceLocale,
                onSendChat = onSendChat,
                onStartMic = onStartMic,
                onInterruptVoice = onInterruptVoice,
            )
        }
    }
}

@Composable
private fun AutonomousTasksPanel(
    operatingMode: OperatingMode,
    agentState: AgentState,
    activePlan: AgentPlan?,
    statusMessage: String,
    isPaused: Boolean,
    lastError: String?,
    tasksHistory: List<TaskRecordEntity>,
    onStartTask: (String) -> Unit,
    onPauseTask: () -> Unit,
    onResumeTask: () -> Unit,
    onEmergencyStop: () -> Unit,
    onClearError: () -> Unit,
    onDeleteTask: (Long) -> Unit,
) {
    var taskInput by remember { mutableStateOf("") }
    val presets = listOf(
        "افتح المتصفح وابحث عن أخبار التقنية ولخص النتائج",
        "نفذ موجة لمس سداسية النقاط",
        "اقرأ الشاشة الحالية ولخص العناصر التفاعلية",
        "افتح الإعدادات ومرر للأسفل",
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "إدخال مهمة ذاتية",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        StatusPill(
                            text = operatingMode.labelAr,
                            color = if (operatingMode == OperatingMode.ONLINE_AUTONOMOUS) CyberCyan else SilentAmber
                        )
                    }
                    OutlinedTextField(
                        value = taskInput,
                        onValueChange = { taskInput = it },
                        label = { Text("اكتب الهدف بالعربية أو الإنجليزية...") },
                        placeholder = { Text("مثال: افتح المتصفح وابحث عن أفضل تطبيقات التصميم") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_goal_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { preset ->
                            FilterChip(
                                selected = false,
                                onClick = { taskInput = preset },
                                label = { Text(preset, maxLines = 1) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (taskInput.isNotBlank()) onStartTask(taskInput)
                            },
                            enabled = taskInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (operatingMode == OperatingMode.ONLINE_AUTONOMOUS) CyberCyan else SilentAmber,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("execute_task_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تنفيذ ذاتي")
                        }
                        if (isPaused) {
                            FilledTonalButton(
                                onClick = onResumeTask,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("resume_task_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "استئناف")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onPauseTask,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pause_task_button")
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = "إيقاف مؤقت")
                            }
                        }
                        Button(
                            onClick = onEmergencyStop,
                            colors = ButtonDefaults.buttonColors(containerColor = EmergencyCrimson),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("emergency_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "إيقاف طارئ")
                        }
                    }
                }
            }
        }

        if (!lastError.isNullOrBlank()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = EmergencyCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmergencyCrimson.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = EmergencyCrimson)
                        Text(
                            text = lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = EmergencyCrimson,
                            modifier = Modifier.weight(1f)
                        )
                        TextButtonSmall("إخفاء", onClearError)
                    }
                }
            }
        }

        if (activePlan != null) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تقدم التنفيذ الحالي",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            StatusPill(text = agentState.labelAr, color = CyberCyan)
                        }
                        Text(
                            text = "${activePlan.summary}\nالمزود: ${activePlan.providerUsed}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.labelLarge,
                            color = CyberCyan
                        )
                        activePlan.steps.forEach { step ->
                            StepRow(step)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "سجل المهام المحفوظة محلياً (Room)",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (tasksHistory.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "لا توجد مهام منفذة بعد. أدخل هدفك بالأعلى لبدء أول مهمة ذاتية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(tasksHistory, key = { it.id }) { task ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(task.goal, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                text = "${task.completedSteps}/${task.totalSteps} خطوة • ${task.durationMs}ms • ${task.providerUsed}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { onDeleteTask(task.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف المهمة", tint = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepRow(step: TaskStep) {
    val (icon, tint) = when (step.status) {
        StepStatus.SUCCEEDED -> Icons.Rounded.CheckCircle to VerifiedEmerald
        StepStatus.FAILED -> Icons.Rounded.ErrorOutline to EmergencyCrimson
        StepStatus.RUNNING -> Icons.Rounded.HourglassTop to CyberCyan
        StepStatus.SKIPPED -> Icons.Rounded.VolumeOff to SilentAmber
        StepStatus.PENDING -> Icons.Rounded.RadioButtonUnchecked to TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianCardElevated, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (step.status == StepStatus.RUNNING) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyberCyan)
        } else {
            Icon(icon, contentDescription = step.status.name, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "${step.index + 1}. ${step.title}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            if (step.resultNote.isNotBlank()) {
                Text(
                    text = step.resultNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = tint
                )
            } else if (step.action.reasoning.isNotBlank()) {
                Text(
                    text = step.action.reasoning,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SyrianVoicePanel(
    operatingMode: OperatingMode,
    chatMessages: List<ChatMessage>,
    isChatStreaming: Boolean,
    chatError: String?,
    voiceState: VoiceDiagnostics,
    voiceLocale: String,
    onSelectVoiceLocale: (String) -> Unit,
    onSendChat: (String) -> Unit,
    onStartMic: () -> Unit,
    onInterruptVoice: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val isOffline = operatingMode == OperatingMode.OFFLINE_SILENT

    Column(modifier = Modifier.fillMaxSize()) {
        // Honest Syrian TTS & Offline Dictation diagnostics banner
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (isOffline) SilentAmber.copy(alpha = 0.14f)
            else if (voiceState.exactSyrianVoiceFound) VerifiedEmerald.copy(alpha = 0.12f)
            else NeuralViolet.copy(alpha = 0.15f),
            border = BorderStroke(
                1.dp,
                if (isOffline) SilentAmber.copy(alpha = 0.5f)
                else if (voiceState.exactSyrianVoiceFound) VerifiedEmerald.copy(alpha = 0.5f)
                else NeuralViolet.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = if (isOffline) SilentAmber else CyberCyan
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOffline) "أوفلاين صامت: الاستماع والكتابة للتحكم المحلي"
                        else "فحص الصوت ($voiceLocale): ${voiceState.selectedLocaleTag}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                    Text(
                        text = if (isOffline) "يمكنك الإملاء والكتابة وقراءة الشاشة والتحكم بها محلياً (الردود الصوتية معطّلة)."
                        else voiceState.statusNoteAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (voiceState.isSpeaking || voiceState.isListening) {
                    IconButton(onClick = onInterruptVoice) {
                        Icon(Icons.Rounded.Stop, contentDescription = "مقاطعة الصوت", tint = EmergencyCrimson)
                    }
                }
            }
        }

        // Arabic / English Voice Recognition Switcher + Quick local commands
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = voiceLocale.startsWith("ar"),
                    onClick = { onSelectVoiceLocale("ar-SY") },
                    label = { Text("عربي (ar-SY)") }
                )
            }
            item {
                FilterChip(
                    selected = voiceLocale.startsWith("en"),
                    onClick = { onSelectVoiceLocale("en-US") },
                    label = { Text("English") }
                )
            }
            val quickCmds = listOf("اقرأ الشاشة", "انزل لتحت", "ارجع", "الشاشة الرئيسية", "موجة 7 نقاط")
            items(quickCmds) { cmd ->
                FilterChip(
                    selected = false,
                    onClick = { onSendChat(cmd) },
                    label = { Text(cmd) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chatMessages, key = { it.id }) { msg ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.isUser) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (msg.isUser) CyberCyan.copy(alpha = 0.16f) else ObsidianCard,
                        border = BorderStroke(
                            1.dp,
                            if (msg.isUser) CyberCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = msg.text.ifBlank { if (msg.isStreaming) "..." else "" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            if (msg.providerTag.isNotBlank()) {
                                Text(
                                    text = msg.providerTag,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!chatError.isNullOrBlank()) {
            Text(
                text = chatError,
                style = MaterialTheme.typography.bodySmall,
                color = EmergencyCrimson,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledIconButton(
                onClick = if (voiceState.isListening) onInterruptVoice else onStartMic,
                enabled = true,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (voiceState.isListening) EmergencyCrimson else if (isOffline) SilentAmber else NeuralViolet,
                    contentColor = if (isOffline && !voiceState.isListening) ObsidianVoid else Color.White
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("voice_mic_button")
            ) {
                Icon(
                    imageVector = if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isOffline) "إملاء أمر أوفلاين" else "تحدث باللهجة السورية"
                )
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                enabled = true,
                placeholder = { Text(if (isOffline) "اكتب أمراً محلياً (مثل: اقرأ الشاشة أو اضغط بحث)" else "احكي معي أو اكتب بالشامي...") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("voice_chat_input")
            )
            FilledIconButton(
                onClick = {
                    val txt = input
                    input = ""
                    onSendChat(txt)
                },
                enabled = !isChatStreaming && input.isNotBlank(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isOffline) SilentAmber else CyberCyan,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("voice_send_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال")
            }
        }
    }
}

@Composable
private fun TextButtonSmall(label: String, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onClick) {
        Text(label, color = Color.White)
    }
}
