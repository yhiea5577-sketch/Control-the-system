package com.example.cybermind.multitouch

import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.cos
import kotlin.math.sin

enum class GamingControlRole(val labelAr: String, val labelEn: String) {
    WALK("مشي / حركة", "Walk"),
    RUN("جري", "Run"),
    JUMP("قفز", "Jump"),
    CROUCH("انحناء", "Crouch"),
    AIM("تصويب", "Aim"),
    CAMERA("كاميرا", "Camera"),
    ACTION("تفاعل / إطلاق", "Action"),
}

enum class TouchLayoutPreset(val titleAr: String, val pointerCount: Int) {
    SEVEN_FINGER_PRO("احترافي 7 أصابع", 7),
    SIX_FINGER_CLAW("مخلب 6 أصابع", 6),
    TACTICAL_STANDARD("تكتيكي قياسي", 5),
}

data class TouchSlotState(
    val index: Int, // 0..6 (up to 7 independent pointers!)
    val active: Boolean = false,
    val x: Float = 0.5f, // normalized 0..1
    val y: Float = 0.5f, // normalized 0..1
    val label: String = "",
    val role: GamingControlRole = GamingControlRole.entries[index.coerceIn(0, 6)],
    val lastUpdatedMs: Long = 0L,
)

data class GestureCapabilities(
    val maxStrokeCount: Int,
    val maxGestureDurationMs: Long,
    val supportsTrueSixPoint: Boolean,
    val supportsTrueSevenPoint: Boolean,
)

/**
 * Tracks up to 7 independent virtual autonomous/gaming touch cursor slots.
 */
class TouchPointManager {
    private val _slots = MutableStateFlow(defaultPresetSlots(TouchLayoutPreset.SEVEN_FINGER_PRO))
    val slots: StateFlow<List<TouchSlotState>> = _slots.asStateFlow()

    private val _isAnyActive = MutableStateFlow(false)
    val isAnyActive: StateFlow<Boolean> = _isAnyActive.asStateFlow()

    fun applyPreset(preset: TouchLayoutPreset) {
        _slots.value = defaultPresetSlots(preset)
    }

    fun updateSlotCoordinates(index: Int, x: Float, y: Float) {
        val safeIdx = index.coerceIn(0, 6)
        _slots.update { list ->
            list.map {
                if (it.index == safeIdx) it.copy(
                    x = x.coerceIn(0.05f, 0.95f),
                    y = y.coerceIn(0.08f, 0.92f),
                    lastUpdatedMs = SystemClock.elapsedRealtime()
                ) else it
            }
        }
    }

    fun activateSlot(index: Int, x: Float, y: Float, label: String = "") {
        val safeIdx = index.coerceIn(0, 6)
        val now = SystemClock.elapsedRealtime()
        _slots.update { list ->
            list.map {
                if (it.index == safeIdx) it.copy(
                    active = true,
                    x = x.coerceIn(0.03f, 0.97f),
                    y = y.coerceIn(0.03f, 0.97f),
                    label = label.ifBlank { it.role.labelAr },
                    lastUpdatedMs = now
                ) else it
            }
        }
        _isAnyActive.value = true
    }

    fun activateWave(centerX: Float, centerY: Float, radius: Float = 0.22f, count: Int = 7) {
        val now = SystemClock.elapsedRealtime()
        val safeCount = count.coerceIn(1, 7)
        _slots.update { list ->
            list.mapIndexed { idx, slot ->
                if (idx < safeCount) {
                    val angle = (2.0 * Math.PI * idx) / safeCount - (Math.PI / 2.0)
                    val px = (centerX + radius * cos(angle).toFloat()).coerceIn(0.08f, 0.92f)
                    val py = (centerY + radius * sin(angle).toFloat()).coerceIn(0.12f, 0.88f)
                    slot.copy(active = true, x = px, y = py, label = "P${idx + 1}", lastUpdatedMs = now)
                } else {
                    slot.copy(active = false, lastUpdatedMs = now)
                }
            }
        }
        _isAnyActive.value = true
    }

    fun deactivateAll() {
        _slots.update { list -> list.map { it.copy(active = false) } }
        _isAnyActive.value = false
    }

