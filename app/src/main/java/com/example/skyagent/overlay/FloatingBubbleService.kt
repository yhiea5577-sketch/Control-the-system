package com.example.skyagent.overlay

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.MainActivity
import com.example.R
import com.example.SkyAgentApp
import com.example.skyagent.data.AgentStatus
import com.example.skyagent.data.AgentUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingBubbleService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var layoutParams: WindowManager.LayoutParams
    private var touchSlop: Int = 16

    private var collapsedOrbView: View? = null
    private var expandedCardView: View? = null
    private var isExpanded = false

    private var statusBadgeText: TextView? = null
    private var statusBodyText: TextView? = null
    private var stepCounterText: TextView? = null
    private var speakButton: TextView? = null
    private var approvalContainer: LinearLayout? = null
    private var approvalTitleText: TextView? = null
    private var approvalDetailText: TextView? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var arabicTypeface: Typeface? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        arabicTypeface = ResourcesCompat.getFont(this, R.font.cairo)

        createNotificationChannel()
        startForegroundSafely()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        layoutParams = createInitialLayoutParams()
        buildCollapsedOrb()
        buildExpandedCard()
        showCollapsedMode()

        SkyAgentApp.instance.agentController.setOverlayRunning(true)

        serviceScope.launch {
            SkyAgentApp.instance.agentController.state.collectLatest { state ->
                renderState(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_EMERGENCY_STOP -> {
                SkyAgentApp.instance.agentController.emergencyStop()
                vibrateLight()
            }
            ACTION_CLOSE -> {
                SkyAgentApp.instance.agentController.emergencyStop(silent = true)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopListening()
        speechRecognizer?.destroy()
        speechRecognizer = null
        removeCurrentView()
        SkyAgentApp.instance.agentController.setOverlayRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, FloatingBubbleService::class.java).apply {
                action = ACTION_EMERGENCY_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val closeIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, FloatingBubbleService::class.java).apply {
                action = ACTION_CLOSE
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_skyagent)
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_text))
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.action_emergency_stop), stopIntent)
            .addAction(0, "إغلاق", closeIntent)
            .build()
    }

    @Suppress("DEPRECATION")
    private fun createInitialLayoutParams(): WindowManager.LayoutParams {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(180)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildCollapsedOrb() {
        val orbSize = dp(58)
        val orb = TextView(this).apply {
            text = "✦"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#2563EB"))
            typeface = Typeface.DEFAULT_BOLD
            background = createSoapOrbDrawable()
            elevation = dp(14).toFloat()
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            contentDescription = "فتح قائمة سكاي أجنت الصوتية العائمة"
            layoutParams = LinearLayout.LayoutParams(orbSize, orbSize)
        }

        orb.setOnTouchListener(
            makeDragTouchListener(
                viewToMove = orb,
                onTap = {
                    vibrateLight()
                    showExpandedMode()
                }
            )
        )
        collapsedOrbView = orb
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildExpandedCard() {
        val cardWidth = (screenSize().first * 0.86f).toInt().coerceIn(dp(280), dp(350))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = createSoapCardDrawable(radiusDp = 26f, fillTop = "#FFFFFF", fillBottom = "#F2F7FE", borderHex = "#DCE7F7")
            elevation = dp(14).toFloat()
            setPadding(dp(14), dp(10), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(cardWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        // Top Drag Bar + Close Button Row
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(4), dp(2), dp(4), dp(8))
        }

        val dragHandle = TextView(this).apply {
            text = "⋮⋮ اسحب هنا لتحريك القائمة"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#64748B"))
            typeface = arabicTypeface
            gravity = Gravity.CENTER_VERTICAL
            minHeight = dp(48)
            setPadding(dp(8), 0, dp(8), 0)
            background = createPillDrawable("#EEF4FD", "#DCE7F7", 18f)
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            contentDescription = "اسحب لتحريك القائمة العائمة"
        }
        dragHandle.setOnTouchListener(makeDragTouchListener(root, onTap = null))

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), 1)
        }

        val closeBtn = makeCircleIconButton(
            label = "✕",
            textColorHex = "#EF4444",
            bgHex = "#FEF2F2",
            borderHex = "#FECACA",
            contentDesc = "إغلاق القائمة العائمة"
        ) {
            vibrateLight()
            SkyAgentApp.instance.agentController.emergencyStop(silent = true)
            stopSelf()
        }

        topBar.addView(dragHandle)
        topBar.addView(spacer)
        topBar.addView(closeBtn)
        root.addView(topBar)

        // Status Panel
        val statusBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = createSoapCardDrawable(radiusDp = 18f, fillTop = "#F8FBFF", fillBottom = "#EEF4FE", borderHex = "#E4ECF7")
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }

        val statusHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        statusBadgeText = TextView(this).apply {
            text = "✦ جاهز للتشغيل"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(Color.parseColor("#2563EB"))
            typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        stepCounterText = TextView(this).apply {
            text = "0/20"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(Color.parseColor("#64748B"))
            background = createPillDrawable("#FFFFFF", "#E4ECF7", 12f)
            setPadding(dp(8), dp(2), dp(8), dp(2))
        }

        statusHeader.addView(statusBadgeText)
        statusHeader.addView(stepCounterText)

        statusBodyText = TextView(this).apply {
            text = "اضغط «تحدث» لإصدار أمر صوتي بالعربية."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.parseColor("#1E293B"))
            typeface = arabicTypeface
            setPadding(0, dp(4), 0, 0)
            maxLines = 4
        }

        statusBox.addView(statusHeader)
        statusBox.addView(statusBodyText)
        root.addView(statusBox)

        // Inline Allow / Deny Approval Prompt
        val approvalBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            visibility = View.GONE
            background = createSoapCardDrawable(radiusDp = 18f, fillTop = "#FFFBEB", fillBottom = "#FEF3C7", borderHex = "#FDE68A")
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }

        approvalTitleText = TextView(this).apply {
            text = "هل تسمح بهذا الإجراء؟"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.parseColor("#92400E"))
            typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
        }
        approvalDetailText = TextView(this).apply {
            text = ""
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#78350F"))
            typeface = arabicTypeface
            setPadding(0, dp(4), 0, dp(8))
        }

        val approvalButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val allowBtn = makeActionButton(
            label = "سماح",
            textColorHex = "#FFFFFF",
            fillTop = "#10B981",
            fillBottom = "#059669",
            borderHex = "#059669",
            weight = 1f
        ) {
            vibrateLight()
            SkyAgentApp.instance.agentController.approvePendingAction()
        }

        val approvalGap = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), 1)
        }

        val denyBtn = makeActionButton(
            label = "رفض",
            textColorHex = "#DC2626",
            fillTop = "#FFFFFF",
            fillBottom = "#FEF2F2",
            borderHex = "#FECACA",
            weight = 1f
        ) {
            vibrateLight()
            SkyAgentApp.instance.agentController.denyPendingAction()
        }

        approvalButtons.addView(allowBtn)
        approvalButtons.addView(approvalGap)
        approvalButtons.addView(denyBtn)

        approvalBox.addView(approvalTitleText)
        approvalBox.addView(approvalDetailText)
        approvalBox.addView(approvalButtons)
        approvalContainer = approvalBox
        root.addView(approvalBox)

        // Primary Controls Row: Speak | Stop | Collapse
        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        speakButton = makeActionButton(
            label = "تحدث",
            textColorHex = "#FFFFFF",
            fillTop = "#3B82F6",
            fillBottom = "#2563EB",
            borderHex = "#2563EB",
            weight = 1.25f
        ) {
            vibrateLight()
            toggleVoiceRecognition()
        }

        val gap1 = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(6), 1) }

        val stopButton = makeActionButton(
            label = "إيقاف",
            textColorHex = "#DC2626",
            fillTop = "#FFFFFF",
            fillBottom = "#FEF2F2",
            borderHex = "#FECACA",
            weight = 1f
        ) {
            vibrateLight()
            stopListening()
            SkyAgentApp.instance.agentController.emergencyStop()
        }

        val gap2 = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(6), 1) }

        val collapseButton = makeActionButton(
            label = "تصغير",
            textColorHex = "#334155",
            fillTop = "#FFFFFF",
            fillBottom = "#F1F5F9",
            borderHex = "#E2E8F0",
            weight = 1f
        ) {
            vibrateLight()
            showCollapsedMode()
        }

        controlsRow.addView(speakButton)
        controlsRow.addView(gap1)
        controlsRow.addView(stopButton)
        controlsRow.addView(gap2)
        controlsRow.addView(collapseButton)
        root.addView(controlsRow)

        expandedCardView = root
    }

    private fun renderState(state: AgentUiState) {
        val statusColor = when (state.status) {
            AgentStatus.COMPLETED -> "#059669"
            AgentStatus.ERROR, AgentStatus.PAUSED_PROTECTED, AgentStatus.STOPPED -> "#DC2626"
            AgentStatus.AWAITING_APPROVAL -> "#D97706"
            AgentStatus.LISTENING, AgentStatus.THINKING, AgentStatus.EXECUTING -> "#2563EB"
            AgentStatus.IDLE -> "#475569"
        }
        statusBadgeText?.text = "✦ ${state.status.labelAr}"
        statusBadgeText?.setTextColor(Color.parseColor(statusColor))
        statusBodyText?.text = state.statusMessageAr
        stepCounterText?.text = "${state.stepCount}/${state.maxSteps}"

        val approval = state.pendingApproval
        if (approval != null) {
            approvalContainer?.visibility = View.VISIBLE
            approvalTitleText?.text = approval.titleAr
            approvalDetailText?.text = approval.detailAr
            if (!isExpanded) {
                showExpandedMode()
            }
        } else {
            approvalContainer?.visibility = View.GONE
        }

        if (!isListening) {
            speakButton?.text = "تحدث"
            speakButton?.background = createSoapCardDrawable(
                radiusDp = 16f,
                fillTop = "#3B82F6",
                fillBottom = "#2563EB",
                borderHex = "#2563EB"
            )
        } else {
            speakButton?.text = "يستمع…"
            speakButton?.background = createSoapCardDrawable(
                radiusDp = 16f,
                fillTop = "#0EA5E9",
                fillBottom = "#0284C7",
                borderHex = "#0284C7"
            )
        }
    }

    private fun showCollapsedMode() {
        removeCurrentView()
        isExpanded = false
        val orb = collapsedOrbView ?: return
        layoutParams.width = dp(58)
        layoutParams.height = dp(58)
        clampParamsToScreen(dp(58), dp(58))
        runCatching { windowManager.addView(orb, layoutParams) }
    }

    private fun showExpandedMode() {
        removeCurrentView()
        isExpanded = true
        val card = expandedCardView ?: return
        val cardWidth = (screenSize().first * 0.86f).toInt().coerceIn(dp(280), dp(350))
        layoutParams.width = cardWidth
        layoutParams.height = WindowManager.LayoutParams.WRAP_CONTENT
        clampParamsToScreen(cardWidth, dp(260))
        runCatching { windowManager.addView(card, layoutParams) }
    }

    private fun removeCurrentView() {
        collapsedOrbView?.let { if (it.isAttachedToWindow) runCatching { windowManager.removeView(it) } }
        expandedCardView?.let { if (it.isAttachedToWindow) runCatching { windowManager.removeView(it) } }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeDragTouchListener(
        viewToMove: View,
        onTap: (() -> Unit)?
    ): View.OnTouchListener {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        return View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        layoutParams.x = (initialX + dx).toInt()
                        layoutParams.y = (initialY + dy).toInt()
                        val targetView = if (isExpanded) expandedCardView else collapsedOrbView
                        val viewW = targetView?.width?.takeIf { it > 0 } ?: viewToMove.width
                        val viewH = targetView?.height?.takeIf { it > 0 } ?: viewToMove.height
                        clampParamsToScreen(viewW, viewH)
                        if (targetView != null && targetView.isAttachedToWindow) {
                            runCatching { windowManager.updateViewLayout(targetView, layoutParams) }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        onTap?.invoke()
                    }
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleVoiceRecognition() {
        if (isListening) {
            stopListening()
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            SkyAgentApp.instance.agentController.setTransientMessage(
                AgentStatus.ERROR,
                "يرجى منح صلاحية الميكروفون من تبويب «الصلاحيات» داخل التطبيق."
            )
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            SkyAgentApp.instance.agentController.setTransientMessage(
                AgentStatus.ERROR,
                "خدمة التعرّف الصوتي غير متاحة على هذا الجهاز."
            )
            return
        }

        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        SkyAgentApp.instance.agentController.setListeningState(
                            true,
                            "تحدث الآن بأمرك بالعربية…"
                        )
                    }

                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        isListening = false
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "لم أسمع أمراً واضحاً، حاول مجدداً."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "انتهى وقت الاستماع، اضغط «تحدث» وأعد المحاولة."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "صلاحية الميكروفون غير مفعّلة."
                            else -> "تعذّر التعرّف الصوتي (رمز $error)."
                        }
                        SkyAgentApp.instance.agentController.setTransientMessage(
                            AgentStatus.IDLE,
                            msg
                        )
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        val spoken = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()
                        if (spoken.isNotBlank()) {
                            SkyAgentApp.instance.agentController.startGoal(spoken)
                        } else {
                            SkyAgentApp.instance.agentController.setListeningState(false)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            SkyAgentApp.instance.agentController.setListeningState(
                                true,
                                "«$partial»"
                            )
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        isListening = true
        SkyAgentApp.instance.agentController.setListeningState(true)
        runCatching { speechRecognizer?.startListening(intent) }
    }

    private fun stopListening() {
        if (isListening) {
            isListening = false
            runCatching { speechRecognizer?.stopListening() }
            SkyAgentApp.instance.agentController.setListeningState(false)
        }
    }

    private fun makeActionButton(
        label: String,
        textColorHex: String,
        fillTop: String,
        fillBottom: String,
        borderHex: String,
        weight: Float,
        onClick: () -> Unit
    ): TextView = TextView(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setTextColor(Color.parseColor(textColorHex))
        typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        minHeight = dp(48)
        background = createSoapCardDrawable(
            radiusDp = 16f,
            fillTop = fillTop,
            fillBottom = fillBottom,
            borderHex = borderHex
        )
        layoutParams = LinearLayout.LayoutParams(0, dp(48), weight)
        setOnClickListener { onClick() }
    }

    private fun makeCircleIconButton(
        label: String,
        textColorHex: String,
        bgHex: String,
        borderHex: String,
        contentDesc: String,
        onClick: () -> Unit
    ): TextView = TextView(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(Color.parseColor(textColorHex))
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        contentDescription = contentDesc
        background = createPillDrawable(bgHex, borderHex, 24f)
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        setOnClickListener { onClick() }
    }

    private fun createSoapOrbDrawable(): LayerDrawable {
        val base = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#E9F2FE"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(1), Color.parseColor("#D5E3F6"))
        }
        val gloss = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#EEFFFFFF"), Color.parseColor("#00FFFFFF"))
        ).apply {
            shape = GradientDrawable.OVAL
        }
        return LayerDrawable(arrayOf(base, gloss)).apply {
            setLayerInset(1, dp(7), dp(4), dp(7), dp(26))
        }
    }

    private fun createSoapCardDrawable(
        radiusDp: Float,
        fillTop: String,
        fillBottom: String,
        borderHex: String
    ): LayerDrawable {
        val r = dpF(radiusDp)
        val base = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(fillTop), Color.parseColor(fillBottom))
        ).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor(borderHex))
        }
        val specular = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#70FFFFFF"), Color.parseColor("#00FFFFFF"))
        ).apply {
            cornerRadii = floatArrayOf(r, r, r, r, r * 0.6f, r * 0.6f, r * 0.6f, r * 0.6f)
        }
        return LayerDrawable(arrayOf(base, specular)).apply {
            setLayerInset(1, dp(2), dp(2), dp(2), dp(18))
        }
    }

    private fun createPillDrawable(fillHex: String, borderHex: String, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dpF(radiusDp)
            setColor(Color.parseColor(fillHex))
            setStroke(dp(1), Color.parseColor(borderHex))
        }

    private fun clampParamsToScreen(viewW: Int, viewH: Int) {
        val (sw, sh) = screenSize()
        val maxX = (sw - viewW.coerceAtLeast(dp(58))).coerceAtLeast(0)
        val maxY = (sh - viewH.coerceAtLeast(dp(58))).coerceAtLeast(0)
        layoutParams.x = layoutParams.x.coerceIn(0, maxX)
        layoutParams.y = layoutParams.y.coerceIn(dp(24), maxY)
    }

    @Suppress("DEPRECATION")
    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = DisplayMetrics()
            windowManager.defaultDisplay.getMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun vibrateLight() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun dpF(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    companion object {
        private const val CHANNEL_ID = "skyagent_floating_channel"
        private const val NOTIFICATION_ID = 4109
        const val ACTION_EMERGENCY_STOP = "com.example.skyagent.ACTION_EMERGENCY_STOP"
        const val ACTION_CLOSE = "com.example.skyagent.ACTION_CLOSE"

        fun start(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingBubbleService::class.java))
        }
    }
}
