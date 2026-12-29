package com.example.cybermind.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.cybermind.core.AgentState
import com.example.cybermind.core.CyberMindContainer
import com.example.cybermind.core.OperatingMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object OverlayStateBridge {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _orbSizeDp = MutableStateFlow(74)
    val orbSizeDp: StateFlow<Int> = _orbSizeDp.asStateFlow()

    private val _orbOpacity = MutableStateFlow(0.92f)
    val orbOpacity: StateFlow<Float> = _orbOpacity.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun updateAppearance(sizeDp: Int, opacity: Float) {
        _orbSizeDp.value = sizeDp.coerceIn(50, 112)
        _orbOpacity.value = opacity.coerceIn(0.30f, 1.0f)
    }
}

/**
 * Real system WindowManager floating 3D orb (draggable, transparent, resizable!) +
 * transparent click-through 7-pointer cursor arrow overlay.
 * Remembers last dragged position, size, and opacity.
 */
class FloatingOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var orbView: FloatingOrbOverlayView? = null
    private var pointerView: SixPointerOverlayView? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val prefs by lazy { getSharedPreferences("cybermind_overlay_prefs", Context.MODE_PRIVATE) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_EMERGENCY_STOP -> {
                CyberMindContainer.get(this).executionEngine.emergencyStop()
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        if (windowManager == null) {
            windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            OverlayStateBridge.updateAppearance(
                sizeDp = prefs.getInt("orb_size_dp", 74),
                opacity = prefs.getFloat("orb_opacity", 0.92f)
            )
            attachPointerLayer()
            attachOrbLayer()
            observeAgentState()
            OverlayStateBridge.setRunning(true)
        }
        return START_STICKY
    }

    private fun attachPointerLayer() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        pointerView = SixPointerOverlayView(this)
        runCatching { windowManager?.addView(pointerView, params) }
    }

    private fun attachOrbLayer() {
        val density = resources.displayMetrics.density
        val sizePx = (OverlayStateBridge.orbSizeDp.value * density).toInt()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val savedX = prefs.getInt("orb_x", (18 * density).toInt())
        val savedY = prefs.getInt("orb_y", (220 * density).toInt())

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }
        orbParams = params

        orbView = FloatingOrbOverlayView(
            context = this,
            onDrag = { dx, dy ->
                val p = orbParams ?: return@FloatingOrbOverlayView
                val curSize = (OverlayStateBridge.orbSizeDp.value * density).toInt()
                val maxW = (resources.displayMetrics.widthPixels - curSize).coerceAtLeast(0)
                val minY = (32 * density).toInt()
                val maxY = (resources.displayMetrics.heightPixels - curSize - (48 * density).toInt()).coerceAtLeast(minY)
                p.x = (p.x + dx).coerceIn(0, maxW)
                p.y = (p.y + dy).coerceIn(minY, maxY)
                runCatching { windowManager?.updateViewLayout(orbView, p) }
            },
            onDragEnd = {
                orbParams?.let {
                    prefs.edit().putInt("orb_x", it.x).putInt("orb_y", it.y).apply()
                }
            },
            onTap = {
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("open_radial_menu", true)
                }
                startActivity(launch)
            },
            onLongPress = {
                CyberMindContainer.get(this).executionEngine.emergencyStop()
            }
        ).apply {
            alpha = OverlayStateBridge.orbOpacity.value
        }
        runCatching { windowManager?.addView(orbView, params) }
    }

    private fun observeAgentState() {
        val container = CyberMindContainer.get(this)
        serviceScope.launch {
            combine(
                container.executionEngine.agentState,
                container.executionEngine.operatingMode
            ) { state, mode -> state to mode }
                .collect { (state, mode) ->
                    orbView?.updateVisualState(state, mode)
                }
        }
        serviceScope.launch {
            container.sixFingerController.slots.collect { slots ->
                pointerView?.updateSlots(slots)
            }
        }
        serviceScope.launch {
            combine(
                OverlayStateBridge.orbSizeDp,
                OverlayStateBridge.orbOpacity
            ) { sizeDp, opacity -> sizeDp to opacity }
                .collect { (sizeDp, opacity) ->
                    val density = resources.displayMetrics.density
                    val sizePx = (sizeDp * density).toInt()
                    prefs.edit().putInt("orb_size_dp", sizeDp).putFloat("orb_opacity", opacity).apply()
                    orbView?.alpha = opacity
                    orbParams?.let { p ->
                        p.width = sizePx
                        p.height = sizePx
                        runCatching { windowManager?.updateViewLayout(orbView, p) }
                    }
                }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        runCatching { orbView?.let { windowManager?.removeView(it) } }
        runCatching { pointerView?.let { windowManager?.removeView(it) } }
        orbView = null
        pointerView = null
        OverlayStateBridge.setRunning(false)
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
            }
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingOverlayService::class.java).apply { action = ACTION_EMERGENCY_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_text))
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.action_emergency_stop), stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "cybermind_overlay_channel"
        const val NOTIF_ID = 2041
        const val ACTION_STOP = "com.example.cybermind.STOP_OVERLAY"
        const val ACTION_EMERGENCY_STOP = "com.example.cybermind.EMERGENCY_STOP"
    }
}

