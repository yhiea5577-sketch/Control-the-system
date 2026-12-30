package com.example.skyagent.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skyagent.data.AgentLogEntry
import com.example.skyagent.data.AgentStatus
import com.example.skyagent.data.AgentUiState
import com.example.skyagent.data.LogSeverity
import com.example.skyagent.data.PermissionSnapshot
import com.example.skyagent.data.ProviderConfig
import com.example.skyagent.ui.components.SoapBadgePill
import com.example.skyagent.ui.components.SoapButton
import com.example.skyagent.ui.components.SoapButtonStyle
import com.example.skyagent.ui.components.SoapCard
import com.example.skyagent.ui.components.SoapGlossDivider
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SoapBorder
import com.example.ui.theme.SoapDanger
import com.example.ui.theme.SoapDangerBorder
import com.example.ui.theme.SoapDangerInk
import com.example.ui.theme.SoapDangerSoft
import com.example.ui.theme.SoapInk
import com.example.ui.theme.SoapInkMuted
import com.example.ui.theme.SoapInkSecondary
import com.example.ui.theme.SoapPearlBlue
import com.example.ui.theme.SoapPrimary
import com.example.ui.theme.SoapPrimaryDeep
import com.example.ui.theme.SoapPrimarySoft
import com.example.ui.theme.SoapPureWhite
import com.example.ui.theme.SoapShadowAmbient
import com.example.ui.theme.SoapSuccess
import com.example.ui.theme.SoapSuccessBorder
import com.example.ui.theme.SoapSuccessInk
import com.example.ui.theme.SoapSuccessSoft
import com.example.ui.theme.SoapWarning
import com.example.ui.theme.SoapWarningBorder
import com.example.ui.theme.SoapWarningInk
import com.example.ui.theme.SoapWarningSoft

