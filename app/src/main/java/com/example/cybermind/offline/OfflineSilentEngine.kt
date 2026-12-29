package com.example.cybermind.offline

import com.example.cybermind.core.ActionType
import com.example.cybermind.core.AgentAction
import com.example.cybermind.core.AgentPlan
import com.example.cybermind.core.OperatingMode
import com.example.cybermind.core.RiskLevel
import com.example.cybermind.core.TaskStep
import com.example.cybermind.vision.ScreenSnapshot

/**
 * Mode 2: Offline Silent Autonomous Engine.
 * Works with ZERO network and ZERO spoken/TTS output.
 * Supports multi-step compound Arabic & English commands, screen reading, typing,
 * button matching, scrolling, gestures, and system navigation locally.
 */
class OfflineSilentEngine {

    private val clauseSplitRegex = Regex(
        """\s*(?:،|,|\bthen\b|\band then\b|ثم|وبعدين|وبعدها)\s*""",
        RegexOption.IGNORE_CASE
    )

    fun buildLocalPlan(goal: String, snapshot: ScreenSnapshot?): AgentPlan {
        val clauses = clauseSplitRegex.split(goal.trim())
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(goal.trim()) }

        val steps = mutableListOf<TaskStep>()
        steps.add(
            TaskStep(
                index = 0,
                title = "قراءة الشاشة الحالية محلياً",
                action = AgentAction(
                    type = ActionType.READ_SCREEN,
                    reasoning = "فحص شجرة إمكانية الوصول دون إنترنت لتحديد العناصر التفاعلية",
                    riskLevel = RiskLevel.SAFE,
                )
            )
        )

        clauses.forEach { clause ->
            val mapped = mapClauseToStep(steps.size, clause, snapshot)
            steps.add(mapped)
        }

        steps.add(
            TaskStep(
                index = steps.size,
                title = "التحقق من حالة الشاشة بعد التنفيذ",
                action = AgentAction(
                    type = ActionType.VERIFY,
                    reasoning = "مقارنة تجزئة الشاشة للتأكد من حدوث التغيير المتوقع",
                    riskLevel = RiskLevel.SAFE,
                )
            )
        )

