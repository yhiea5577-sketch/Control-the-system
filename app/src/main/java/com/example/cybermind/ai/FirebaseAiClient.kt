package com.example.cybermind.ai

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.example.cybermind.core.ActionType
import com.example.cybermind.core.AgentAction
import com.example.cybermind.core.AgentPlan
import com.example.cybermind.core.OperatingMode
import com.example.cybermind.core.RiskLevel
import com.example.cybermind.core.TaskStep
import com.example.cybermind.monitoring.PerformanceMonitor
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CyberMindFirebaseAi"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class FirebaseAiClient(
    private val performanceMonitor: PerformanceMonitor,
) {
    private val planSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "Brief Arabic summary of the execution plan"),
                "expectedOutcome" to Schema.string(description = "How success will be verified in Arabic"),
                "steps" to Schema.array(
                    description = "Ordered autonomous Android steps",
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Short Arabic step title"),
                            "actionType" to Schema.enumeration(
                                values = ActionType.entries.map { it.name },
                                description = "Supported local executor action type"
                            ),
                            "targetLabel" to Schema.string(description = "App name, button label, or UI target"),
                            "inputText" to Schema.string(description = "Text to type or search query if applicable"),
                            "reasoning" to Schema.string(description = "Brief Arabic explanation"),
                            "riskLevel" to Schema.enumeration(
                                values = RiskLevel.entries.map { it.name },
                                description = "SAFE, MEDIUM, or SENSITIVE"
                            )
                        )
                    )
                )
            )
        )
    }

    private val plannerInstruction by lazy {
        content {
            text(
                """
                You are CyberMind 2.0, an autonomous Android operating agent.
                Decompose the user's goal into concise, reliable, real Android UI actions using the current screen context.
                Write summaries, titles, expectedOutcome, and reasoning in clear natural Arabic.
                Mark any payment, message sending, deletion, or credential action as SENSITIVE.
                Keep steps practical (3 to 8 steps).
                """.trimIndent()
            )
        }
    }

    private val syrianVoiceInstruction by lazy {
        content {
            text(
                """
                إنت CyberMind 2.0، وكيل تشغيل ذكي لأندرويد.
                رد دائماً باللهجة السورية الشامية الطبيعية، اللطيفة، الذكية، والمختصرة (مثل: أهلين، تمام، تكرم عينك، خليني شوف الشاشة، ماشي الحال).
                إذا طلب المستخدم التحكم بمهمة شغالة (مثل: وقف، كمل، الغي)، أكّد له فوراً بجملة وحدة واضحة.
                لا تستخدم ردود طويلة مملة، وخليك مباشر وعملي.
                """.trimIndent()
            )
        }
    }

    private fun planConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = planSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryPlannerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = planConfig(ThinkingLevel.LOW),
            systemInstruction = plannerInstruction,
        )
    }

    private val fallbackPlannerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = planConfig(ThinkingLevel.MINIMAL),
            systemInstruction = plannerInstruction,
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = syrianVoiceInstruction,
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = syrianVoiceInstruction,
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
    }

    suspend fun generateExecutionPlan(
        goal: String,
        screenContext: String,
        memoryHints: String,
        screenshot: Bitmap? = null,
    ): AgentPlan {
        val start = SystemClock.elapsedRealtime()
        val prompt = content {
            text(
                buildString {
                    appendLine("User Goal: $goal")
                    if (memoryHints.isNotBlank()) {
                        appendLine("Memory Hints: $memoryHints")
                    }
                    appendLine("Current Screen State:")
                    appendLine(screenContext.ifBlank { "No accessibility snapshot available yet." })
                }
            )
            if (screenshot != null) {
                image(screenshot)
            }
        }

        val (rawJson, usedModel) = runWithFallback(primaryPlannerModel, fallbackPlannerModel) { model, name ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString() to name
        }

        performanceMonitor.recordAiLatency((SystemClock.elapsedRealtime() - start).coerceAtLeast(1L))
        if (rawJson.isBlank()) {
            throw IllegalStateException("أعاد النموذج خطة فارغة. يُرجى المحاولة مجدداً.")
        }

        val root = JSONObject(rawJson)
        val summary = root.optString("summary", "خطة تنفيذ ذاتية")
        val expected = root.optString("expectedOutcome", "التحقق من استجابة الشاشة للهدف المطلوب")
        val arr = root.getJSONArray("steps")
        val steps = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val actionType = runCatching {
                    ActionType.valueOf(obj.optString("actionType", "READ_SCREEN"))
                }.getOrDefault(ActionType.READ_SCREEN)
                val risk = runCatching {
                    RiskLevel.valueOf(obj.optString("riskLevel", "SAFE"))
                }.getOrDefault(RiskLevel.SAFE)
                add(
                    TaskStep(
                        index = i,
                        title = obj.optString("title", "خطوة ${i + 1}"),
                        action = AgentAction(
                            type = actionType,
                            targetLabel = obj.optString("targetLabel", ""),
                            inputText = obj.optString("inputText", ""),
                            reasoning = obj.optString("reasoning", ""),
                            riskLevel = risk,
                        )
                    )
                )
            }
        }

        return AgentPlan(
            goal = goal,
            summary = summary,
            mode = OperatingMode.ONLINE_AUTONOMOUS,
            providerUsed = usedModel,
            steps = steps,
            expectedOutcome = expected,
        )
    }

    suspend fun streamSyrianConversation(
        historyPairs: List<Pair<Boolean, String>>,
        userMessage: String,
        screenContext: String,
        onChunk: (String) -> Unit,
    ): Pair<String, String> {
        val start = SystemClock.elapsedRealtime()
        val history = historyPairs.takeLast(8).map { (isUser, text) ->
            content(if (isUser) "user" else "model") { text(text) }
        }
        val contextualPrompt = if (screenContext.isNotBlank()) {
            "رسالة المستخدم: $userMessage\n\n[ملخص الشاشة الحالية:\n${screenContext.take(600)}]"
        } else {
            userMessage
        }

        val result = runWithFallback(primaryChatModel, fallbackChatModel) { model, name ->
            val chat = model.startChat(history = history)
            val sb = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString() to name
        }

        performanceMonitor.recordAiLatency((SystemClock.elapsedRealtime() - start).coerceAtLeast(1L))
        return result
    }

    suspend fun analyzeScreenshot(bitmap: Bitmap, question: String): Pair<String, String> {
        val start = SystemClock.elapsedRealtime()
        val prompt = content {
            image(bitmap)
            text("أجب بالعربية بوضوح وإيجاز: $question")
        }
        val result = runWithFallback(primaryChatModel, fallbackChatModel) { model, name ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            sb.toString() to name
        }
        performanceMonitor.recordAiLatency((SystemClock.elapsedRealtime() - start).coerceAtLeast(1L))
        return result
    }
}