@Composable
fun ControlScreen(
    agentState: AgentUiState,
    activeConfig: ProviderConfig,
    permissions: PermissionSnapshot,
    onToggleOverlay: () -> Unit,
    onRunGoal: (String) -> Unit,
    onEmergencyStop: () -> Unit,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenApi: () -> Unit
) {
    var goalText by remember { mutableStateOf("") }

    val statusActive = agentState.status in setOf(
        AgentStatus.THINKING,
        AgentStatus.EXECUTING,
        AgentStatus.LISTENING,
        AgentStatus.AWAITING_APPROVAL
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("control_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Soap Gloss Header Card
        item {
            SoapCard(
                cornerRadius = 26.dp,
                elevation = 16.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val orbScale by animateFloatAsState(
                        targetValue = if (agentState.isOverlayRunning || statusActive) 1.05f else 1f,
                        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
                        label = "hero_orb_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .graphicsLayer {
                                scaleX = orbScale
                                scaleY = orbScale
                            }
                            .shadow(14.dp, CircleShape, ambientColor = SoapShadowAmbient, spotColor = SoapPrimary.copy(alpha = 0.35f))
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(SoapPureWhite, Color(0xFFE5EFFD))
                                )
                            )
                            .border(1.5.dp, SoapBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "شعار سكاي أجنت",
                            tint = if (agentState.isOverlayRunning) SoapPrimaryDeep else SoapPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "سكاي أجنت",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SoapInk
                        )
                        Text(
                            text = "وكيل الشاشة الصوتي الذاتي",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoapInkSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val (badgeBg, badgeInk) = statusColors(agentState.status)
                        SoapBadgePill(
                            text = agentState.status.labelAr,
                            backgroundColor = badgeBg,
                            contentColor = badgeInk
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                SoapGlossDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = agentState.statusMessageAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoapInk,
                    modifier = Modifier.fillMaxWidth()
                )

                if (agentState.lastReasonAr.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "آخر سبب من الذكاء: ${agentState.lastReasonAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoapPrimaryDeep
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SoapButton(
                        onClick = onToggleOverlay,
                        style = if (agentState.isOverlayRunning) SoapButtonStyle.SECONDARY else SoapButtonStyle.PRIMARY,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("toggle_floating_menu_button")
                    ) {
                        Icon(
                            imageVector = if (agentState.isOverlayRunning) Icons.Rounded.Close else Icons.Rounded.TouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (agentState.isOverlayRunning) "إخفاء القائمة العائمة" else "تشغيل القائمة العائمة",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    SoapButton(
                        onClick = onEmergencyStop,
                        style = SoapButtonStyle.DANGER,
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("emergency_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "إيقاف طارئ",
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "إيقاف",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Inline Approval Banner (visible inside app when awaiting user confirmation)
        item {
            AnimatedVisibility(
                visible = agentState.pendingApproval != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val approval = agentState.pendingApproval
                if (approval != null) {
                    SoapCard(
                        topColor = SoapWarningSoft,
                        bottomColor = Color(0xFFFEF3C7),
                        borderColor = SoapWarningBorder,
                        cornerRadius = 24.dp,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = SoapWarning,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = approval.titleAr,
                                style = MaterialTheme.typography.titleMedium,
                                color = SoapWarningInk
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = approval.detailAr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoapWarningInk
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SoapButton(
                                onClick = onApprove,
                                style = SoapButtonStyle.SUCCESS,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_allow_button")
                            ) {
                                Text("سماح", style = MaterialTheme.typography.labelLarge)
                            }
                            SoapButton(
                                onClick = onDeny,
                                style = SoapButtonStyle.DANGER,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_deny_button")
                            ) {
                                Text("رفض", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Readiness Mini-Dashboard (2 clickable soap cards)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SoapCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("readiness_api_card"),
                    cornerRadius = 22.dp,
                    elevation = 10.dp,
                    contentPadding = PaddingValues(14.dp),
                    onClick = onOpenApi
                ) {
                    val hasKey = activeConfig.apiKey.isNotBlank()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "مزوّد API",
                            style = MaterialTheme.typography.labelMedium,
                            color = SoapInkMuted
                        )
                        Icon(
                            imageVector = if (hasKey) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (hasKey) SoapSuccess else SoapWarning,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeConfig.preset.titleAr,
                        style = MaterialTheme.typography.titleMedium,
                        color = SoapInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasKey) "المفتاح محفوظ" else "اضغط لإدخال المفتاح",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasKey) SoapSuccessInk else SoapWarningInk
                    )
                }

                SoapCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("readiness_permissions_card"),
                    cornerRadius = 22.dp,
                    elevation = 10.dp,
                    contentPadding = PaddingValues(14.dp),
                    onClick = onOpenPermissions
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "الصلاحيات",
                            style = MaterialTheme.typography.labelMedium,
                            color = SoapInkMuted
                        )
                        Icon(
                            imageVector = if (permissions.allCoreReady) Icons.Rounded.CheckCircle else Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = if (permissions.allCoreReady) SoapSuccess else SoapWarning,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${permissions.grantedCount} من 4 مفعّلة",
                        style = MaterialTheme.typography.titleMedium,
                        color = SoapInk
                    )
                    Text(
                        text = if (permissions.allCoreReady) "الخدمة جاهزة" else "تحتاج تفعيل",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (permissions.allCoreReady) SoapSuccessInk else SoapWarningInk
                    )
                }
            }
        }

        // Quick Text Command Runner
        item {
            SoapCard(cornerRadius = 24.dp) {
                Text(
                    text = "أمر نصي سريع للوكيل",
                    style = MaterialTheme.typography.titleMedium,
                    color = SoapInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "اختبر قراءة الشاشة وتنفيذ الأوامر مباشرة أو استخدم زر «تحدث» في القائمة العائمة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoapInkMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_goal_input"),
                    placeholder = {
                        Text(
                            text = "مثال: افتح البحث واكتب طقس الرياض",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoapInkMuted
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SoapPrimary,
                        unfocusedBorderColor = SoapBorder,
                        focusedContainerColor = SoapPureWhite,
                        unfocusedContainerColor = Color(0xFFF9FBFF)
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                SoapButton(
                    onClick = {
                        if (goalText.isNotBlank()) {
                            onRunGoal(goalText)
                        }
                    },
                    enabled = goalText.isNotBlank(),
                    style = SoapButtonStyle.PRIMARY,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("run_goal_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "تنفيذ المهمة الآن",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Execution History Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "سجل الخطوات (${agentState.stepCount}/${agentState.maxSteps})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SoapInk
                )
                if (agentState.logs.isNotEmpty()) {
                    IconButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("clear_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "مسح السجل",
                            tint = SoapInkMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (agentState.logs.isEmpty()) {
            item {
                SoapCard(
                    cornerRadius = 22.dp,
                    elevation = 8.dp,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SoapPrimarySoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = SoapPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "لا توجد خطوات منفّذة بعد",
                                style = MaterialTheme.typography.titleMedium,
                                color = SoapInk
                            )
                            Text(
                                text = "عند تشغيل الوكيل ستظهر كل خطوة وسببها العربي هنا لحظة بلحظة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoapInkMuted
                            )
                        }
                    }
                }
            }
        } else {
            items(agentState.logs, key = { it.id }) { entry ->
                LogEntryCard(entry = entry)
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun LogEntryCard(entry: AgentLogEntry) {
    val (bg, border, dot) = when (entry.severity) {
        LogSeverity.EXECUTED -> Triple(SoapPureWhite, SoapBorder, SoapPrimary)
        LogSeverity.DONE -> Triple(SoapSuccessSoft, SoapSuccessBorder, SoapSuccess)
        LogSeverity.DENIED -> Triple(SoapWarningSoft, SoapWarningBorder, SoapWarning)
        LogSeverity.BLOCKED, LogSeverity.ERROR -> Triple(SoapDangerSoft, SoapDangerBorder, SoapDanger)
        LogSeverity.INFO -> Triple(SoapPearlBlue, SoapBorder, SoapInkMuted)
    }

    SoapCard(
        topColor = bg,
        bottomColor = SoapPureWhite,
        borderColor = border,
        cornerRadius = 18.dp,
        elevation = 6.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Text(
                text = entry.titleAr,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = SoapInk,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = entry.timeFormatted,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = SoapInkMuted
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = entry.reasonAr,
            style = MaterialTheme.typography.bodySmall,
            color = SoapInkSecondary
        )
    }
}

private fun statusColors(status: AgentStatus): Pair<Color, Color> = when (status) {
    AgentStatus.COMPLETED -> SoapSuccessSoft to SoapSuccessInk
    AgentStatus.ERROR, AgentStatus.PAUSED_PROTECTED, AgentStatus.STOPPED ->
        SoapDangerSoft to SoapDangerInk
    AgentStatus.AWAITING_APPROVAL -> SoapWarningSoft to SoapWarningInk
    AgentStatus.LISTENING, AgentStatus.THINKING, AgentStatus.EXECUTING ->
        SoapPrimarySoft to SoapPrimaryDeep
    AgentStatus.IDLE -> SoapPearlBlue to SoapInkSecondary
}
