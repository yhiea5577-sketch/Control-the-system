package com.example.cybermind.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.cybermind.core.AgentState
import com.example.cybermind.core.OperatingMode
import com.example.cybermind.monitoring.PerformanceMetrics
import com.example.cybermind.multitouch.TouchSlotState
import com.example.cybermind.ui3d.InteractiveOrbStage
import com.example.cybermind.voice.VoiceDiagnostics
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SilentAmber
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedEmerald

@Composable
fun HomeCommandScreen(
    operatingMode: OperatingMode,
    agentState: AgentState,
    statusMessage: String,
    isOnline: Boolean,
    isAccessibilityConnected: Boolean,
    isOverlayRunning: Boolean,
    touchSlots: List<TouchSlotState>,
    orbSizeDp: Int,
    orbOpacity: Float,
    metrics: PerformanceMetrics,
    voiceState: VoiceDiagnostics,
    sixFingerPreviewMessage: String?,
    onSelectMode: (OperatingMode) -> Unit,
    onToggleOverlay: () -> Unit,
    onUpdateOrbAppearance: (Int, Float) -> Unit,
    onTestSixFinger: () -> Unit,
    onOpenConsole: () -> Unit,
    onOpenPermissions: () -> Unit,
    onPauseTask: () -> Unit,
    onResumeTask: () -> Unit,
    onEmergencyStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_nexus_hero)
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Command Banner with generated NEXUS AI prism visual
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(
                    1.dp,
                    if (operatingMode == OperatingMode.ONLINE_AUTONOMOUS) CyberCyan.copy(alpha = 0.35f)
                    else SilentAmber.copy(alpha = 0.45f)
                )
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_nexus_hero,
                        contentDescription = "نواة NEXUS AI الذكية ثلاثية الأبعاد",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 8.5f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ObsidianVoid.copy(alpha = 0.2f),
                                        ObsidianVoid.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "NEXUS AI",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            StatusPill(
                                text = agentState.labelAr,
                                color = when (agentState) {
                                    AgentState.ERROR, AgentState.STOPPED -> EmergencyCrimson
                                    AgentState.COMPLETED -> VerifiedEmerald
                                    else -> if (operatingMode == OperatingMode.OFFLINE_SILENT) SilentAmber else CyberCyan
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // Exactly TWO Primary Operating Modes Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "أوضاع التشغيل الأساسية",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeCard(
                        title = "المتصل الذاتي",
                        subtitle = "ذكاء سحابي + صوت سوري",
                        icon = Icons.Rounded.RecordVoiceOver,
                        accent = CyberCyan,
                        selected = operatingMode == OperatingMode.ONLINE_AUTONOMOUS,
                        onClick = { onSelectMode(OperatingMode.ONLINE_AUTONOMOUS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_online_button")
                    )
                    ModeCard(
                        title = "الصامت أوفلاين",
                        subtitle = "بدون إنترنت أو صوت",
                        icon = Icons.Rounded.MicOff,
                        accent = SilentAmber,
                        selected = operatingMode == OperatingMode.OFFLINE_SILENT,
                        onClick = { onSelectMode(OperatingMode.OFFLINE_SILENT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_offline_button")
                    )
                }
            }
        }

        // Offline indicator banner whenever Offline mode OR no network
        if (operatingMode == OperatingMode.OFFLINE_SILENT || !isOnline) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = SilentAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SilentAmber.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (!isOnline) Icons.Rounded.WifiOff else Icons.Rounded.MicOff,
                            contentDescription = "تنبيه الوضع الصامت",
                            tint = SilentAmber
                        )
                        Text(
                            text = if (operatingMode == OperatingMode.OFFLINE_SILENT)
                                "الوضع الصامت دون إنترنت مفعّل — الكتابة والاستماع المحلي وقراءة الشاشة والتحكم بها تعمل بدون شبكة أو ردود صوتية."
                            else
                                "لا يوجد اتصال بالإنترنت حالياً — سيعمل الوكيل محلياً تلقائياً، وستعود الميزات السحابية فور اتصال الشبكة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilentAmber
                        )
                    }
                }
            }
        }

        // Interactive 3D Floating Orb + Radial Control Menu
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "الواجهة العائمة ثلاثية الأبعاد والقائمة الشعاعية",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                InteractiveOrbStage(
                    agentState = agentState,
                    operatingMode = operatingMode,
                    touchSlots = touchSlots,
                    onStartTask = onOpenConsole,
                    onEnterTask = onOpenConsole,
                    onSwitchMode = {
                        onSelectMode(
                            if (operatingMode == OperatingMode.ONLINE_AUTONOMOUS) OperatingMode.OFFLINE_SILENT
                            else OperatingMode.ONLINE_AUTONOMOUS
                        )
                    },
                    onPause = onPauseTask,
                    onResume = onResumeTask,
                    onEmergencyStop = onEmergencyStop,
                    onViewProgress = onOpenConsole,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleOverlay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOverlayRunning) EmergencyCrimson else CyberCyan,
                            contentColor = if (isOverlayRunning) Color.White else ObsidianVoid
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("toggle_overlay_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isOverlayRunning) "إيقاف العائمة" else "تشغيل العائمة")
                    }
                    FilledTonalButton(
                        onClick = onTestSixFinger,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_six_finger_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اختبار 7 نقاط")
                    }
                }
                // Live Resizable & Transparent Floating Orb Controls
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("حجم الكرة العائمة: ${orbSizeDp}dp", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Text("الشفافية: ${(orbOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            androidx.compose.material3.Slider(
                                value = orbSizeDp.toFloat(),
                                onValueChange = { onUpdateOrbAppearance(it.toInt(), orbOpacity) },
                                valueRange = 50f..112f,
                                modifier = Modifier.weight(1f)
                            )
                            androidx.compose.material3.Slider(
                                value = orbOpacity,
                                onValueChange = { onUpdateOrbAppearance(orbSizeDp, it) },
                                valueRange = 0.3f..1.0f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                if (!sixFingerPreviewMessage.isNullOrBlank()) {
                    Text(
                        text = sixFingerPreviewMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberCyan,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // System Readiness Strip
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
                            text = "جاهزية النواة والأداء",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        OutlinedButton(
                            onClick = onOpenPermissions,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_permissions_quick_button")
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("الصلاحيات")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricChip(
                            label = "الوصول",
                            value = if (isAccessibilityConnected) "نشط" else "غير مفعّل",
                            color = if (isAccessibilityConnected) VerifiedEmerald else SilentAmber,
                            icon = Icons.Rounded.AccessibilityNew,
                            modifier = Modifier.weight(1f)
                        )
                        MetricChip(
                            label = "الشبكة",
                            value = if (isOnline) "متصل" else "منقطع",
                            color = if (isOnline) CyberCyan else SilentAmber,
                            icon = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            modifier = Modifier.weight(1f)
                        )
                        MetricChip(
                            label = "مسارات اللمس",
                            value = "${metrics.maxGestureStrokes}",
                            color = CyberCyan,
                            icon = Icons.Rounded.TouchApp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "إقلاع: ${metrics.startupTimeMs}ms • رام: ${metrics.appRamUsedMb}MB",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "صوت: ${voiceState.selectedLocaleTag}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (voiceState.exactSyrianVoiceFound) VerifiedEmerald else TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) accent.copy(alpha = 0.16f) else ObsidianCard,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (selected) 0.25f else 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else TextSecondary
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
        }
    }
}

@Composable
private fun MetricChip(
    label: String,
    value: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(16.dp))
            Text(text = value, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 1)
        }
    }
}
