package com.example.cybermind.core

/**
 * Exactly two primary operating modes as specified by CyberMind 2.0.
 */
enum class OperatingMode(val labelAr: String, val labelEn: String) {
    ONLINE_AUTONOMOUS("وضع متصل ذاتي", "Online Autonomous"),
    OFFLINE_SILENT("وضع صامت دون إنترنت", "Offline Silent"),
}

/**
 * Live activity state driving the 3D floating orb, radial menu, and task engine.
 */
enum class AgentState(val labelAr: String) {
    IDLE("جاهز"),
    LISTENING("يستمع..."),
    PERCEIVING("يقرأ الشاشة..."),
    THINKING("يفكّر ويخطّط..."),
    EXECUTING("ينفّذ..."),
    VERIFYING("يتحقّق..."),
    PAUSED("متوقف مؤقتاً"),
    AWAITING_CONFIRMATION("ينتظر تأكيدك"),
    COMPLETED("مكتملة"),
    ERROR("خطأ"),
    STOPPED("تم الإيقاف الطارئ"),
}

enum class AiProviderType(val displayName: String) {
    FIREBASE_GEMINI("Gemini (Firebase AI)"),
    DEEPSEEK("DeepSeek API"),
    OPENAI_COMPATIBLE("OpenAI-Compatible"),
}

enum class ActionType {
    OPEN_APP,
    TAP_TEXT,
    TAP_COORD,
    LONG_PRESS,
    DOUBLE_TAP,
    TYPE_TEXT,
    SCROLL_DOWN,
    SCROLL_UP,
    SWIPE,
    PINCH,
    BACK,
    HOME,
    RECENTS,
    MULTI_TOUCH_WAVE,
    WAIT_STATE,
    READ_SCREEN,
    VERIFY,
    SUMMARIZE,
}

enum class RiskLevel {
    SAFE,
    MEDIUM,
    SENSITIVE,
}

enum class FeatureStatus(val labelAr: String) {
    FULLY_IMPLEMENTED("منفّذ بالكامل"),
    PARTIALLY_IMPLEMENTED("منفّذ جزئياً"),
    REQUIRES_PERMISSION("يتطلب صلاحية"),
    DEVICE_DEPENDENT("يعتمد على الجهاز"),
    PLATFORM_RESTRICTED("مقيّد من النظام"),
}

data class AgentAction(
    val id: String = java.util.UUID.randomUUID().toString(),
    val type: ActionType,
    val targetLabel: String = "",
    val inputText: String = "",
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val endX: Float = 0.5f,
    val endY: Float = 0.25f,
    val durationMs: Long = 180L,
    val reasoning: String = "",
    val riskLevel: RiskLevel = RiskLevel.SAFE,
    val pointerCount: Int = 1,
)

data class TaskStep(
    val index: Int,
    val title: String,
    val action: AgentAction,
    val status: StepStatus = StepStatus.PENDING,
    val latencyMs: Long = 0L,
    val resultNote: String = "",
)

enum class StepStatus {
    PENDING,
    RUNNING,
    SUCCEEDED,
    FAILED,
    SKIPPED,
}

data class AgentPlan(
    val goal: String,
    val summary: String,
    val mode: OperatingMode,
    val providerUsed: String,
    val steps: List<TaskStep>,
    val expectedOutcome: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
    val providerTag: String = "",
)

data class PendingConfirmation(
    val action: AgentAction,
    val reasonAr: String,
)

data class DiagnosticsItem(
    val titleAr: String,
    val detailAr: String,
    val status: FeatureStatus,
    val metric: String = "",
)
