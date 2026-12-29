package com.example.cybermind.multitouch

import android.content.Context
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.cybermind.accessibility.AccessibilityBridge
import com.example.cybermind.monitoring.PerformanceMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * NEXUS AI 6-Finger & 7-Finger Multi-Touch Controller.
 * Persists custom gaming layout coordinates & sensitivity, tests real device max strokes,
 * and dispatches coordinated gestures safely via AccessibilityService + GestureDescription.
 */
class SixFingerController(
    private val context: Context,
    private val performanceMonitor: PerformanceMonitor,
) {
    private val prefs = context.getSharedPreferences("nexus_multitouch_layout", Context.MODE_PRIVATE)

    val pointManager = TouchPointManager()
    val scheduler = MultiTouchScheduler()
    val composer = GestureComposer()
    val timingEngine = TouchTimingEngine()
    val verificationEngine = GestureVerificationEngine()

    val slots: StateFlow<List<TouchSlotState>> = pointManager.slots
    val isAnyActive: StateFlow<Boolean> = pointManager.isAnyActive

    private val _sensitivity = MutableStateFlow(prefs.getFloat("sensitivity", 1.0f).coerceIn(0.5f, 2.0f))
    val sensitivity: StateFlow<Float> = _sensitivity.asStateFlow()

    private val _activePreset = MutableStateFlow(loadSavedPreset())
    val activePreset: StateFlow<TouchLayoutPreset> = _activePreset.asStateFlow()

    private val _pointerCountTarget = MutableStateFlow(prefs.getInt("pointer_count", 7).coerceIn(6, 7))
    val pointerCountTarget: StateFlow<Int> = _pointerCountTarget.asStateFlow()

    init {
        val caps = scheduler.queryCapabilities()
        performanceMonitor.updateGestureCapabilities(caps.maxStrokeCount, caps.maxGestureDurationMs)
        restoreCustomSlotPositions()
    }

    private fun loadSavedPreset(): TouchLayoutPreset {
        val name = prefs.getString("preset", TouchLayoutPreset.SEVEN_FINGER_PRO.name)
        return runCatching { TouchLayoutPreset.valueOf(name.orEmpty()) }
            .getOrDefault(TouchLayoutPreset.SEVEN_FINGER_PRO)
    }

    private fun restoreCustomSlotPositions() {
        pointManager.applyPreset(_activePreset.value)
        for (i in 0..6) {
            if (prefs.contains("slot_${i}_x")) {
                val x = prefs.getFloat("slot_${i}_x", 0.5f)
                val y = prefs.getFloat("slot_${i}_y", 0.5f)
                pointManager.updateSlotCoordinates(i, x, y)
            }
        }
    }

    fun applyPreset(preset: TouchLayoutPreset) {
        _activePreset.value = preset
        pointManager.applyPreset(preset)
        val ed = prefs.edit().putString("preset", preset.name)
        for (i in 0..6) {
            ed.remove("slot_${i}_x").remove("slot_${i}_y")
        }
        ed.apply()
    }

    fun setPointerCountTarget(count: Int) {
        val safe = count.coerceIn(6, 7)
        _pointerCountTarget.value = safe
        prefs.edit().putInt("pointer_count", safe).apply()
    }

    fun setSensitivity(value: Float) {
        val clamped = value.coerceIn(0.5f, 2.0f)
        _sensitivity.value = clamped
        prefs.edit().putFloat("sensitivity", clamped).apply()
    }

    fun moveSlot(index: Int, x: Float, y: Float) {
        pointManager.updateSlotCoordinates(index, x, y)
        prefs.edit()
            .putFloat("slot_${index}_x", x.coerceIn(0.05f, 0.95f))
            .putFloat("slot_${index}_y", y.coerceIn(0.08f, 0.92f))
            .apply()
    }

    private fun screenDimensionsPx(): Pair<Float, Float> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.getRealMetrics(dm)
        val w = dm.widthPixels.takeIf { it > 0 } ?: 1080
        val h = dm.heightPixels.takeIf { it > 0 } ?: 2400
        return w.toFloat() to h.toFloat()
    }

    suspend fun tapNormalized(x: Float, y: Float, slotIndex: Int = 0, label: String = "نقر"): Pair<Boolean, String> {
        val (w, h) = screenDimensionsPx()
        val tapMs = (60f / _sensitivity.value).toLong().coerceIn(30L, 140L)
        pointManager.activateSlot(slotIndex, x, y, label)
        timingEngine.startTimer()
        val gesture = composer.composeTap(x * w, y * h, tapMs)
        val (dispatched, completed) = AccessibilityBridge.dispatchGestureAsync(gesture)
        val elapsed = timingEngine.stopTimer()
        performanceMonitor.recordTouchLatency(elapsed)
        delay(180L)
        pointManager.deactivateAll()
        val note = verificationEngine.verifyDispatch(dispatched, completed, dispatched && !completed)
        return (dispatched && completed) to "$note (${elapsed}ms)"
    }

    suspend fun swipeNormalized(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = 240L,
        label: String = "تمرير",
    ): Pair<Boolean, String> {
        val (w, h) = screenDimensionsPx()
        val adjustedMs = (durationMs / _sensitivity.value).toLong().coerceIn(90L, 900L)
        pointManager.activateSlot(0, startX, startY, label)
        timingEngine.startTimer()
        val gesture = composer.composeSwipe(startX * w, startY * h, endX * w, endY * h, adjustedMs)
        val (dispatched, completed) = AccessibilityBridge.dispatchGestureAsync(gesture)
        pointManager.activateSlot(0, endX, endY, label)
        val elapsed = timingEngine.stopTimer()
        performanceMonitor.recordTouchLatency(elapsed)
        delay(160L)
        pointManager.deactivateAll()
        val note = verificationEngine.verifyDispatch(dispatched, completed, dispatched && !completed)
        return (dispatched && completed) to "$note (${elapsed}ms)"
    }

    suspend fun pinchNormalized(
        centerX: Float = 0.5f,
        centerY: Float = 0.5f,
        zoomIn: Boolean = true,
    ): Pair<Boolean, String> {
        val (w, h) = screenDimensionsPx()
        val startSpread = if (zoomIn) w * 0.08f else w * 0.28f
        val endSpread = if (zoomIn) w * 0.28f else w * 0.08f
        pointManager.activateSlot(0, centerX - 0.14f, centerY, "P1")
        pointManager.activateSlot(1, centerX + 0.14f, centerY, "P2")
        timingEngine.startTimer()
        val gesture = composer.composePinch(centerX * w, centerY * h, startSpread, endSpread)
        val (dispatched, completed) = AccessibilityBridge.dispatchGestureAsync(gesture)
        val elapsed = timingEngine.stopTimer()
        performanceMonitor.recordTouchLatency(elapsed)
        delay(180L)
        pointManager.deactivateAll()
        return (dispatched && completed) to verificationEngine.verifyDispatch(dispatched, completed, false)
    }

    suspend fun triggerGamingRole(role: GamingControlRole): Pair<Boolean, String> {
        val slot = pointManager.slots.value.firstOrNull { it.role == role } ?: return false to "غير موجود"
        return if (role == GamingControlRole.WALK || role == GamingControlRole.CAMERA) {
            val deltaX = if (role == GamingControlRole.CAMERA) 0.14f * _sensitivity.value else 0f
            val deltaY = if (role == GamingControlRole.WALK) -0.14f * _sensitivity.value else 0f
            swipeNormalized(slot.x, slot.y, slot.x + deltaX, slot.y + deltaY, 220L, role.labelAr)
        } else {
            tapNormalized(slot.x, slot.y, slot.index, role.labelAr)
        }
    }

    /**
     * Tests real device simultaneous stroke capability (6 or 7 points) and runs wave visualization.
     */
    suspend fun executeSixPointWave(
        centerX: Float = 0.5f,
        centerY: Float = 0.5f,
        count: Int = _pointerCountTarget.value,
        executeOnSystem: Boolean = true,
    ): Pair<Boolean, String> {
        val safeCount = count.coerceIn(1, 7)
        val (w, h) = screenDimensionsPx()
        val caps = scheduler.queryCapabilities()
        performanceMonitor.updateGestureCapabilities(caps.maxStrokeCount, caps.maxGestureDurationMs)
        pointManager.activateWave(centerX, centerY, radius = 0.21f, count = safeCount)

        val currentPointsPx = pointManager.slots.value.take(safeCount).map { it.x * w to it.y * h }
        if (!executeOnSystem || AccessibilityBridge.serviceInstance == null) {
            delay(1300L)
            pointManager.deactivateAll()
            return true to "معاينة مرئية لـ $safeCount نقاط • الحد الفعلي الذي يعلنه الجهاز: ${caps.maxStrokeCount} مسار متزامن"
        }

        val batches = scheduler.scheduleBatches(currentPointsPx)
        timingEngine.startTimer()
        var allOk = true
        for (batch in batches) {
            val gesture = composer.composeMultiPointSimultaneous(batch, caps.maxStrokeCount)
            val (dispatched, completed) = AccessibilityBridge.dispatchGestureAsync(gesture)
            if (!dispatched || !completed) allOk = false
            delay(85L)
        }
        val elapsed = timingEngine.stopTimer()
        performanceMonitor.recordTouchLatency(elapsed)
        delay(500L)
        pointManager.deactivateAll()
        val modeDesc = if (caps.maxStrokeCount >= safeCount) {
            "تزامن حقيقي موثّق ($safeCount نقاط)"
        } else {
            "جدولة منسّقة ($safeCount نقاط على دفعات من ${caps.maxStrokeCount})"
        }
        return allOk to "$modeDesc (${elapsed}ms)"
    }

    fun cancelAndHide() {
        pointManager.deactivateAll()
    }
}