private class FloatingOrbOverlayView(
    context: Context,
    private val onDrag: (Int, Int) -> Unit,
    private val onDragEnd: () -> Unit,
    private val onTap: () -> Unit,
    private val onLongPress: () -> Unit,
) : FrameLayout(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var state = AgentState.IDLE
    private var mode = OperatingMode.ONLINE_AUTONOMOUS
    private var phase = 0f

    private var downX = 0f
    private var downY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var downTime = 0L
    private var isDragging = false

    init {
        setWillNotDraw(false)
        contentDescription = "كرة NEXUS AI العائمة القابلة للسحب وتغيير الحجم والشفافية"
    }

    fun updateVisualState(newState: AgentState, newMode: OperatingMode) {
        state = newState
        mode = newMode
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val radius = (minOf(w, h) * 0.36f)

        val accent = when {
            state == AgentState.ERROR || state == AgentState.STOPPED -> Color.parseColor("#EF4444")
            mode == OperatingMode.OFFLINE_SILENT -> Color.parseColor("#F59E0B")
            state == AgentState.THINKING -> Color.parseColor("#8B5CF6")
            else -> Color.parseColor("#22D3EE")
        }

        // Ambient glow halo
        paint.shader = RadialGradient(
            cx, cy, radius * 1.48f,
            intArrayOf(Color.argb(110, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.TRANSPARENT),
            floatArrayOf(0.25f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius * 1.48f, paint)

        // Glass sphere body
        paint.shader = RadialGradient(
            cx - radius * 0.28f, cy - radius * 0.3f, radius * 1.15f,
            intArrayOf(Color.parseColor("#263954"), Color.parseColor("#0B1422"), Color.parseColor("#040810")),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius, paint)

        // Metallic outer rim
        paint.shader = LinearGradient(
            cx - radius, cy - radius, cx + radius, cy + radius,
            accent, Color.argb(90, 255, 255, 255), Shader.TileMode.CLAMP
        )
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.5f
        canvas.drawCircle(cx, cy, radius, paint)

        // Specular highlight
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx - radius * 0.32f, cy - radius * 0.36f, radius * 0.5f,
            intArrayOf(Color.argb(145, 255, 255, 255), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx - radius * 0.2f, cy - radius * 0.25f, radius * 0.52f, paint)

        // Core nucleus
        paint.shader = null
        paint.color = accent
        canvas.drawCircle(cx, cy, radius * 0.2f, paint)

        // Lightweight animation only when active (zero continuous idle CPU burn!)
        if (state != AgentState.IDLE && state != AgentState.PAUSED && state != AgentState.COMPLETED) {
            phase += 0.09f
            val dotX = cx + cos(phase) * radius * 0.72f
            val dotY = cy + sin(phase) * radius * 0.42f
            paint.color = Color.WHITE
            canvas.drawCircle(dotX, dotY, 4.5f, paint)
            postInvalidateOnAnimation()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                downTime = System.currentTimeMillis()
                isDragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - lastRawX).toInt()
                val dy = (event.rawY - lastRawY).toInt()
                if (abs(event.rawX - downX) > 10f || abs(event.rawY - downY) > 10f) {
                    isDragging = true
                }
                if (isDragging) {
                    onDrag(dx, dy)
                }
                lastRawX = event.rawX
                lastRawY = event.rawY
                return true
            }
            MotionEvent.ACTION_UP -> {
                val elapsed = System.currentTimeMillis() - downTime
                if (isDragging) {
                    onDragEnd()
                } else if (elapsed > 650L) {
                    onLongPress()
                } else {
                    performClick()
                    onTap()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()
}

private class SixPointerOverlayView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var slots: List<com.example.cybermind.multitouch.TouchSlotState> = emptyList()

    private val palette = intArrayOf(
        Color.parseColor("#22D3EE"),
        Color.parseColor("#A78BFA"),
        Color.parseColor("#34D399"),
        Color.parseColor("#FBBF24"),
        Color.parseColor("#FB7185"),
        Color.parseColor("#38BDF8"),
        Color.parseColor("#2DD4BF"),
    )

    fun updateSlots(newSlots: List<com.example.cybermind.multitouch.TouchSlotState>) {
        slots = newSlots
        visibility = if (newSlots.any { it.active }) VISIBLE else GONE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val arrowSize = 14f * density

        slots.filter { it.active }.forEach { slot ->
            val x = slot.x * width
            val y = slot.y * height
            val color = palette[slot.index % palette.size]

            // Subtle halo
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(65, Color.red(color), Color.green(color), Color.blue(color))
            canvas.drawCircle(x, y, 10f * density, paint)

            // Miniature desktop-style cursor arrow
            val path = Path().apply {
                moveTo(x, y)
                lineTo(x + arrowSize * 0.3f, y + arrowSize)
                lineTo(x + arrowSize * 0.56f, y + arrowSize * 0.68f)
                lineTo(x + arrowSize * 0.92f, y + arrowSize * 0.64f)
                close()
            }
            paint.color = color
            canvas.drawPath(path, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.2f * density
            paint.color = Color.argb(200, 255, 255, 255)
            canvas.drawPath(path, paint)
        }
    }
}