        return AgentPlan(
            goal = goal,
            summary = "خطة محلية صامتة دون إنترنت (${steps.size} خطوات)",
            mode = OperatingMode.OFFLINE_SILENT,
            providerUsed = "Local Silent Rule Engine",
            steps = steps,
            expectedOutcome = "إتمام التفاعل المحلي الأساسي دون استخدام الشبكة أو الردود الصوتية.",
        )
    }

    private fun mapClauseToStep(index: Int, clause: String, snapshot: ScreenSnapshot?): TaskStep {
        val lower = clause.lowercase().trim()
        return when {
            lower.startsWith("اقرأ") || lower.contains("اقرأ الشاشة") || lower.contains("شوف الشاشة") ||
                lower.contains("read screen") || lower.contains("summarize") || lower.contains("لخص") -> {
                TaskStep(
                    index = index,
                    title = "تلخيص عناصر الشاشة الظاهرة",
                    action = AgentAction(
                        type = ActionType.SUMMARIZE,
                        reasoning = "عرض النصوص والأزرار المكتشفة محلياً",
                        riskLevel = RiskLevel.SAFE,
                    )
                )
            }
            lower.contains("اضغط") || lower.contains("انقر") || lower.contains("اكبس") ||
                lower.startsWith("tap ") || lower.startsWith("click ") -> {
                val target = clause
                    .replace("اضغط على", "", true)
                    .replace("اضغط", "", true)
                    .replace("انقر على", "", true)
                    .replace("انقر", "", true)
                    .replace("اكبس على", "", true)
                    .replace("اكبس", "", true)
                    .replace("click on", "", true)
                    .replace("click", "", true)
                    .replace("tap on", "", true)
                    .replace("tap", "", true)
                    .trim()
                TaskStep(
                    index = index,
                    title = "النقر على: ${target.ifBlank { "العنصر المستهدف" }}",
                    action = AgentAction(
                        type = ActionType.TAP_TEXT,
                        targetLabel = target,
                        reasoning = "بحث محلي في شجرة الشاشة أو النقر بالإحداثيات عند التطابق الجزئي",
                        riskLevel = classifyQuickRisk(target),
                    )
                )
            }
            lower.contains("افتح") || lower.contains("شغل") || lower.startsWith("open ") -> {
                val target = clause
                    .replace("افتح", "", true)
                    .replace("شغل", "", true)
                    .replace("open", "", true)
                    .replace("تطبيق", "", true)
                    .trim()
                TaskStep(
                    index = index,
                    title = "فتح التطبيق: $target",
                    action = AgentAction(
                        type = ActionType.OPEN_APP,
                        targetLabel = target,
                        reasoning = "تشغيل التطبيق محلياً عبر Launch Intent",
                        riskLevel = RiskLevel.SAFE,
                    )
                )
            }
            lower.contains("اكتب") || lower.contains("ابحث") || lower.contains("دور على") ||
                lower.contains("type") || lower.contains("search") -> {
                val query = clause
                    .replace("اكتب", "", true)
                    .replace("ابحث عن", "", true)
                    .replace("ابحث", "", true)
                    .replace("دور على", "", true)
                    .replace("search for", "", true)
                    .replace("search", "", true)
                    .replace("type", "", true)
                    .trim()
                TaskStep(
                    index = index,
                    title = "كتابة النص محلياً: ${query.take(28)}",
                    action = AgentAction(
                        type = ActionType.TYPE_TEXT,
                        targetLabel = "بحث",
                        inputText = query,
                        reasoning = "إدخال مباشر عبر ACTION_SET_TEXT في الحقل المركّز أو المتاح",
                        riskLevel = classifyQuickRisk(query),
                    )
                )
            }
            lower.contains("انزل") || lower.contains("اسحب") || lower.contains("تمرير") ||
                lower.contains("مرر") || lower.contains("scroll") -> {
                val up = lower.contains("فوق") || lower.contains("أعلى") || lower.contains("اعلى") || lower.contains("up")
                TaskStep(
                    index = index,
                    title = if (up) "تمرير للأعلى" else "تمرير للأسفل",
                    action = AgentAction(
                        type = if (up) ActionType.SCROLL_UP else ActionType.SCROLL_DOWN,
                        reasoning = "إيماءة سحب محلية سريعة",
                        riskLevel = RiskLevel.SAFE,
                    )
                )
            }
            lower.contains("كبر") || lower.contains("صغر") || lower.contains("pinch") || lower.contains("zoom") -> {
                TaskStep(
                    index = index,
                    title = "إيماءة تكبير/تصغير بإصبعين",
                    action = AgentAction(
                        type = ActionType.PINCH,
                        pointerCount = 2,
                        reasoning = "تنفيذ إيماءة Pinch محلية عبر SixFinger",
                        riskLevel = RiskLevel.SAFE,
                    )
                )
            }
            lower.contains("رجوع") || lower.contains("ارجع") || lower.contains("back") -> {
                TaskStep(
                    index = index,
                    title = "العودة للخلف",
                    action = AgentAction(type = ActionType.BACK, reasoning = "إجراء نظام عام", riskLevel = RiskLevel.SAFE)
                )
            }
            lower.contains("رئيسية") || lower.contains("الشاشة الرئيسية") || lower.contains("home") -> {
                TaskStep(
                    index = index,
                    title = "العودة للشاشة الرئيسية",
                    action = AgentAction(type = ActionType.HOME, reasoning = "إجراء نظام عام", riskLevel = RiskLevel.SAFE)
                )
            }
            lower.contains("الأخيرة") || lower.contains("التطبيقات") || lower.contains("recents") -> {
                TaskStep(
                    index = index,
                    title = "عرض التطبيقات الأخيرة",
                    action = AgentAction(type = ActionType.RECENTS, reasoning = "إجراء نظام عام", riskLevel = RiskLevel.SAFE)
                )
            }
            lower.contains("سداسي") || lower.contains("6") || lower.contains("wave") -> {
                TaskStep(
                    index = index,
                    title = "تنفيذ موجة لمس سداسية النقاط",
                    action = AgentAction(
                        type = ActionType.MULTI_TOUCH_WAVE,
                        pointerCount = 6,
                        reasoning = "اختبار وتنسيق مؤشرات SixFinger الستة",
                        riskLevel = RiskLevel.SAFE,
                    )
                )
            }
            else -> {
                val matched = snapshot?.nodes?.firstOrNull { node ->
                    node.isClickable && node.displayLabel.isNotBlank() &&
                        (clause.contains(node.displayLabel, ignoreCase = true) ||
                            node.displayLabel.contains(clause, ignoreCase = true))
                }
                if (matched != null) {
                    TaskStep(
                        index = index,
                        title = "النقر على: ${matched.displayLabel.take(28)}",
                        action = AgentAction(
                            type = ActionType.TAP_TEXT,
                            targetLabel = matched.displayLabel,
                            reasoning = "مطابقة نصية محلية من شجرة الشاشة",
                            riskLevel = classifyQuickRisk(matched.displayLabel),
                        )
                    )
                } else {
                    TaskStep(
                        index = index,
                        title = "تمرير للبحث عن عناصر مطابقة",
                        action = AgentAction(
                            type = ActionType.SCROLL_DOWN,
                            reasoning = "محاولة استكشاف عناصر إضافية دون اتصال",
                            riskLevel = RiskLevel.SAFE,
                        )
                    )
                }
            }
        }
    }

    private fun classifyQuickRisk(text: String): RiskLevel {
        val lower = text.lowercase()
        val sensitive = listOf("حذف", "احذف", "إرسال", "ارسل", "دفع", "شراء", "delete", "send", "pay", "buy")
        return if (sensitive.any { it in lower }) RiskLevel.SENSITIVE else RiskLevel.SAFE
    }
}