    companion object {
        fun defaultPresetSlots(preset: TouchLayoutPreset): List<TouchSlotState> = when (preset) {
            TouchLayoutPreset.SEVEN_FINGER_PRO -> listOf(
                TouchSlotState(0, false, 0.16f, 0.72f, "مشي", GamingControlRole.WALK),
                TouchSlotState(1, false, 0.16f, 0.44f, "جري", GamingControlRole.RUN),
                TouchSlotState(2, false, 0.85f, 0.74f, "قفز", GamingControlRole.JUMP),
                TouchSlotState(3, false, 0.76f, 0.82f, "انحناء", GamingControlRole.CROUCH),
                TouchSlotState(4, false, 0.84f, 0.22f, "تصويب", GamingControlRole.AIM),
                TouchSlotState(5, false, 0.62f, 0.50f, "كاميرا", GamingControlRole.CAMERA),
                TouchSlotState(6, false, 0.16f, 0.20f, "تفاعل", GamingControlRole.ACTION),
            )
            TouchLayoutPreset.SIX_FINGER_CLAW -> listOf(
                TouchSlotState(0, false, 0.18f, 0.74f, "مشي", GamingControlRole.WALK),
                TouchSlotState(1, false, 0.18f, 0.42f, "جري", GamingControlRole.RUN),
                TouchSlotState(2, false, 0.84f, 0.70f, "قفز", GamingControlRole.JUMP),
                TouchSlotState(3, false, 0.72f, 0.80f, "انحناء", GamingControlRole.CROUCH),
                TouchSlotState(4, false, 0.82f, 0.24f, "تصويب", GamingControlRole.AIM),
                TouchSlotState(5, false, 0.60f, 0.48f, "كاميرا", GamingControlRole.CAMERA),
                TouchSlotState(6, false, 0.50f, 0.15f, "تفاعل", GamingControlRole.ACTION),
            )
            TouchLayoutPreset.TACTICAL_STANDARD -> listOf(
                TouchSlotState(0, false, 0.20f, 0.72f, "مشي", GamingControlRole.WALK),
                TouchSlotState(1, false, 0.20f, 0.46f, "جري", GamingControlRole.RUN),
                TouchSlotState(2, false, 0.82f, 0.66f, "قفز", GamingControlRole.JUMP),
                TouchSlotState(3, false, 0.70f, 0.78f, "انحناء", GamingControlRole.CROUCH),
                TouchSlotState(4, false, 0.80f, 0.34f, "تصويب", GamingControlRole.AIM),
                TouchSlotState(5, false, 0.58f, 0.50f, "كاميرا", GamingControlRole.CAMERA),
                TouchSlotState(6, false, 0.86f, 0.20f, "تفاعل", GamingControlRole.ACTION),
            )
        }
    }
}

class TouchTimingEngine {
    private var lastStartMs = 0L
    private var _lastLatencyMs = 0L
    val lastLatencyMs: Long get() = _lastLatencyMs

    fun startTimer() {
        lastStartMs = SystemClock.elapsedRealtime()
    }

    fun stopTimer(): Long {
        val elapsed = (SystemClock.elapsedRealtime() - lastStartMs).coerceAtLeast(1L)
        _lastLatencyMs = elapsed
        return elapsed
    }
}

class GestureComposer {
    fun composeTap(xPx: Float, yPx: Float, durationMs: Long = 55L): GestureDescription {
        val path = Path().apply { moveTo(xPx, yPx) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(25L, 400L))
        return GestureDescription.Builder().addStroke(stroke).build()
    }

    fun composeLongPress(xPx: Float, yPx: Float, durationMs: Long = 650L): GestureDescription {
        val path = Path().apply { moveTo(xPx, yPx) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(500L, 2500L))
        return GestureDescription.Builder().addStroke(stroke).build()
    }

    fun composeSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = 220L,
    ): GestureDescription {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(80L, 1200L))
        return GestureDescription.Builder().addStroke(stroke).build()
    }

    fun composePinch(
        centerX: Float,
        centerY: Float,
        spreadStartPx: Float,
        spreadEndPx: Float,
        durationMs: Long = 320L,
    ): GestureDescription {
        val p1 = Path().apply {
            moveTo(centerX - spreadStartPx, centerY)
            lineTo(centerX - spreadEndPx, centerY)
        }
        val p2 = Path().apply {
            moveTo(centerX + spreadStartPx, centerY)
            lineTo(centerX + spreadEndPx, centerY)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p1, 0L, durationMs))
            .addStroke(GestureDescription.StrokeDescription(p2, 0L, durationMs))
            .build()
    }

    fun composeMultiPointSimultaneous(
        points: List<Pair<Float, Float>>,
        maxStrokes: Int,
        durationMs: Long = 85L,
    ): GestureDescription {
        val builder = GestureDescription.Builder()
        points.take(maxStrokes.coerceAtLeast(1)).forEach { (px, py) ->
            val path = Path().apply { moveTo(px, py) }
            builder.addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
        }
        return builder.build()
    }
}

class MultiTouchScheduler {
    fun queryCapabilities(): GestureCapabilities {
        val maxStrokes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            GestureDescription.getMaxStrokeCount()
        } else 1
        val maxDuration = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            GestureDescription.getMaxGestureDuration()
        } else 60_000L
        return GestureCapabilities(
            maxStrokeCount = maxStrokes,
            maxGestureDurationMs = maxDuration,
            supportsTrueSixPoint = maxStrokes >= 6,
            supportsTrueSevenPoint = maxStrokes >= 7,
        )
    }

    fun scheduleBatches(points: List<Pair<Float, Float>>): List<List<Pair<Float, Float>>> {
        val maxBatch = queryCapabilities().maxStrokeCount.coerceIn(1, 7)
        return points.chunked(maxBatch)
    }
}

class GestureVerificationEngine {
    fun verifyDispatch(dispatched: Boolean, completed: Boolean, cancelled: Boolean): String = when {
        cancelled -> "تم إلغاء الإيماءة فوراً"
        dispatched && completed -> "تم التنفيذ والتحقق بنجاح"
        dispatched && !completed -> "أُرسلت الإيماءة ولكن قاطعها النظام"
        else -> "تعذّر إرسال الإيماءة — تحقق من صلاحية إمكانية الوصول"
    }
}
