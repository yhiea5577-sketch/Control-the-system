package com.example.skyagent.ai

import com.example.skyagent.data.AgentActionType
import com.example.skyagent.data.AgentCommand
import com.example.skyagent.data.ScreenSnapshot
import org.json.JSONObject

object AgentJsonParser {

    const val SYSTEM_PROMPT = """
أنت وكيل أتمتة ذكي لهاتف أندرويد اسمك SkyAgent (سكاي أجنت).
تقرأ شجرة عناصر واجهة المستخدم الحية (UI Tree) التي تتضمن النص، الوصف، الإحداثيات المركزية [x,y]، وحالة التفاعل (click / edit / scroll).
مهمتك إرجاع **كائن JSON واحد فقط** بدون أي نص إضافي أو علامات Markdown لتنفيذ الخطوة التالية لتحقيق هدف المستخدم.

الأوامر المسموح بها فقط:
1. النقر: {"action":"tap","x":540,"y":1200,"reason":"سبب عربي قصير"}
2. الكتابة في حقل نصي: {"action":"type","x":540,"y":400,"text":"النص المطلوب","reason":"سبب عربي قصير"}
3. التمرير: {"action":"swipe","x":540,"y":1600,"x2":540,"y2":500,"reason":"سبب عربي قصير"}
4. زر الرجوع: {"action":"back","reason":"سبب عربي قصير"}
5. الشاشة الرئيسية: {"action":"home","reason":"سبب عربي قصير"}
6. إنهاء المهمة: {"action":"done","reason":"ملخص عربي قصير لما تم إنجازه"}

قواعد صارمة:
- اختر الإحداثيات بدقة من العناصر المتاحة في الشاشة فقط ولا تخترع إحداثيات خارج أبعاد الشاشة.
- اكتب حقل reason باللغة العربية المختصرة والواضحة للمستخدم.
- إذا تحقق هدف المستخدم أو لا توجد خطوة مطلوبة أخرى، أعد action = "done".
- لا تكرر نفس الخطوة إذا لم تتغير الشاشة؛ جرّب التمرير أو الرجوع.
"""

    fun buildUserPrompt(
        goal: String,
        history: List<String>,
        snapshot: ScreenSnapshot
    ): String {
        val sb = StringBuilder()
        sb.appendLine("هدف المستخدم: $goal")
        sb.appendLine("أبعاد الشاشة: ${snapshot.screenWidth}x${snapshot.screenHeight}")
        sb.appendLine("التطبيق النشط: ${snapshot.packageName.ifBlank { "غير معروف" }}")
        sb.appendLine()
        sb.appendLine("سجل الخطوات السابقة:")
        if (history.isEmpty()) {
            sb.appendLine("- لا توجد خطوات سابقة بعد.")
        } else {
            history.takeLast(8).forEachIndexed { idx, line ->
                sb.appendLine("${idx + 1}. $line")
            }
        }
        sb.appendLine()
        sb.appendLine("عناصر الشاشة الحالية:")
        if (snapshot.nodes.isEmpty()) {
            sb.appendLine("- لم يتم العثور على عناصر مقروءة في الشاشة الحالية.")
        } else {
            snapshot.nodes.take(90).forEach { node ->
                val flags = buildList {
                    if (node.clickable) add("click")
                    if (node.editable) add("edit")
                    if (node.scrollable) add("scroll")
                }.joinToString(",")
                val label = when {
                    node.text.isNotBlank() && node.contentDesc.isNotBlank() ->
                        "${node.text} | ${node.contentDesc}"
                    node.text.isNotBlank() -> node.text
                    node.contentDesc.isNotBlank() -> node.contentDesc
                    else -> node.className.substringAfterLast('.')
                }.replace('\n', ' ').take(72)
                sb.appendLine("#${node.index} [${node.centerX},${node.centerY}] ($flags) \"$label\"")
            }
        }
        sb.appendLine()
        sb.appendLine("أعد كائن JSON للخطوة التالية فقط.")
        return sb.toString()
    }

    fun parseCommand(rawResponse: String, screenWidth: Int, screenHeight: Int): Result<AgentCommand> {
        val jsonText = extractFirstJsonObject(rawResponse)
            ?: return Result.failure(IllegalArgumentException("لم يُعد النموذج أمراً بصيغة JSON صالحة."))

        return runCatching {
            val obj = JSONObject(jsonText)
            val action = AgentActionType.fromJson(obj.optString("action"))
                ?: throw IllegalArgumentException("أمر غير معروف: ${obj.optString("action")}")

            val maxW = screenWidth.coerceAtLeast(100)
            val maxH = screenHeight.coerceAtLeast(100)

            AgentCommand(
                action = action,
                x = obj.optInt("x", maxW / 2).coerceIn(0, maxW),
                y = obj.optInt("y", maxH / 2).coerceIn(0, maxH),
                x2 = obj.optInt("x2", maxW / 2).coerceIn(0, maxW),
                y2 = obj.optInt("y2", maxH / 3).coerceIn(0, maxH),
                text = obj.optString("text", ""),
                reason = obj.optString("reason", "").ifBlank { action.labelAr }
            )
        }
    }

    private fun extractFirstJsonObject(text: String): String? {
        val cleaned = text
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('{')
        if (start < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until cleaned.length) {
            val ch = cleaned[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '{') depth++
                if (ch == '}') {
                    depth--
                    if (depth == 0) {
                        return cleaned.substring(start, i + 1)
                    }
                }
            }
        }
        return null
    }
}
