package com.example.cybermind.safety

import com.example.cybermind.core.ActionType
import com.example.cybermind.core.AgentAction
import com.example.cybermind.core.PendingConfirmation
import com.example.cybermind.core.RiskLevel

/**
 * Independent safety engine strictly separated from AI reasoning.
 * Requires explicit user confirmation before sensitive actions (messages, payments, deletions, credentials).
 */
class SafetyEngine {
    private val sensitiveKeywords = listOf(
        "send", "pay", "purchase", "buy", "checkout", "confirm order", "delete", "remove", "transfer",
        "password", "pin", "otp", "bank", "card", "credit", "uninstall", "reset", "format",
        "إرسال", "ارسل", "ادفع", "دفع", "شراء", "اشتري", "حذف", "احذف", "مسح", "تحويل",
        "كلمة السر", "كلمة المرور", "رمز التحقق", "بنك", "بطاقة", "إلغاء تثبيت", "تهيئة", "حساب"
    )

    private val mediumKeywords = listOf(
        "call", "اتصال", "اتصل", "upload", "رفع", "share", "مشاركة", "settings", "إعدادات"
    )

    fun evaluate(action: AgentAction): PendingConfirmation? {
        val combined = "${action.targetLabel} ${action.inputText} ${action.reasoning}".lowercase()
        val isExplicitSensitive = action.riskLevel == RiskLevel.SENSITIVE ||
            sensitiveKeywords.any { it in combined }

        if (isExplicitSensitive && action.type !in listOf(ActionType.READ_SCREEN, ActionType.VERIFY, ActionType.SUMMARIZE)) {
            return PendingConfirmation(
                action = action.copy(riskLevel = RiskLevel.SENSITIVE),
                reasonAr = "إجراء حساس (${action.targetLabel.ifBlank { action.type.name }}): يتطلب موافقتك الصريحة قبل التنفيذ (حماية للرسائل، المدفوعات، أو حذف البيانات)."
            )
        }
        return null
    }

    fun classifyRisk(text: String): RiskLevel {
        val lower = text.lowercase()
        return when {
            sensitiveKeywords.any { it in lower } -> RiskLevel.SENSITIVE
            mediumKeywords.any { it in lower } -> RiskLevel.MEDIUM
            else -> RiskLevel.SAFE
        }
    }
}
