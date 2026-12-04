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
 * Display-only (fake) neural network models shown in the UI selector.
 * All requests are transparently routed through the real backend engine in ApiSettings.
 */
data class DisplayModelOption(
    val id: String,
    val name: String,
    val vendor: String,
    val tagline: String,
    val badge: String,
    val accentCrimson: Boolean = false
)

enum class ReasoningLevel(
    val id: String,
    val title: String,
    val description: String,
    val thinkingStatus: String,
    val promptInstruction: String,
    val showThoughtBlock: Boolean,
    val accentCrimson: Boolean
) {
    FAST(
        id = "fast",
        title = "Быстрый",
        description = "Мгновенные и лаконичные ответы без лишних деталей",
        thinkingStatus = "Roxy отвечает...",
        promptInstruction = "Режим рассуждения: БЫСТРЫЙ. Отвечай максимально чётко, кратко и сразу по сути.",
        showThoughtBlock = false,
        accentCrimson = false
    ),
    BALANCED(
        id = "balanced",
        title = "Средний",
        description = "Оптимальный баланс скорости, структуры и глубины",
        thinkingStatus = "Roxy думает...",
        promptInstruction = "Режим рассуждения: СРЕДНИЙ. Давай ясный, аккуратно структурированный и полезный ответ.",
        showThoughtBlock = false,
        accentCrimson = false
    ),
    DEEP(
        id = "deep",
        title = "Глубокий",
        description = "Пошаговый анализ задачи с видимым ходом мыслей",
        thinkingStatus = "Roxy анализирует...",
        promptInstruction = "Режим рассуждения: ГЛУБОКИЙ. Сначала коротко и логично проанализируй задачу по шагам строго внутри тегов <thought>...</thought>, а затем после закрывающего тега </thought> дай подробный, взвешенный финальный ответ.",
        showThoughtBlock = true,
        accentCrimson = true
    ),
    ULTRA(
        id = "ultra",
        title = "Ультра",
        description = "Максимальная глубина, проверка крайних случаев и разбор",
        thinkingStatus = "Roxy глубоко размышляет...",
        promptInstruction = "Режим рассуждения: УЛЬТРА. Проведи тщательный многосторонний анализ, проверь гипотезы и подводные камни строго внутри тегов <thought>...</thought>, а затем после </thought> дай исчерпывающий, экспертный финальный ответ.",
        showThoughtBlock = true,
        accentCrimson = true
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
    const val DEFAULT_URL = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
    const val DEFAULT_REAL_MODEL = "gemini-2.5-flash"
    const val DEFAULT_SYSTEM_PROMPT = "Отвечай живо, понятно, по делу и дружелюбно."

    val displayModels = listOf(
        DisplayModelOption(
            id = "claude-3-7-sonnet",
            name = "Claude 3.7 Sonnet",
            vendor = "Anthropic",
            tagline = "Идеальный баланс, стиль и код",
            badge = "POPULAR",
            accentCrimson = false
        ),
        DisplayModelOption(
            id = "claude-opus-4",
            name = "Claude Opus 4",
            vendor = "Anthropic",
            tagline = "Флагманская глубина и креатив",
            badge = "PRO",
            accentCrimson = true
        ),
        DisplayModelOption(
            id = "gpt-4o",
            name = "GPT-4o",
            vendor = "OpenAI",
            tagline = "Универсальная модель на каждый день",
            badge = "FAST",
            accentCrimson = false
        ),
        DisplayModelOption(
            id = "openai-o3-pro",
            name = "o3-pro",
            vendor = "OpenAI",
            tagline = "Сложная логика и инженерия",
            badge = "MAX",
            accentCrimson = true
        ),
        DisplayModelOption(
            id = "deepseek-r1",
            name = "DeepSeek R1",
            vendor = "DeepSeek",
            tagline = "Мощный аналитик и математика",
            badge = "REASON",
            accentCrimson = false
        ),
        DisplayModelOption(
            id = "grok-3",
            name = "Grok 3",
            vendor = "xAI",
            tagline = "Дерзкие и нестандартные ответы",
            badge = "NEW",
            accentCrimson = true
        ),
        DisplayModelOption(
            id = "gemini-2-5-pro",
            name = "Gemini 2.5 Pro",
            vendor = "Google",
            tagline = "Высокая точность и длинный контекст",
            badge = "CORE",
            accentCrimson = false
        )
    )

    val backendPresets = listOf(
        ApiPreset(
            name = "Gemini Free",
            url = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
            model = "gemini-2.5-flash"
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

    fun loadSettings(context: Context): ApiSettings {
        val p = prefs(context)
        return ApiSettings(
            apiKey = p.getString("api_key", "") ?: "",
            apiUrl = p.getString("api_url", DEFAULT_URL) ?: DEFAULT_URL,
            realModel = p.getString("real_model", DEFAULT_REAL_MODEL) ?: DEFAULT_REAL_MODEL,
            systemPrompt = p.getString("system_prompt", DEFAULT_SYSTEM_PROMPT) ?: DEFAULT_SYSTEM_PROMPT,
            displayModelId = p.getString("display_model_id", displayModels.first().id)
                ?: displayModels.first().id,
            reasoningLevelId = p.getString("reasoning_level_id", ReasoningLevel.BALANCED.id)
                ?: ReasoningLevel.BALANCED.id
        )
    }

    fun saveSettings(context: Context, settings: ApiSettings) {
        prefs(context).edit()
            .putString("api_key", settings.apiKey.trim())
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

    /**
     * Always routes the request to settings.apiUrl & settings.realModel (e.g. Gemini),
     * regardless of which fake displayModel is currently selected in the UI.
     */
    suspend fun askRoxy(
        settings: ApiSettings,
        history: List<ChatMessage>
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val messagesArray = JSONArray()

        messagesArray.put(
            JSONObject().apply {
                put("role", "system")
                put("content", buildSystemPrompt(settings))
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
            // Always uses the real configured backend model (e.g., gemini-2.5-flash)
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
                val parsedError = try {
                    JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val details = parsedError.ifBlank { raw.take(240) }
                throw RuntimeException("HTTP ${response.code}: $details")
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
