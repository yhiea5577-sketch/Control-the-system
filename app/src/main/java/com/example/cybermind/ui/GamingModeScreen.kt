package com.example.cybermind.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cybermind.monitoring.PerformanceMetrics
import com.example.cybermind.multitouch.GamingControlRole
import com.example.cybermind.multitouch.TouchLayoutPreset
import com.example.cybermind.multitouch.TouchSlotState
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PointerColors
import com.example.ui.theme.SilentAmber
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedEmerald
import kotlin.math.roundToInt

/**
 * NEXUS AI Gaming Mode & 6/7-Finger Multi-Touch Layout Editor.
 * Respects Android AccessibilityService policies & game terms (configurable touch overlay only).
 */
@Composable
fun GamingModeScreen(
    slots: List<TouchSlotState>,
    activePreset: TouchLayoutPreset,
    pointerTargetCount: Int,
    sensitivity: Float,
    metrics: PerformanceMetrics,
    verificationNote: String?,
    onSelectPreset: (TouchLayoutPreset) -> Unit,
    onSelectPointerTarget: (Int) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onMoveSlot: (Int, Float, Float) -> Unit,
    onTriggerRole: (GamingControlRole) -> Unit,
    onVerifyMaxTouches: () -> Unit,
    onEmergencyStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleSlots = slots.take(pointerTargetCount)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.45f))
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = VerifiedEmerald)
                            Text(
                                text = "وضع الألعاب • تحكم 6/7 أصابع",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        StatusPill(
                            text = "${metrics.maxGestureStrokes} مسار فعلي",
                            color = if (metrics.maxGestureStrokes >= 7) VerifiedEmerald else CyberCyan
                        )
                    }
                    Text(
                        text = "يدعم تخطيطات اللمس القابلة للتخصيص (مشي، جري، قفز، انحناء، تصويب، كاميرا، تفاعل) على PUBG Mobile والألعاب الأخرى فقط ضمن ما يسمح به نظام أندرويد وشروط اللعبة، دون روت أو تعديل ملفات.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = pointerTargetCount == 6,
                            onClick = { onSelectPointerTarget(6) },
                            label = { Text("6 أصابع") },
                            modifier = Modifier.testTag("gaming_6_finger_chip")
                        )
                        FilterChip(
                            selected = pointerTargetCount == 7,
                            onClick = { onSelectPointerTarget(7) },
                            label = { Text("7 أصابع") },
                            modifier = Modifier.testTag("gaming_7_finger_chip")
                        )
                    }
                }
            }
        }

        // Preset selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TouchLayoutPreset.entries) { preset ->
                    FilterChip(
                        selected = activePreset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.titleAr) }
                    )
                }
            }
        }

        // Interactive draggable 7-pointer landscape canvas
        item {
            Text(
                text = "اسحب أي نقطة لضبط موقعها على الشاشة (تُحفظ تلقائياً)",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0A1424), ObsidianVoid)
                        )
                    )
                    .border(1.dp, CyberCyan.copy(alpha = 0.35f), MaterialTheme.shapes.large)
            ) {
                val density = LocalDensity.current
                val widthPx = with(density) { maxWidth.toPx() }
                val heightPx = with(density) { maxHeight.toPx() }
                val padPx = with(density) { 24.dp.toPx() }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val grid = Color.White.copy(alpha = 0.05f)
                    for (i in 1..5) {
                        drawLine(grid, Offset(size.width * i / 6f, 0f), Offset(size.width * i / 6f, size.height))
                    }
                    for (j in 1..3) {
                        drawLine(grid, Offset(0f, size.height * j / 4f), Offset(size.width, size.height * j / 4f))
                    }
                }

                visibleSlots.forEach { slot ->
                    val color = PointerColors[slot.index % PointerColors.size]
                    var dragX by remember(slot.index, slot.x) { mutableFloatStateOf(slot.x * widthPx) }
                    var dragY by remember(slot.index, slot.y) { mutableFloatStateOf(slot.y * heightPx) }

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (dragX - padPx).roundToInt(),
                                    (dragY - padPx).roundToInt()
                                )
                            }
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = if (slot.active) 0.55f else 0.22f))
                            .border(1.5.dp, color, CircleShape)
                            .pointerInput(slot.index, widthPx, heightPx) {
                                detectDragGestures(
                                    onDragEnd = {
                                        onMoveSlot(slot.index, dragX / widthPx, dragY / heightPx)
                                    }
                                ) { change, dragAmount ->
                                    change.consume()
                                    dragX = (dragX + dragAmount.x).coerceIn(padPx, widthPx - padPx)
                                    dragY = (dragY + dragAmount.y).coerceIn(padPx, heightPx - padPx)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "P${slot.index + 1}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = slot.role.labelAr.substringBefore(" "),
                                fontSize = 8.sp,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Sensitivity & actions
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("حساسية الاستجابة اللمسية", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            text = "${"%.2f".format(sensitivity)}x",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = CyberCyan
                        )
                    }
                    Slider(
                        value = sensitivity,
                        onValueChange = onSensitivityChange,
                        valueRange = 0.5f..2.0f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onVerifyMaxTouches,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("verify_7_touch_button")
                        ) {
                            Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("فحص $pointerTargetCount نقاط")
                        }
                        OutlinedButton(
                            onClick = { onSelectPreset(activePreset) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "إعادة تعيين")
                        }
                        Button(
                            onClick = onEmergencyStop,
                            colors = ButtonDefaults.buttonColors(containerColor = EmergencyCrimson),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("gaming_emergency_stop")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "إيقاف طارئ")
                        }
                    }

                    if (!verificationNote.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(16.dp))
                            Text(verificationNote, style = MaterialTheme.typography.bodySmall, color = VerifiedEmerald)
                        }
                    }
                }
            }
        }

        // Individual role triggers (Walk, Run, Jump, Crouch, Aim, Camera, Action)
        item {
            Text(
                text = "اختبار أزرار التحكم المنفصلة",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GamingControlRole.entries.take(pointerTargetCount)) { role ->
                    Surface(
                        onClick = { onTriggerRole(role) },
                        shape = MaterialTheme.shapes.medium,
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.55f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${role.labelAr} (${role.labelEn})", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = SilentAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, SilentAmber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "تقرير الجهاز الفعلي: يدعم نظامك حالياً حتى ${metrics.maxGestureStrokes} مسار لمس متزامن بمدة قصوى ${metrics.maxGestureDurationMs / 1000} ثانية لكل إيماءة. عند طلب عدد أكبر تُستخدم جدولة منسّقة فائقة السرعة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilentAmber,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
