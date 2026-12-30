package com.example.skyagent.ai

import com.example.skyagent.data.AgentCommand
import com.example.skyagent.data.ConnectionTestResult
import com.example.skyagent.data.ProviderConfig
import com.example.skyagent.data.ScreenSnapshot
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MultiProviderApiClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var activeCall: Call? = null

    fun cancelActiveRequest() {
        activeCall?.cancel()
        activeCall = null
    }

    suspend fun testConnection(config: ProviderConfig): ConnectionTestResult {
        if (config.apiKey.isBlank()) {
            return ConnectionTestResult.Failure("يرجى إدخال مفتاح API أولاً قبل فحص الاتصال.")
        }
        if (config.baseUrl.isBlank()) {
            return ConnectionTestResult.Failure("يرجى إدخال رابط المنصة (Base URL) الصحيح.")
        }

        val startTime = System.currentTimeMillis()
        return try {
            val reply = executeCompletion(
                config = config,
                systemPrompt = "أجب بجملة عربية قصيرة جداً تؤكد نجاح الاتصال.",
                userPrompt = "اختبار اتصال من تطبيق سكاي أجنت (SkyAgent). قل: الاتصال ناجح ومستعد."
            )
            val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
            ConnectionTestResult.Success(
                responseText = reply.trim().take(240).ifBlank { "استجابة ناجحة (محتوى فارغ)." },
                latencyMs = latency
            )
        } catch (e: Exception) {
            ConnectionTestResult.Failure(
                e.message ?: "تعذّر الاتصال بالمنصة. تحقّق من الرابط والمفتاح واتصال الإنترنت."
            )
        }
    }

    suspend fun requestNextAction(
        config: ProviderConfig,
        goal: String,
        history: List<String>,
        snapshot: ScreenSnapshot
    ): Result<AgentCommand> {
        if (config.apiKey.isBlank()) {
            return Result.failure(
                IllegalStateException("لا يوجد مفتاح API محفوظ. افتح تبويب «ربط API» وأدخل المفتاح.")
            )
        }
        return try {
            val userPrompt = AgentJsonParser.buildUserPrompt(goal, history, snapshot)
            val raw = executeCompletion(
                config = config,
                systemPrompt = AgentJsonParser.SYSTEM_PROMPT,
                userPrompt = userPrompt
            )
            AgentJsonParser.parseCommand(raw, snapshot.screenWidth, snapshot.screenHeight)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun executeCompletion(
        config: ProviderConfig,
        systemPrompt: String,
        userPrompt: String
    ): String {
        return if (config.preset.isGeminiNative) {
            executeGeminiRequest(config, systemPrompt, userPrompt)
        } else {
            executeOpenAiCompatibleRequest(config, systemPrompt, userPrompt)
        }
    }

    private suspend fun executeOpenAiCompatibleRequest(
        config: ProviderConfig,
        systemPrompt: String,
        userPrompt: String
    ): String {
        val url = normalizeOpenAiEndpoint(config.baseUrl)
        val payload = JSONObject().apply {
            put("model", config.modelName.trim().ifBlank { config.preset.defaultModel })
            put("temperature", 0.2)
            put(
                "messages",
                JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemPrompt))
                    put(JSONObject().put("role", "user").put("content", userPrompt))
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${config.apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val body = executeHttpCall(request)
        return parseOpenAiText(body)
    }

    private suspend fun executeGeminiRequest(
        config: ProviderConfig,
        systemPrompt: String,
        userPrompt: String
    ): String {
        val base = config.baseUrl.trim().trimEnd('/')
        val model = config.modelName.trim().ifBlank { config.preset.defaultModel }
        val encodedKey = URLEncoder.encode(config.apiKey.trim(), "UTF-8")
        val url = if (base.contains(":generateContent")) {
            if (base.contains("key=")) base else "$base?key=$encodedKey"
        } else {
            "$base/v1beta/models/$model:generateContent?key=$encodedKey"
        }

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.2)
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val body = executeHttpCall(request)
        return parseGeminiText(body)
    }

    private suspend fun executeHttpCall(request: Request): String =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            activeCall = call
            cont.invokeOnCancellation {
                call.cancel()
                if (activeCall == call) activeCall = null
            }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (activeCall == call) activeCall = null
                    if (cont.isActive) {
                        cont.resumeWithException(
                            IOException("فشل الاتصال بالخادم: ${e.localizedMessage ?: e.javaClass.simpleName}", e)
                        )
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (activeCall == call) activeCall = null
                        val responseBody = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            val snippet = extractErrorSnippet(responseBody)
                            val msg = "خطأ HTTP ${res.code}${if (snippet.isNotBlank()) ": $snippet" else ""}"
                            if (cont.isActive) {
                                cont.resumeWithException(IOException(msg))
                            }
                            return
                        }
                        if (cont.isActive) {
                            cont.resume(responseBody)
                        }
                    }
                }
            })
        }

    private fun normalizeOpenAiEndpoint(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return when {
            trimmed.endsWith("/chat/completions", ignoreCase = true) -> trimmed
            trimmed.endsWith("/v1", ignoreCase = true) -> "$trimmed/chat/completions"
            trimmed.endsWith("/v1beta", ignoreCase = true) -> "$trimmed/chat/completions"
            else -> "$trimmed/v1/chat/completions"
        }
    }

    private fun parseOpenAiText(body: String): String {
        val root = JSONObject(body)
        val choices = root.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
            val first = choices.getJSONObject(0)
            val message = first.optJSONObject("message")
            if (message != null) {
                val content = message.opt("content")
                if (content is String) return content
                if (content is JSONArray) {
                    return buildString {
                        for (i in 0 until content.length()) {
                            val part = content.optJSONObject(i)
                            if (part != null) append(part.optString("text", ""))
                        }
                    }
                }
            }
            val text = first.optString("text", "")
            if (text.isNotBlank()) return text
        }
        val direct = root.optString("response", "").ifBlank { root.optString("output", "") }
        if (direct.isNotBlank()) return direct
        throw IOException("لم يتضمن رد المنصة حقل choices[0].message.content المتوقع.")
    }

    private fun parseGeminiText(body: String): String {
        val root = JSONObject(body)
        val candidates = root.optJSONArray("candidates")
            ?: throw IOException("لم يُعد Gemini أي مرشّحات (candidates).")
        if (candidates.length() == 0) {
            throw IOException("رد Gemini فارغ (لا توجد مرشحات).")
        }
        val content = candidates.getJSONObject(0).optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        if (parts == null || parts.length() == 0) {
            throw IOException("لم يتضمن رد Gemini نصاً قابلاً للقراءة.")
        }
        return buildString {
            for (i in 0 until parts.length()) {
                append(parts.getJSONObject(i).optString("text", ""))
            }
        }
    }

    private fun extractErrorSnippet(body: String): String {
        if (body.isBlank()) return ""
        return try {
            val json = JSONObject(body)
            val errorObj = json.optJSONObject("error")
            val msg = errorObj?.optString("message").orEmpty()
                .ifBlank { json.optString("message").orEmpty() }
                .ifBlank { json.optString("detail").orEmpty() }
            msg.ifBlank { body.take(180) }.trim().take(200)
        } catch (_: Exception) {
            body.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim().take(180)
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
