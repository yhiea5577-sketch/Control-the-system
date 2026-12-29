package com.example.cybermind.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.cybermind.ai.ExternalProviderConfig
import com.example.cybermind.core.DiagnosticsItem
import com.example.cybermind.core.FeatureStatus
import com.example.cybermind.monitoring.PerformanceMetrics
import com.example.cybermind.storage.ActionLogEntity
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SilentAmber
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedEmerald

@Composable
fun DiagnosticsScreen(
    metrics: PerformanceMetrics,
    statusMatrix: List<DiagnosticsItem>,
    externalConfig: ExternalProviderConfig,
    recentLogs: List<ActionLogEntity>,
    onSelectProvider: (com.example.cybermind.ai.NexusAiProvider) -> Unit,
    onSaveExternalConfig: (ExternalProviderConfig) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var baseUrl by remember(externalConfig) { mutableStateOf(externalConfig.baseUrl) }
    var modelName by remember(externalConfig) { mutableStateOf(externalConfig.modelName) }
    var apiKey by remember(externalConfig) { mutableStateOf(externalConfig.apiKey) }
    var savedNotice by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Real Device & Performance Benchmarks
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("قياسات الأداء الفعلية والجهاز", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        text = "${metrics.deviceModel} • ${metrics.androidVersion} • ${metrics.cpuAbi}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan
                    )
                    BenchmarkLine("زمن إقلاع التطبيق", "${metrics.startupTimeMs} ms")
                    BenchmarkLine("ذاكرة التطبيق / الجهاز", "${metrics.appRamUsedMb} MB / ${metrics.deviceTotalRamMb} MB")
                    BenchmarkLine("آخر استجابة ذكاء سحابي", if (metrics.lastAiLatencyMs > 0) "${metrics.lastAiLatencyMs} ms" else "لم يُنفّذ طلب بعد")
                    BenchmarkLine("آخر زمن لمس / إيماءة", if (metrics.lastTouchLatencyMs > 0) "${metrics.lastTouchLatencyMs} ms" else "—")
                    BenchmarkLine("آخر زمن قراءة OCR", if (metrics.lastOcrLatencyMs > 0) "${metrics.lastOcrLatencyMs} ms" else "—")
                    BenchmarkLine("أقصى مسارات لمس متزامنة", "${metrics.maxGestureStrokes} مسار (${metrics.maxGestureDurationMs / 1000}s)")
                    BenchmarkLine("استخدام الحصة السحابية (هذه الجلسة)", "${metrics.totalAiRequests} طلب • ${metrics.totalActionsExecuted} إجراء")
                }
            }
        }

        // AI Providers Config (Gemini + DeepSeek + OpenAI + OpenRouter + Claude + Custom)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("مزوّدو الذكاء الاصطناعي (6 خيارات)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        StatusPill("مشفّر AES-256", VerifiedEmerald)
                    }
                    Text(
                        text = "اختر المزوّد: Gemini يعمل فوراً عبر Firebase AI Logic دون مفتاح، وتُشفّر مفاتيح DeepSeek / OpenAI / OpenRouter / Claude محلياً عبر Android Keystore. لقطات الشاشة لا تُرفع تلقائياً أبداً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(com.example.cybermind.ai.NexusAiProvider.entries) { provider ->
                            androidx.compose.material3.FilterChip(
                                selected = externalConfig.activeProvider == provider,
                                onClick = {
                                    onSelectProvider(provider)
                                    savedNotice = false
                                },
                                label = { Text(provider.displayName) }
                            )
                        }
                    }
                    if (externalConfig.activeProvider.requiresApiKey) {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it; savedNotice = false },
                            label = { Text("Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = modelName,
                            onValueChange = { modelName = it; savedNotice = false },
                            label = { Text("اسم النموذج") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it; savedNotice = false },
                            label = { Text("مفتاح API (${externalConfig.activeProvider.displayName})") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveExternalConfig(
                                    externalConfig.copy(
                                        baseUrl = baseUrl,
                                        modelName = modelName,
                                        apiKey = apiKey,
                                        allowAutoScreenshotUpload = false
                                    )
                                )
                                savedNotice = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_provider_button")
                        ) {
                            Text(if (savedNotice) "تم التشفير والحفظ بأمان ✓" else "حفظ مفتاح ${externalConfig.activeProvider.displayName}")
                        }
                    }
                }
            }
        }

        // Honest Implementation Status Matrix
        item {
            Text(
                text = "مصفوفة الحالة الصادقة للميزات",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(statusMatrix) { row ->
            val color = when (row.status) {
                FeatureStatus.FULLY_IMPLEMENTED -> VerifiedEmerald
                FeatureStatus.PARTIALLY_IMPLEMENTED -> CyberCyan
                FeatureStatus.REQUIRES_PERMISSION -> SilentAmber
                FeatureStatus.DEVICE_DEPENDENT -> NeuralViolet
                FeatureStatus.PLATFORM_RESTRICTED -> EmergencyCrimson
            }
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.titleAr,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(row.status.labelAr, color)
                    }
                    Text(text = row.detailAr, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (row.metric.isNotBlank()) {
                        Text(
                            text = row.metric,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = color
                        )
                    }
                }
            }
        }

        // Action History Log
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("سجل الإجراءات المنفذة (${recentLogs.size})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                if (recentLogs.isNotEmpty()) {
                    OutlinedButton(onClick = onClearLogs, modifier = Modifier.height(48.dp)) {
                        Text("مسح السجل")
                    }
                }
            }
        }
        items(recentLogs.take(15), key = { it.id }) { log ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = ObsidianCard,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${log.actionType} • ${log.targetLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (log.succeeded) VerifiedEmerald else EmergencyCrimson
                        )
                        Text(
                            text = "${log.latencyMs}ms • خطر: ${log.riskLevel}",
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

@Composable
private fun BenchmarkLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}
