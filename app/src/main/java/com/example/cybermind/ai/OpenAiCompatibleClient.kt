package com.example.cybermind.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class NexusAiProvider(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val requiresApiKey: Boolean,
) {
    GEMINI_FIREBASE("Gemini (Firebase AI)", "", "gemini-4-hydrogen", false),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat", true),
    OPENAI("OpenAI-Compatible", "https://api.openai.com/v1", "gpt-4o-mini", true),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini", true),
    CLAUDE("Anthropic Claude", "https://api.anthropic.com/v1", "claude-3-5-sonnet-latest", true),
    CUSTOM("Custom API Endpoint", "https://api.example.com/v1", "custom-model", true),
}

data class ProviderConfig(
    val activeProvider: NexusAiProvider = NexusAiProvider.GEMINI_FIREBASE,
    val baseUrl: String = NexusAiProvider.DEEPSEEK.defaultBaseUrl,
    val modelName: String = NexusAiProvider.DEEPSEEK.defaultModel,
    val apiKey: String = "",
    val allowAutoScreenshotUpload: Boolean = false, // Strictly FALSE by default (local-only privacy!)
)

/**
 * Multi-provider REST client supporting DeepSeek, OpenAI-compatible, OpenRouter, Anthropic Claude,
 * and Custom endpoints. Keys are encrypted via Android Keystore (SecureKeyStore).
 */
class OpenAiCompatibleClient(context: Context) {
    private val vault = SecureKeyStore(context)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    fun loadConfig(): ProviderConfig {
        val providerName = vault.getPlain("active_provider", NexusAiProvider.GEMINI_FIREBASE.name)
        val active = runCatching { NexusAiProvider.valueOf(providerName) }
            .getOrDefault(NexusAiProvider.GEMINI_FIREBASE)
        val defaultUrl = if (active.defaultBaseUrl.isNotBlank()) active.defaultBaseUrl else NexusAiProvider.DEEPSEEK.defaultBaseUrl
        val defaultModel = if (active.requiresApiKey) active.defaultModel else NexusAiProvider.DEEPSEEK.defaultModel
        return ProviderConfig(
            activeProvider = active,
            baseUrl = vault.getPlain("base_url_${active.name}", defaultUrl),
            modelName = vault.getPlain("model_name_${active.name}", defaultModel),
            apiKey = vault.getSecret("api_key_${active.name}"),
            allowAutoScreenshotUpload = vault.getPlain("allow_screenshot_upload", "false").toBoolean(),
        )
    }

    fun saveConfig(config: ProviderConfig) {
        vault.putPlain("active_provider", config.activeProvider.name)
        vault.putPlain("base_url_${config.activeProvider.name}", config.baseUrl.trim())
        vault.putPlain("model_name_${config.activeProvider.name}", config.modelName.trim())
        vault.putSecret("api_key_${config.activeProvider.name}", config.apiKey.trim())
        vault.putPlain("allow_screenshot_upload", config.allowAutoScreenshotUpload.toString())
    }

    fun loadProviderKey(provider: NexusAiProvider): String =
        vault.getSecret("api_key_${provider.name}")

    fun loadProviderBaseUrl(provider: NexusAiProvider): String =
        vault.getPlain("base_url_${provider.name}", provider.defaultBaseUrl)

    fun loadProviderModel(provider: NexusAiProvider): String =
        vault.getPlain("model_name_${provider.name}", provider.defaultModel)

    fun setActiveProvider(provider: NexusAiProvider) {
        vault.putPlain("active_provider", provider.name)
    }

    fun findFirstConfiguredExternalProvider(): NexusAiProvider? =
        NexusAiProvider.entries.firstOrNull { it.requiresApiKey && loadProviderKey(it).isNotBlank() }

    suspend fun chatCompletion(
        prompt: String,
        systemPrompt: String,
        overrideProvider: NexusAiProvider? = null,
    ): String = withContext(Dispatchers.IO) {
        val cfg = loadConfig()
        val target = overrideProvider ?: cfg.activeProvider
        val apiKey = loadProviderKey(target)
        val baseUrl = loadProviderBaseUrl(target).ifBlank { target.defaultBaseUrl }
        val modelName = loadProviderModel(target).ifBlank { target.defaultModel }

        if (apiKey.isBlank()) {
            throw IllegalStateException("أدخل مفتاح API لمزوّد ${target.displayName} داخل تبويب الإعدادات أولاً.")
        }

        if (target == NexusAiProvider.CLAUDE) {
            callClaudeMessages(baseUrl, apiKey, modelName, systemPrompt, prompt)
        } else {
            callOpenAiCompatible(baseUrl, apiKey, modelName, target, systemPrompt, prompt)
        }
    }

    private fun callOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        modelName: String,
        provider: NexusAiProvider,
        systemPrompt: String,
        prompt: String,
    ): String {
        val url = baseUrl.trimEnd('/') + "/chat/completions"
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            put(JSONObject().put("role", "user").put("content", prompt))
        }
        val bodyJson = JSONObject()
            .put("model", modelName)
            .put("messages", messages)
            .put("temperature", 0.35)

        val reqBuilder = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))

        if (provider == NexusAiProvider.OPENROUTER) {
            reqBuilder.addHeader("X-Title", "NEXUS AI Android")
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("خطأ ${provider.displayName} (${resp.code}): ${raw.take(180)}")
            }
            val json = JSONObject(raw)
            return json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }

    private fun callClaudeMessages(
        baseUrl: String,
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        prompt: String,
    ): String {
        val url = baseUrl.trimEnd('/') + "/messages"
        val bodyJson = JSONObject()
            .put("model", modelName)
            .put("max_tokens", 1024)
            .put("system", systemPrompt)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))

        val req = Request.Builder()
            .url(url)
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("خطأ Claude (${resp.code}): ${raw.take(180)}")
            }
            val json = JSONObject(raw)
            val contentArr = json.getJSONArray("content")
            return contentArr.getJSONObject(0).getString("text")
        }
    }
}

typealias ExternalProviderConfig = ProviderConfig
