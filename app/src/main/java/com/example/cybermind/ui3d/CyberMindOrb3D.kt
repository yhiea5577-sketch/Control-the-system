package com.example.cybermind.ui3d

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cybermind.core.AgentState
import com.example.cybermind.core.OperatingMode
import com.example.cybermind.multitouch.TouchSlotState
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PointerColors
import com.example.ui.theme.SilentAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VerifiedEmerald
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive 3D Floating Orb + Expandable 7-action Radial Menu + Six-Pointer Miniature Arrow Layer.
 * Drag anywhere smoothly; tap the orb to expand/collapse the compact radial menu.
 */
@Composable
fun InteractiveOrbStage(
    agentState: AgentState,
    operatingMode: OperatingMode,
    touchSlots: List<TouchSlotState>,
    onStartTask: () -> Unit,
    onEnterTask: () -> Unit,
    onSwitchMode: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEmergencyStop: () -> Unit,
    onViewProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val accent = when {
        agentState == AgentState.ERROR || agentState == AgentState.STOPPED -> EmergencyCrimson
        operatingMode == OperatingMode.OFFLINE_SILENT -> SilentAmber
        agentState == AgentState.THINKING -> NeuralViolet
        agentState == AgentState.COMPLETED -> VerifiedEmerald
        else -> CyberCyan
    }

    val radialItems = remember(operatingMode) {
        listOf(
            RadialAction("بدء", Icons.Rounded.PlayArrow, VerifiedEmerald, "radial_start", onStartTask),
            RadialAction("مهمة", Icons.Rounded.Edit, CyberCyan, "radial_enter", onEnterTask),
            RadialAction(
                if (operatingMode == OperatingMode.ONLINE_AUTONOMOUS) "صامت" else "متصل",
                Icons.Rounded.SwapHoriz,
                SilentAmber,
                "radial_switch_mode",
                onSwitchMode
            ),
            RadialAction("إيقاف مؤقت", Icons.Rounded.Pause, NeuralViolet, "radial_pause", onPause),
            RadialAction("استئناف", Icons.Rounded.PlayArrow, CyberCyan, "radial_resume", onResume),
            RadialAction("طارئ", Icons.Rounded.Stop, EmergencyCrimson, "radial_emergency", onEmergencyStop),
            RadialAction("التقدم", Icons.Rounded.ShowChart, VerifiedEmerald, "radial_progress", onViewProgress),
        )
    }

    val density = LocalDensity.current
    val radiusPx = with(density) { 94.dp.toPx() }

    Box(
        modifier = modifier
            .height(260.dp)
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.14f), ObsidianVoid),
                    radius = 520f
                )
            )
            .border(1.dp, accent.copy(alpha = 0.25f), MaterialTheme.shapes.large),
        contentAlignment = Alignment.Center
    ) {
        // Subtle technical reticle grid background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = size.width / 8f
            val gridColor = Color.White.copy(alpha = 0.035f)
            for (i in 1..7) {
                drawLine(gridColor, Offset(i * step, 0f), Offset(i * step, size.height), strokeWidth = 1f)
            }
            val rowStep = size.height / 5f
            for (j in 1..4) {
                drawLine(gridColor, Offset(0f, j * rowStep), Offset(size.width, j * rowStep), strokeWidth = 1f)
            }
        }

        // Six miniature desktop-style directional cursor arrows (hidden when idle)
        SixPointerPreviewCanvas(
            slots = touchSlots,
            modifier = Modifier.fillMaxSize()
        )

        // Draggable 3D orb + radial menu cluster
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(-160f, 160f)
                        offsetY = (offsetY + dragAmount.y).coerceIn(-75f, 75f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            radialItems.forEachIndexed { idx, item ->
                val angleRad = (Math.PI * 2.0 * idx / radialItems.size) - (Math.PI / 2.0)
                val tx = (cos(angleRad) * radiusPx).roundToInt()
                val ty = (sin(angleRad) * radiusPx).roundToInt()

                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.65f)),
                    exit = fadeOut(tween(120)) + scaleOut(tween(120)),
                    modifier = Modifier.offset { IntOffset(tx, ty) }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            onClick = {
                                item.onClick()
                                if (item.tag != "radial_switch_mode") expanded = false
                            },
                            shape = CircleShape,
                            color = ObsidianCard.copy(alpha = 0.96f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, item.color.copy(alpha = 0.7f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag(item.tag)
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = item.color,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = TextPrimary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            // Center 3D Glass Orb
            CyberMindOrb3D(
                accent = accent,
                isActive = agentState != AgentState.IDLE && agentState != AgentState.COMPLETED,
                expanded = expanded,
                onClick = { expanded = !expanded },
                modifier = Modifier
                    .testTag("floating_orb_3d")
                    .semantics { contentDescription = "كرة CyberMind ثلاثية الأبعاد — اضغط لفتح القائمة الشعاعية أو اسحب للتحريك" }
            )
        }

        // Subtle helper hint anchored at bottom
        Text(
            text = if (expanded) "اسحب أو اختر أحد أوامر التحكم السريع" else "اسحب الكرة للتحريك • اضغط لفتح القائمة الشعاعية",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.62f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
        )
    }
}

