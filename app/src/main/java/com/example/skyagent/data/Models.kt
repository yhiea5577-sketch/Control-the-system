package com.example.skyagent.data

enum class ProviderPreset(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val helperHintAr: String,
    val isGeminiNative: Boolean
) {
    AI_NO_RESTRICTIONS(
        id = "ai_no_restrictions",
        titleAr = "AI With No Restrictions",
        subtitleAr = "قالب متوافق مع OpenAI قابل للتعديل بالكامل",
        defaultBaseUrl = "https://aiwithnorestrictions.com/v1/chat/completions",
        defaultModel = "default",
        helperHintAr = "أدخل رابط نقطة API واسم النموذج والمفتاح الدقيق من لوحة تحكم حسابك في aiwithnorestrictions.com/ar/.",
        isGeminiNative = false
    ),
    GEMINI(
        id = "gemini",
        titleAr = "Google AI Studio (Gemini)",
        subtitleAr = "تكامل REST الأصلي عبر generateContent",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultModel = "gemini-2.5-flash",
        helperHintAr = "استخدم مفتاح Google AI Studio API المباشر مع نموذج مثل gemini-2.5-flash أو gemini-2.0-flash.",
        isGeminiNative = true
    ),
    CUSTOM_OPENAI(
        id = "custom_openai",
        titleAr = "مزوّد OpenAI مخصص",
        subtitleAr = "OpenAI، OpenRouter، Groq أو أي /v1/chat/completions",
        defaultBaseUrl = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "openai/gpt-4o-mini",
        helperHintAr = "يعمل مع أي منصة تدعم معيار OpenAI Chat Completions مثل Groq أو OpenRouter أو الخوادم المحلية.",
        isGeminiNative = false
    );

    companion object {
        fun fromId(id: String?): ProviderPreset =
            entries.firstOrNull { it.id == id } ?: AI_NO_RESTRICTIONS
    }
}

data class ProviderConfig(
    val preset: ProviderPreset = ProviderPreset.AI_NO_RESTRICTIONS,
    val baseUrl: String = preset.defaultBaseUrl,
    val modelName: String = preset.defaultModel,
    val apiKey: String = ""
)

data class ApprovalMatrix(
    val confirmTap: Boolean = true,
    val confirmType: Boolean = true,
    val confirmSwipe: Boolean = false,
    val confirmNavigation: Boolean = false
)

enum class AgentActionType(val jsonName: String, val labelAr: String) {
    TAP("tap", "نقر على الشاشة"),
    TYPE("type", "كتابة نص"),
    SWIPE("swipe", "تمرير الشاشة"),
    BACK("back", "زر الرجوع"),
    HOME("home", "الشاشة الرئيسية"),
    DONE("done", "اكتمال المهمة");

    companion object {
        fun fromJson(raw: String?): AgentActionType? =
            entries.firstOrNull { it.jsonName.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class AgentCommand(
    val action: AgentActionType,
    val x: Int = 0,
    val y: Int = 0,
    val x2: Int = 0,
    val y2: Int = 0,
    val text: String = "",
    val reason: String = ""
) {
    fun describeForUserAr(): String = when (action) {
        AgentActionType.TAP -> "نقر عند الإحداثية ($x، $y)"
        AgentActionType.TYPE -> "إدخال النص «$text» عند ($x، $y)"
        AgentActionType.SWIPE -> "تمرير من ($x، $y) إلى ($x2، $y2)"
        AgentActionType.BACK -> "العودة خطوة للخلف"
        AgentActionType.HOME -> "الانتقال إلى الشاشة الرئيسية"
        AgentActionType.DONE -> "اكتملت المهمة"
    }
}

data class PendingApproval(
    val id: Long,
    val command: AgentCommand,
    val titleAr: String,
    val detailAr: String
)

enum class AgentStatus(val labelAr: String) {
    IDLE("جاهز للتشغيل"),
    LISTENING("جاري الاستماع لصوتك…"),
    THINKING("يفكّر ويقرأ الشاشة…"),
    AWAITING_APPROVAL("بانتظار موافقتك"),
    EXECUTING("جاري تنفيذ الإجراء…"),
    PAUSED_PROTECTED("متوقّف — تطبيق محمي"),
    COMPLETED("تمت المهمة بنجاح"),
    STOPPED("تم الإيقاف الفوري"),
    ERROR("حدث خطأ")
}

enum class LogSeverity {
    INFO,
    EXECUTED,
    DENIED,
    BLOCKED,
    DONE,
    ERROR
}

data class AgentLogEntry(
    val id: Long,
    val timeFormatted: String,
    val titleAr: String,
    val reasonAr: String,
    val severity: LogSeverity
)

data class PermissionSnapshot(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val microphoneGranted: Boolean = false,
    val notificationsGranted: Boolean = false
) {
    val allCoreReady: Boolean
        get() = accessibilityEnabled && overlayGranted
    val grantedCount: Int
        get() = listOf(
            accessibilityEnabled,
            overlayGranted,
            microphoneGranted,
            notificationsGranted
        ).count { it }
}

sealed interface ConnectionTestResult {
    data object Idle : ConnectionTestResult
    data object Testing : ConnectionTestResult
    data class Success(val responseText: String, val latencyMs: Long) : ConnectionTestResult
    data class Failure(val errorText: String) : ConnectionTestResult
}

data class UiNodeInfo(
    val index: Int,
    val text: String,
    val contentDesc: String,
    val className: String,
    val centerX: Int,
    val centerY: Int,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean
)

data class ScreenSnapshot(
    val packageName: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val nodes: List<UiNodeInfo>
)

data class AgentUiState(
    val status: AgentStatus = AgentStatus.IDLE,
    val statusMessageAr: String = "اضغط «تحدث» في القائمة العائمة أو اكتب مهمتك للبدء.",
    val currentGoal: String = "",
    val lastReasonAr: String = "",
    val stepCount: Int = 0,
    val maxSteps: Int = 20,
    val isOverlayRunning: Boolean = false,
    val activePackageName: String = "",
    val pendingApproval: PendingApproval? = null,
    val logs: List<AgentLogEntry> = emptyList()
)
