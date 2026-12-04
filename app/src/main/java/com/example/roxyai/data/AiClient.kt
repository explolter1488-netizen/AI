package com.example.roxyai.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user", "assistant", "error"
    val content: String,
    val thought: String = "",
    val modelTag: String = "",
    val reasoningTag: String = ""
)

data class AiReplyResult(
    val content: String,
    val thought: String
)

data class ApiPreset(
    val name: String,
    val url: String,
    val model: String
)

/**
 * Display-only (fake) neural network models shown in Roxy's UI selector.
 * All requests are routed transparently through the real configured Gemini/API backend.
 */
data class DisplayModelOption(
    val id: String,
    val name: String,
    val vendor: String,
    val tagline: String,
    val badge: String
)

enum class ReasoningLevel(
    val id: String,
    val title: String,
    val description: String,
    val thinkingStatus: String,
    val promptInstruction: String,
    val showThoughtBlock: Boolean
) {
    FAST(
        id = "fast",
        title = "Быстрый",
        description = "Мгновенные и лаконичные ответы без лишних деталей",
        thinkingStatus = "Roxy отвечает...",
        promptInstruction = "Режим рассуждения: БЫСТРЫЙ. Отвечай максимально чётко, кратко и сразу по сути.",
        showThoughtBlock = false
    ),
    BALANCED(
        id = "balanced",
        title = "Средний",
        description = "Оптимальный баланс скорости, структуры и глубины",
        thinkingStatus = "Roxy думает...",
        promptInstruction = "Режим рассуждения: СРЕДНИЙ. Давай ясный, аккуратно структурированный и полезный ответ.",
        showThoughtBlock = false
    ),
    DEEP(
        id = "deep",
        title = "Глубокий",
        description = "Пошаговый анализ задачи с видимым ходом мыслей",
        thinkingStatus = "Roxy анализирует...",
        promptInstruction = "Режим рассуждения: ГЛУБОКИЙ. Сначала коротко и логично проанализируй задачу по шагам строго внутри тегов <thought>...</thought>, а затем после закрывающего тега </thought> дай подробный, взвешенный финальный ответ.",
        showThoughtBlock = true
    ),
    ULTRA(
        id = "ultra",
        title = "Ультра",
        description = "Максимальная глубина, проверка крайних случаев и разбор",
        thinkingStatus = "Roxy глубоко размышляет...",
        promptInstruction = "Режим рассуждения: УЛЬТРА. Проведи тщательный многосторонний анализ, проверь гипотезы и подводные камни строго внутри тегов <thought>...</thought>, а затем после </thought> дай исчерпывающий, экспертный финальный ответ.",
        showThoughtBlock = true
    );

    companion object {
        fun fromId(id: String?): ReasoningLevel =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

data class ApiSettings(
    val apiKey: String,
    val apiUrl: String,
    val realModel: String,
    val systemPrompt: String,
    val displayModelId: String,
    val reasoningLevelId: String
) {
    val displayModel: DisplayModelOption
        get() = AiRepository.displayModels.firstOrNull { it.id == displayModelId }
            ?: AiRepository.displayModels.first()

    val reasoningLevel: ReasoningLevel
        get() = ReasoningLevel.fromId(reasoningLevelId)
}

object AiRepository {
    private const val CONFIG_VERSION = 2

    const val DEFAULT_API_KEY = "AQ.Ab8RN6KAz0evj3fdpKt7m8nScKD_Qwnni7SpFziSIvCkwlgOcg"
    const val DEFAULT_URL = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
    const val DEFAULT_REAL_MODEL = "gemini-3.5-flash-lite"
    const val DEFAULT_SYSTEM_PROMPT = "Отвечай живо, понятно, по делу и дружелюбно."

    val displayModels = listOf(
        DisplayModelOption(
            id = "claude-3-7-sonnet",
            name = "Claude 3.7 Sonnet",
            vendor = "Anthropic",
            tagline = "Идеальный баланс, стиль и код",
            badge = "POPULAR"
        ),
        DisplayModelOption(
            id = "claude-opus-4",
            name = "Claude Opus 4",
            vendor = "Anthropic",
            tagline = "Флагманская глубина и креатив",
            badge = "PRO"
        ),
        DisplayModelOption(
            id = "gpt-4o",
            name = "GPT-4o",
            vendor = "OpenAI",
            tagline = "Универсальная модель на каждый день",
            badge = "FAST"
        ),
        DisplayModelOption(
            id = "openai-o3-pro",
            name = "o3-pro",
            vendor = "OpenAI",
            tagline = "Сложная логика и инженерия",
            badge = "MAX"
        ),
        DisplayModelOption(
            id = "deepseek-r1",
            name = "DeepSeek R1",
            vendor = "DeepSeek",
            tagline = "Мощный аналитик и математика",
            badge = "REASON"
        ),
        DisplayModelOption(
            id = "grok-3",
            name = "Grok 3",
            vendor = "xAI",
            tagline = "Нестандартные и смелые ответы",
            badge = "NEW"
        ),
        DisplayModelOption(
            id = "gemini-3-5-pro",
            name = "Gemini 3.5 Pro",
            vendor = "Google",
            tagline = "Высокая точность и длинный контекст",
            badge = "CORE"
        )
    )

    val backendPresets = listOf(
        ApiPreset(
            name = "Gemini Built-in",
            url = DEFAULT_URL,
            model = DEFAULT_REAL_MODEL
        ),
        ApiPreset(
            name = "OpenRouter",
            url = "https://openrouter.ai/api/v1/chat/completions",
            model = "meta-llama/llama-3.3-70b-instruct:free"
        ),
        ApiPreset(
            name = "DeepSeek",
            url = "https://api.deepseek.com/chat/completions",
            model = "deepseek-chat"
        ),
        ApiPreset(
            name = "Groq",
            url = "https://api.groq.com/openai/v1/chat/completions",
            model = "llama-3.3-70b-versatile"
        )
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun prefs(context: Context) =
        context.getSharedPreferences("roxy_ai_chat_prefs", Context.MODE_PRIVATE)

    fun defaultSettings(): ApiSettings = ApiSettings(
        apiKey = DEFAULT_API_KEY,
        apiUrl = DEFAULT_URL,
        realModel = DEFAULT_REAL_MODEL,
        systemPrompt = DEFAULT_SYSTEM_PROMPT,
        displayModelId = displayModels.first().id,
        reasoningLevelId = ReasoningLevel.BALANCED.id
    )

    fun loadSettings(context: Context): ApiSettings {
        val p = prefs(context)
        val savedVersion = p.getInt("config_version", 1)

        // Automatic migration for upgrades from v1.x: apply built-in key & updated Gemini model
        if (savedVersion < CONFIG_VERSION) {
            val migrated = ApiSettings(
                apiKey = DEFAULT_API_KEY,
                apiUrl = DEFAULT_URL,
                realModel = DEFAULT_REAL_MODEL,
                systemPrompt = p.getString("system_prompt", DEFAULT_SYSTEM_PROMPT) ?: DEFAULT_SYSTEM_PROMPT,
                displayModelId = p.getString("display_model_id", displayModels.first().id)
                    ?: displayModels.first().id,
                reasoningLevelId = p.getString("reasoning_level_id", ReasoningLevel.BALANCED.id)
                    ?: ReasoningLevel.BALANCED.id
            )
            saveSettings(context, migrated)
            return migrated
        }

        val rawKey = p.getString("api_key", DEFAULT_API_KEY).orEmpty().ifBlank { DEFAULT_API_KEY }
        val rawUrl = p.getString("api_url", DEFAULT_URL).orEmpty().ifBlank { DEFAULT_URL }
        val rawModel = p.getString("real_model", DEFAULT_REAL_MODEL).orEmpty().ifBlank { DEFAULT_REAL_MODEL }
        val safeModel = if (rawModel == "gemini-2.5-flash") DEFAULT_REAL_MODEL else rawModel

        return ApiSettings(
            apiKey = rawKey,
            apiUrl = rawUrl,
            realModel = safeModel,
            systemPrompt = p.getString("system_prompt", DEFAULT_SYSTEM_PROMPT) ?: DEFAULT_SYSTEM_PROMPT,
            displayModelId = p.getString("display_model_id", displayModels.first().id)
                ?: displayModels.first().id,
            reasoningLevelId = p.getString("reasoning_level_id", ReasoningLevel.BALANCED.id)
                ?: ReasoningLevel.BALANCED.id
        )
    }

    fun saveSettings(context: Context, settings: ApiSettings) {
        prefs(context).edit()
            .putInt("config_version", CONFIG_VERSION)
            .putString("api_key", settings.apiKey.trim().ifBlank { DEFAULT_API_KEY })
            .putString("api_url", settings.apiUrl.trim().ifBlank { DEFAULT_URL })
            .putString("real_model", settings.realModel.trim().ifBlank { DEFAULT_REAL_MODEL })
            .putString("system_prompt", settings.systemPrompt.trim())
            .putString("display_model_id", settings.displayModelId)
            .putString("reasoning_level_id", settings.reasoningLevelId)
            .apply()
    }

    fun loadMessages(context: Context): List<ChatMessage> {
        val raw = prefs(context).getString("chat_history", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        ChatMessage(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            role = obj.getString("role"),
                            content = obj.getString("content"),
                            thought = obj.optString("thought", ""),
                            modelTag = obj.optString("modelTag", ""),
                            reasoningTag = obj.optString("reasoningTag", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMessages(context: Context, messages: List<ChatMessage>) {
        val array = JSONArray()
        messages.takeLast(60).forEach { msg ->
            if (msg.role == "user" || msg.role == "assistant") {
                array.put(
                    JSONObject().apply {
                        put("id", msg.id)
                        put("role", msg.role)
                        put("content", msg.content)
                        put("thought", msg.thought)
                        put("modelTag", msg.modelTag)
                        put("reasoningTag", msg.reasoningTag)
                    }
                )
            }
        }
        prefs(context).edit().putString("chat_history", array.toString()).apply()
    }

    private fun buildSystemPrompt(settings: ApiSettings): String {
        val parts = mutableListOf(
            "Тебя зовут Roxy. Ты — стильный, умный и современный ИИ-ассистент. Если тебя спрашивают, кто ты или как тебя зовут, всегда отвечай, что ты Roxy.",
            settings.reasoningLevel.promptInstruction
        )
        if (settings.systemPrompt.isNotBlank()) {
            parts.add(settings.systemPrompt)
        }
        return parts.joinToString("\n\n")
    }

    private fun parseReply(rawText: String, expectThought: Boolean): AiReplyResult {
        val trimmed = rawText.trim()
        if (!expectThought) {
            return AiReplyResult(content = trimmed, thought = "")
        }

        val startTag = "<thought>"
        val endTag = "</thought>"
        val startIdx = trimmed.indexOf(startTag, ignoreCase = true)
        val endIdx = trimmed.indexOf(endTag, ignoreCase = true)

        if (startIdx != -1 && endIdx > startIdx) {
            val thoughtText = trimmed.substring(startIdx + startTag.length, endIdx).trim()
            val before = trimmed.substring(0, startIdx).trim()
            val after = trimmed.substring(endIdx + endTag.length).trim()
            val finalAnswer = listOf(before, after).filter { it.isNotBlank() }.joinToString("\n\n")
            if (finalAnswer.isNotBlank()) {
                return AiReplyResult(content = finalAnswer, thought = thoughtText)
            }
        }

        return AiReplyResult(
            content = trimmed.replace(startTag, "", ignoreCase = true)
                .replace(endTag, "", ignoreCase = true)
                .trim(),
            thought = ""
        )
    }

    private fun extractErrorMessage(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Пустой ответ от сервера"
        try {
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                if (arr.length() > 0) {
                    val msg = arr.getJSONObject(0).optJSONObject("error")?.optString("message").orEmpty()
                    if (msg.isNotBlank()) return msg
                }
            } else if (trimmed.startsWith("{")) {
                val obj = JSONObject(trimmed)
                val nested = obj.optJSONObject("error")?.optString("message").orEmpty()
                if (nested.isNotBlank()) return nested
                val direct = obj.optString("message").orEmpty()
                if (direct.isNotBlank()) return direct
            }
        } catch (_: Exception) {
            // Fall through to raw snippet
        }
        return trimmed.take(260)
    }

    /**
     * Fallback for Vertex AI Express keys (AQ.*) if the AI Studio OpenAI endpoint rejects them.
     */
    private fun callVertexGemini(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>
    ): String {
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val cleanModel = model.removePrefix("models/")
        val url = "https://aiplatform.googleapis.com/v1/publishers/google/models/$cleanModel:generateContent?key=$encodedKey"

        val contents = JSONArray()
        history.takeLast(30).forEach { msg ->
            if (msg.role == "user" || msg.role == "assistant") {
                val roleName = if (msg.role == "assistant") "model" else "user"
                contents.put(
                    JSONObject().apply {
                        put("role", roleName)
                        put(
                            "parts",
                            JSONArray().put(
                                JSONObject().apply { put("text", msg.content) }
                            )
                        )
                    }
                )
            }
        }

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().apply {
                    put(
                        "parts",
                        JSONArray().put(
                            JSONObject().apply { put("text", systemPrompt) }
                        )
                    )
                }
            )
            put("contents", contents)
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw RuntimeException("HTTP ${response.code}: ${extractErrorMessage(raw)}")
            }
            val json = JSONObject(raw)
            val parts = json.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")

            buildString {
                for (i in 0 until parts.length()) {
                    val partText = parts.getJSONObject(i).optString("text", "")
                    if (partText.isNotEmpty()) append(partText)
                }
            }.trim()
        }
    }

    /**
     * Always routes requests through settings.apiUrl & settings.realModel (default: Gemini 3.5 Flash Lite),
     * regardless of which display model is selected in the UI.
     */
    suspend fun askRoxy(
        settings: ApiSettings,
        history: List<ChatMessage>
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val systemPrompt = buildSystemPrompt(settings)

        // If using default Gemini endpoint with a Vertex Express key (AQ.*), try Vertex Express directly first,
        // and fallback to AI Studio OpenAI-compatible endpoint if needed.
        val isGoogleEndpoint = settings.apiUrl.contains("generativelanguage.googleapis.com") ||
            settings.apiUrl.contains("aiplatform.googleapis.com")

        if (isGoogleEndpoint && settings.apiKey.startsWith("AQ.")) {
            try {
                val replyText = callVertexGemini(
                    apiKey = settings.apiKey,
                    model = settings.realModel,
                    systemPrompt = systemPrompt,
                    history = history
                )
                if (replyText.isNotBlank()) {
                    return@withContext parseReply(replyText, settings.reasoningLevel.showThoughtBlock)
                }
            } catch (_: Exception) {
                // Fall back to OpenAI-compatible Gemini endpoint below
            }
        }

        val messagesArray = JSONArray()
        messagesArray.put(
            JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
        )

        history.takeLast(30).forEach { msg ->
            if (msg.role == "user" || msg.role == "assistant") {
                messagesArray.put(
                    JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    }
                )
            }
        }

        val payload = JSONObject().apply {
            put("model", settings.realModel)
            put("messages", messagesArray)
        }

        val request = Request.Builder()
            .url(settings.apiUrl)
            .addHeader("Authorization", "Bearer ${settings.apiKey}")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw RuntimeException("HTTP ${response.code}: ${extractErrorMessage(raw)}")
            }

            val json = JSONObject(raw)
            val replyText = json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()

            parseReply(replyText, settings.reasoningLevel.showThoughtBlock)
        }
    }
}