private data class RadialAction(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val tag: String,
    val onClick: () -> Unit,
)

@Composable
fun CyberMindOrb3D(
    accent: Color,
    isActive: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_motion")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 3400 else 9500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 1100 else 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .size(92.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val r = size.minDimension * 0.36f

            // Outer ambient caustic glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.42f), Color.Transparent),
                    center = c,
                    radius = r * 1.48f * pulse
                ),
                radius = r * 1.48f * pulse,
                center = c
            )

            // Rotating titanium-cyan orbital arcs
            rotate(degrees = orbitAngle, pivot = c) {
                drawOval(
                    color = accent.copy(alpha = 0.6f),
                    topLeft = Offset(c.x - r * 1.18f, c.y - r * 0.5f),
                    size = Size(r * 2.36f, r * 1.0f),
                    style = Stroke(width = 2.2f)
                )
            }
            rotate(degrees = -orbitAngle * 0.65f + 58f, pivot = c) {
                drawOval(
                    color = NeuralViolet.copy(alpha = 0.45f),
                    topLeft = Offset(c.x - r * 1.14f, c.y - r * 0.42f),
                    size = Size(r * 2.28f, r * 0.84f),
                    style = Stroke(width = 1.6f)
                )
            }

            // Glass obsidian sphere body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF284161),
                        Color(0xFF0C1625),
                        Color(0xFF040810),
                    ),
                    center = Offset(c.x - r * 0.28f, c.y - r * 0.32f),
                    radius = r * 1.25f
                ),
                radius = r,
                center = c
            )

            // Metallic rim highlight
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(accent, Color.White.copy(alpha = 0.35f), accent.copy(alpha = 0.25f)),
                    start = Offset(c.x - r, c.y - r),
                    end = Offset(c.x + r, c.y + r)
                ),
                radius = r,
                center = c,
                style = Stroke(width = 2.8f)
            )

            // Upper glass specular reflection
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(c.x - r * 0.28f, c.y - r * 0.32f),
                    radius = r * 0.46f
                ),
                radius = r * 0.46f,
                center = Offset(c.x - r * 0.24f, c.y - r * 0.28f)
            )

            // Inner glowing nucleus
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, accent, accent.copy(alpha = 0f)),
                    center = c,
                    radius = r * 0.42f * pulse
                ),
                radius = r * 0.42f * pulse,
                center = c
            )
        }

        if (expanded) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "إغلاق القائمة",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Text(
                text = "CM",
                color = Color.White.copy(alpha = 0.9f),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun SixPointerPreviewCanvas(
    slots: List<TouchSlotState>,
    modifier: Modifier = Modifier,
) {
    val anyActive = slots.any { it.active }
    if (!anyActive) return

    Canvas(modifier = modifier) {
        slots.filter { it.active }.forEach { slot ->
            val x = slot.x * size.width
            val y = slot.y * size.height
            val color = PointerColors[slot.index % PointerColors.size]
            val arrow = 24f

            // Subtle halo glow
            drawCircle(
                color = color.copy(alpha = 0.26f),
                radius = 18f,
                center = Offset(x, y)
            )
            // Miniature desktop cursor arrow
            val path = Path().apply {
                moveTo(x, y)
                lineTo(x + arrow * 0.28f, y + arrow)
                lineTo(x + arrow * 0.56f, y + arrow * 0.68f)
                lineTo(x + arrow * 0.94f, y + arrow * 0.62f)
                close()
            }
            drawPath(path = path, color = color)
            drawPath(path = path, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = 1.6f))
        }
    }
}
