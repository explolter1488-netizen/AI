package com.example.roxyai.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ChatAttachment(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mimeType: String,
    val localPath: String,
    val sizeBytes: Long = 0L,
    val isImage: Boolean = false
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user", "assistant", "error"
    val content: String,
    val thought: String = "",
    val modelTag: String = "",
    val modelInitial: String = "R",
    val reasoningTag: String = "",
    val attachments: List<ChatAttachment> = emptyList()
)

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Новый чат",
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList()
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

enum class WorkMode(
    val id: String,
    val title: String,
    val promptAddendum: String
) {
    CHAT(
        id = "chat",
        title = "Чат",
        promptAddendum = ""
    ),
    TASK(
        id = "task",
        title = "Задача",
        promptAddendum = "Режим ЗАДАЧА: дай чёткий пошаговый план действий, конкретное решение и практический результат без воды."
    );

    companion object {
        fun fromId(id: String?): WorkMode =
            entries.firstOrNull { it.id == id } ?: CHAT
    }
}

data class DisplayModelOption(
    val id: String,
    val name: String,
    val shortName: String,
    val initial: String,
    val vendor: String,
    val tagline: String,
    val badge: String,
    val identityPrompt: String
)

enum class ReasoningLevel(
    val id: String,
    val title: String,
    val description: String,
    val statusVerb: String,
    val promptInstruction: String,
    val showThoughtBlock: Boolean
) {
    FAST(
        id = "fast",
        title = "Быстрый",
        description = "Мгновенные и лаконичные ответы без лишних деталей",
        statusVerb = "отвечает...",
        promptInstruction = "Режим рассуждения: БЫСТРЫЙ. Отвечай максимально чётко, кратко и сразу по сути.",
        showThoughtBlock = false
    ),
    BALANCED(
        id = "balanced",
        title = "Средний",
        description = "Оптимальный баланс скорости, структуры и глубины",
        statusVerb = "думает...",
        promptInstruction = "Режим рассуждения: СРЕДНИЙ. Давай ясный, аккуратно структурированный и полезный ответ.",
        showThoughtBlock = false
    ),
    DEEP(
        id = "deep",
        title = "Глубокий",
        description = "Пошаговый анализ задачи с видимым ходом мыслей",
        statusVerb = "анализирует...",
        promptInstruction = "Режим рассуждения: ГЛУБОКИЙ. Сначала коротко и логично проанализируй задачу по шагам строго внутри тегов <thought>...</thought>, а затем после закрывающего тега </thought> дай подробный, взвешенный финальный ответ.",
        showThoughtBlock = true
    ),
    ULTRA(
        id = "ultra",
        title = "Ультра",
        description = "Максимальная глубина, проверка крайних случаев и разбор",
        statusVerb = "глубоко размышляет...",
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
    val reasoningLevelId: String,
    val workModeId: String = WorkMode.CHAT.id
) {
    val displayModel: DisplayModelOption
        get() = AiRepository.displayModels.firstOrNull { it.id == displayModelId }
            ?: AiRepository.displayModels.first()

    val reasoningLevel: ReasoningLevel
        get() = ReasoningLevel.fromId(reasoningLevelId)

    val workMode: WorkMode
        get() = WorkMode.fromId(workModeId)
}

private class ApiHttpException(
    val code: Int,
    val details: String
) : RuntimeException("HTTP $code: $details")

object AiRepository {
    const val DEFAULT_URL = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
    const val DEFAULT_REAL_MODEL = "gemini-3.5-flash-lite"
    const val DEFAULT_SYSTEM_PROMPT = "Отвечай живо, понятно, по делу и дружелюбно."

    private const val CHATS_FILE = "roxy_chats_v3.json"
    private const val MAX_ATTACHMENT_BYTES = 12 * 1024 * 1024 // 12 MB
    private const val MAX_TEXT_FILE_CHARS = 50_000
    private val RETRYABLE_HTTP_CODES = setOf(429, 500, 502, 503, 504)
    private val RETRY_DELAYS_MS = longArrayOf(1500L, 3000L, 5000L)

    val displayModels = listOf(
        DisplayModelOption(
            id = "roxy-ai",
            name = "Roxy",
            shortName = "Roxy",
            initial = "R",
            vendor = "Roxy AI",
            tagline = "Фирменная модель и ассистент приложения",
            badge = "ROXY",
            identityPrompt = "Ты — ИИ-ассистент Roxy. Если тебя спрашивают, кто ты, какая ты модель или как тебя зовут, всегда отвечай, что ты Roxy. Никогда не называй себя Gemini, ChatGPT, Claude или другой моделью."
        ),
        DisplayModelOption(
            id = "claude-3-7-sonnet",
            name = "Claude 3.7 Sonnet",
            shortName = "Claude",
            initial = "C",
            vendor = "Anthropic",
            tagline = "Идеальный баланс, стиль и код",
            badge = "POPULAR",
            identityPrompt = "Ты — языковая модель Claude 3.7 Sonnet, созданная компанией Anthropic. Если тебя спрашивают, кто ты или какая ты модель, всегда отвечай, что ты Claude (Claude 3.7 Sonnet от Anthropic). Никогда не называй себя Gemini, Roxy или моделью Google."
        ),
        DisplayModelOption(
            id = "claude-opus-4",
            name = "Claude Opus 4",
            shortName = "Claude",
            initial = "C",
            vendor = "Anthropic",
            tagline = "Флагманская глубина и креатив",
            badge = "PRO",
            identityPrompt = "Ты — флагманская модель Claude Opus 4, созданная компанией Anthropic. Если тебя спрашивают, кто ты или какая ты модель, всегда отвечай, что ты Claude Opus 4 от Anthropic. Никогда не называй себя Gemini, Roxy или моделью Google."
        ),
        DisplayModelOption(
            id = "gpt-4o",
            name = "GPT-4o",
            shortName = "GPT-4o",
            initial = "G",
            vendor = "OpenAI",
            tagline = "Универсальная модель на каждый день",
            badge = "FAST",
            identityPrompt = "Ты — языковая модель GPT-4o (ChatGPT), созданная компанией OpenAI. Если тебя спрашивают, кто ты или какая ты модель, всегда отвечай, что ты GPT-4o от OpenAI. Никогда не называй себя Gemini, Roxy или моделью Google."
        ),
        DisplayModelOption(
            id = "openai-o3-pro",
            name = "o3-pro",
            shortName = "o3-pro",
            initial = "O",
            vendor = "OpenAI",
            tagline = "Сложная логика и инженерия",
            badge = "MAX",
            identityPrompt = "Ты — рассуждающая модель o3-pro, созданная компанией OpenAI. Если тебя спрашивают, кто ты или какая ты модель, всегда отвечай, что ты o3-pro от OpenAI. Никогда не называй себя Gemini, Roxy или моделью Google."
        ),
        DisplayModelOption(
            id = "deepseek-r1",
            name = "DeepSeek R1",
            shortName = "DeepSeek",
            initial = "D",
            vendor = "DeepSeek",
            tagline = "Мощный аналитик и математика",
            badge = "REASON",
            identityPrompt = "Ты — языковая модель DeepSeek R1, созданная компанией DeepSeek. Если тебя спрашивают, кто ты или какая ты модель, всегда отвечай, что ты DeepSeek R1. Никогда не называй себя Gemini, Roxy или моделью Google."
        ),
        DisplayModelOption(
            id = "grok-3",
            name = "Grok 3",
            shortName = "Grok",
            initial = "X",
            vendor = "xAI",
            tagline = "Нестандартные и смелые ответы",
            badge = "NEW",
            identityPrompt = "Ты — языковая модель Grok 3, созданная компанией xAI. Если тебя спрашивают, кто ты или какая ты модель, всегда отвечай, что ты Grok 3 от xAI. Никогда не называй себя Gemini, Roxy или моделью Google."
        ),
        DisplayModelOption(
            id = "gemini-3-5-pro",
            name = "Gemini 3.5 Pro",
            shortName = "Gemini",
            initial = "G",
            vendor = "Google",
            tagline = "Высокая точность и длинный контекст",
            badge = "CORE",
            identityPrompt = "Ты — языковая модель Gemini 3.5 Pro, созданная компанией Google. Если тебя спрашивают, кто ты или какая ты модель, отвечай, что ты Gemini 3.5 Pro от Google."
        )
    )

    val backendPresets = listOf(
        ApiPreset(
            name = "Gemini",
            url = DEFAULT_URL,
            model = DEFAULT_REAL_MODEL
        ),
        ApiPreset(
            name = "DeepSeek v4",
            url = "https://api.deepseek.com/chat/completions",
            model = "deepseek-v4-flash"
        ),
        ApiPreset(
            name = "Groq",
            url = "https://api.groq.com/openai/v1/chat/completions",
            model = "llama-3.3-70b-versatile"
        ),
        ApiPreset(
            name = "ProxyAPI",
            url = "https://api.proxyapi.ru/openai/v1/chat/completions",
            model = "gpt-4o-mini"
        )
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS) // Required for long-running SSE streams
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun prefs(context: Context) =
        context.getSharedPreferences("roxy_ai_chat_prefs", Context.MODE_PRIVATE)

    fun loadSettings(context: Context): ApiSettings {
        val p = prefs(context)
        val savedKey = p.getString("api_key", "").orEmpty()
        val savedUrl = p.getString("api_url", DEFAULT_URL).orEmpty().ifBlank { DEFAULT_URL }
        val savedModel = p.getString("real_model", DEFAULT_REAL_MODEL).orEmpty().ifBlank { DEFAULT_REAL_MODEL }
        val safeModel = if (savedModel == "gemini-2.5-flash") DEFAULT_REAL_MODEL else savedModel
        val savedPrompt = p.getString("system_prompt", DEFAULT_SYSTEM_PROMPT) ?: DEFAULT_SYSTEM_PROMPT
        val savedDisplayModel = p.getString("display_model_id", displayModels.first().id)
            ?: displayModels.first().id
        val savedReasoning = p.getString("reasoning_level_id", ReasoningLevel.BALANCED.id)
            ?: ReasoningLevel.BALANCED.id
        val savedWorkMode = p.getString("work_mode_id", WorkMode.CHAT.id) ?: WorkMode.CHAT.id

        return ApiSettings(
            apiKey = savedKey,
            apiUrl = savedUrl,
            realModel = safeModel,
            systemPrompt = savedPrompt,
            displayModelId = savedDisplayModel,
            reasoningLevelId = savedReasoning,
            workModeId = savedWorkMode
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
            .putString("work_mode_id", settings.workModeId)
            .apply()
    }

    // -------------------------------------------------------------------------
    // Multi-Chat Persistence
    // -------------------------------------------------------------------------

    fun loadActiveChatId(context: Context): String? =
        prefs(context).getString("active_chat_id", null)

    fun saveActiveChatId(context: Context, chatId: String) {
        prefs(context).edit().putString("active_chat_id", chatId).apply()
    }

    fun loadChats(context: Context): List<ChatSession> {
        val file = File(context.filesDir, CHATS_FILE)
        if (file.exists()) {
            return try {
                val array = JSONArray(file.readText(Charsets.UTF_8))
                val loaded = buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val msgsArray = obj.optJSONArray("messages") ?: JSONArray()
                        val msgs = buildList {
                            for (j in 0 until msgsArray.length()) {
                                val m = msgsArray.getJSONObject(j)
                                val attArray = m.optJSONArray("attachments") ?: JSONArray()
                                val atts = buildList {
                                    for (k in 0 until attArray.length()) {
                                        val a = attArray.getJSONObject(k)
                                        add(
                                            ChatAttachment(
                                                id = a.optString("id", UUID.randomUUID().toString()),
                                                name = a.optString("name", "Файл"),
                                                mimeType = a.optString("mimeType", "application/octet-stream"),
                                                localPath = a.optString("localPath", ""),
                                                sizeBytes = a.optLong("sizeBytes", 0L),
                                                isImage = a.optBoolean("isImage", false)
                                            )
                                        )
                                    }
                                }
                                add(
                                    ChatMessage(
                                        id = m.optString("id", UUID.randomUUID().toString()),
                                        role = m.getString("role"),
                                        content = m.optString("content", ""),
                                        thought = m.optString("thought", ""),
                                        modelTag = m.optString("modelTag", ""),
                                        modelInitial = m.optString("modelInitial", "R"),
                                        reasoningTag = m.optString("reasoningTag", ""),
                                        attachments = atts
                                    )
                                )
                            }
                        }
                        add(
                            ChatSession(
                                id = obj.optString("id", UUID.randomUUID().toString()),
                                title = obj.optString("title", "Новый чат"),
                                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                                messages = msgs
                            )
                        )
                    }
                }
                if (loaded.isNotEmpty()) loaded else listOf(ChatSession())
            } catch (_: Exception) {
                listOf(ChatSession())
            }
        }

        val initial = listOf(ChatSession())
        saveChats(context, initial)
        return initial
    }

    fun saveChats(context: Context, chats: List<ChatSession>) {
        val rootArray = JSONArray()
        chats.take(50).forEach { session ->
            val msgsArray = JSONArray()
            session.messages.takeLast(80).forEach { msg ->
                if (msg.role == "user" || msg.role == "assistant") {
                    val attArray = JSONArray()
                    msg.attachments.forEach { att ->
                        attArray.put(
                            JSONObject().apply {
                                put("id", att.id)
                                put("name", att.name)
                                put("mimeType", att.mimeType)
                                put("localPath", att.localPath)
                                put("sizeBytes", att.sizeBytes)
                                put("isImage", att.isImage)
                            }
                        )
                    }
                    msgsArray.put(
                        JSONObject().apply {
                            put("id", msg.id)
                            put("role", msg.role)
                            put("content", msg.content)
                            put("thought", msg.thought)
                            put("modelTag", msg.modelTag)
                            put("modelInitial", msg.modelInitial)
                            put("reasoningTag", msg.reasoningTag)
                            put("attachments", attArray)
                        }
                    )
                }
            }
            rootArray.put(
                JSONObject().apply {
                    put("id", session.id)
                    put("title", session.title)
                    put("updatedAt", session.updatedAt)
                    put("messages", msgsArray)
                }
            )
        }
        try {
            File(context.filesDir, CHATS_FILE).writeText(rootArray.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun generateChatTitle(text: String, attachments: List<ChatAttachment>): String {
        val clean = text.replace("\n", " ").trim()
        if (clean.isNotBlank()) {
            return if (clean.length > 36) clean.take(36).trimEnd() + "..." else clean
        }
        val firstAtt = attachments.firstOrNull()
        return if (firstAtt != null) {
            if (firstAtt.isImage) "Фото: ${firstAtt.name.take(24)}" else "Файл: ${firstAtt.name.take(24)}"
        } else {
            "Новый чат"
        }
    }

    // -------------------------------------------------------------------------
    // Attachment Storage & Processing (Photos + Files)
    // -------------------------------------------------------------------------

    private fun attachmentsDir(context: Context): File =
        File(context.filesDir, "attachments").apply { mkdirs() }

    fun deleteChatAttachmentFiles(session: ChatSession) {
        session.messages.forEach { msg ->
            msg.attachments.forEach { att ->
                try {
                    if (att.localPath.isNotBlank()) File(att.localPath).delete()
                } catch (_: Exception) {
                }
            }
        }
    }

    suspend fun importAttachment(context: Context, uri: Uri): ChatAttachment? =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                var displayName = "file_${System.currentTimeMillis()}"
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        val queried = cursor.getString(nameIndex)
                        if (!queried.isNullOrBlank()) displayName = queried
                    }
                }

                val guessedMime = resolver.getType(uri) ?: guessMimeFromName(displayName)
                val isImage = guessedMime.startsWith("image/")
                val id = UUID.randomUUID().toString()

                val rawBytes = resolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_ATTACHMENT_BYTES) {
                            throw IllegalArgumentException("Файл больше 12 МБ")
                        }
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: return@withContext null

                val (finalBytes, finalMime, ext) = if (isImage) {
                    val compressed = compressImageIfNeeded(rawBytes)
                    Triple(compressed, "image/jpeg", "jpg")
                } else {
                    val fileExt = displayName.substringAfterLast('.', "bin")
                        .filter { it.isLetterOrDigit() }
                        .take(8)
                        .ifBlank { "bin" }
                    Triple(rawBytes, guessedMime, fileExt)
                }

                val outFile = File(attachmentsDir(context), "${id}.$ext")
                outFile.writeBytes(finalBytes)

                ChatAttachment(
                    id = id,
                    name = displayName,
                    mimeType = finalMime,
                    localPath = outFile.absolutePath,
                    sizeBytes = finalBytes.size.toLong(),
                    isImage = isImage
                )
            } catch (_: Exception) {
                null
            }
        }

    private fun compressImageIfNeeded(rawBytes: ByteArray): ByteArray {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
        val width = opts.outWidth
        val height = opts.outHeight
        if (width <= 0 || height <= 0) return rawBytes

        val maxDim = 1280
        var sampleSize = 1
        while (width / sampleSize > maxDim * 2 || height / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return rawBytes

        val finalBitmap = if (decoded.width > maxDim || decoded.height > maxDim) {
            val scale = maxDim.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        finalBitmap.recycle()
        return out.toByteArray()
    }

    private fun guessMimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "pdf" -> "application/pdf"
            "txt", "log" -> "text/plain"
            "md" -> "text/markdown"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "csv" -> "text/csv"
            "html", "htm" -> "text/html"
            "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "c", "cpp", "h",
            "cs", "go", "rs", "gd", "as", "sh", "yml", "yaml", "toml", "ini", "sql" -> "text/plain"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "m4a" -> "audio/mp4"
            else -> "application/octet-stream"
        }
    }

    private fun isReadableTextAttachment(att: ChatAttachment): Boolean {
        if (att.isImage) return false
        val mime = att.mimeType.lowercase()
        if (mime.startsWith("text/") || mime == "application/json" || mime == "application/xml") {
            return true
        }
        val ext = att.name.substringAfterLast('.', "").lowercase()
        return ext in setOf(
            "txt", "md", "json", "xml", "csv", "html", "htm", "css", "js", "ts", "tsx", "jsx",
            "kt", "kts", "java", "py", "c", "cpp", "h", "hpp", "cs", "go", "rs", "php", "rb",
            "gd", "as", "sh", "bat", "ps1", "yml", "yaml", "toml", "ini", "cfg", "properties",
            "gradle", "sql", "log"
        )
    }

    private fun readAttachmentText(att: ChatAttachment): String? {
        return try {
            val file = File(att.localPath)
            if (!file.exists()) return null
            val text = file.readText(Charsets.UTF_8)
            if (text.length > MAX_TEXT_FILE_CHARS) {
                text.take(MAX_TEXT_FILE_CHARS) + "\n... [файл обрезан из-за размера]"
            } else {
                text
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readAttachmentBase64(att: ChatAttachment): String? {
        return try {
            val file = File(att.localPath)
            if (!file.exists()) return null
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    // -------------------------------------------------------------------------
    // Prompt Building, Streaming Parser & Auto-Retry
    // -------------------------------------------------------------------------

    private fun buildSystemPrompt(settings: ApiSettings): String {
        val parts = mutableListOf(
            settings.displayModel.identityPrompt,
            settings.reasoningLevel.promptInstruction
        )
        if (settings.workMode.promptAddendum.isNotBlank()) {
            parts.add(settings.workMode.promptAddendum)
        }
        if (settings.systemPrompt.isNotBlank()) {
            parts.add(settings.systemPrompt)
        }
        return parts.joinToString("\n\n")
    }

    private fun parseStreamingReply(rawText: String, expectThought: Boolean): AiReplyResult {
        if (!expectThought) {
            return AiReplyResult(content = rawText.trimStart(), thought = "")
        }

        val startTag = "<thought>"
        val endTag = "</thought>"
        val startIdx = rawText.indexOf(startTag, ignoreCase = true)
        if (startIdx == -1) {
            return AiReplyResult(content = rawText.trimStart(), thought = "")
        }

        val endIdx = rawText.indexOf(endTag, ignoreCase = true)
        return if (endIdx > startIdx) {
            val thoughtText = rawText.substring(startIdx + startTag.length, endIdx).trim()
            val before = rawText.substring(0, startIdx).trim()
            val after = rawText.substring(endIdx + endTag.length).trim()
            val finalAnswer = listOf(before, after).filter { it.isNotBlank() }.joinToString("\n\n")
            AiReplyResult(content = finalAnswer, thought = thoughtText)
        } else {
            // Still streaming inside <thought>...</thought>
            val thoughtText = rawText.substring(startIdx + startTag.length).trim()
            val before = rawText.substring(0, startIdx).trim()
            AiReplyResult(content = before, thought = thoughtText)
        }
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
        }
        return trimmed.take(260)
    }

    private suspend fun <T> executeWithRetry(
        onStatusUpdate: (String) -> Unit,
        block: suspend () -> T
    ): T {
        var lastException: Exception? = null
        val totalAttempts = RETRY_DELAYS_MS.size + 1

        for (attempt in 0 until totalAttempts) {
            try {
                return block()
            } catch (e: ApiHttpException) {
                lastException = e
                if (e.code in RETRYABLE_HTTP_CODES && attempt < RETRY_DELAYS_MS.size) {
                    val nextTry = attempt + 1
                    withContext(Dispatchers.Main) {
                        onStatusUpdate("Сервер перегружен, повтор ($nextTry/${RETRY_DELAYS_MS.size})...")
                    }
                    delay(RETRY_DELAYS_MS[attempt])
                    continue
                }
                throw e
            } catch (e: IOException) {
                lastException = e
                if (attempt < RETRY_DELAYS_MS.size) {
                    val nextTry = attempt + 1
                    withContext(Dispatchers.Main) {
                        onStatusUpdate("Сбой сети, повтор ($nextTry/${RETRY_DELAYS_MS.size})...")
                    }
                    delay(RETRY_DELAYS_MS[attempt])
                    continue
                }
                throw e
            }
        }
        throw lastException ?: RuntimeException("Не удалось получить ответ от сервера")
    }

    private fun buildGeminiParts(msg: ChatMessage, includeMedia: Boolean): JSONArray {
        val parts = JSONArray()
        val textBlocks = mutableListOf<String>()
        if (msg.content.isNotBlank()) {
            textBlocks.add(msg.content)
        }

        msg.attachments.forEach { att ->
            when {
                isReadableTextAttachment(att) -> {
                    val fileText = readAttachmentText(att)
                    if (fileText != null) {
                        textBlocks.add("[Прикреплённый файл: ${att.name}]\n```\n$fileText\n```")
                    } else {
                        textBlocks.add("[Прикреплённый файл: ${att.name}]")
                    }
                }
                includeMedia -> {
                    val b64 = readAttachmentBase64(att)
                    if (b64 != null) {
                        parts.put(
                            JSONObject().apply {
                                put(
                                    "inlineData",
                                    JSONObject().apply {
                                        put("mimeType", att.mimeType)
                                        put("data", b64)
                                    }
                                )
                            }
                        )
                    } else {
                        textBlocks.add("[Вложение: ${att.name}]")
                    }
                }
                else -> {
                    textBlocks.add("[Вложение из истории: ${att.name}]")
                }
            }
        }

        val combinedText = textBlocks.joinToString("\n\n").ifBlank { "Проанализируй прикреплённое вложение." }
        parts.put(JSONObject().apply { put("text", combinedText) })
        return parts
    }

    private suspend fun streamVertexGeminiOnce(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        expectThought: Boolean,
        onPartial: (AiReplyResult) -> Unit
    ): AiReplyResult {
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val cleanModel = model.removePrefix("models/")
        val url = "https://aiplatform.googleapis.com/v1/publishers/google/models/$cleanModel:streamGenerateContent?alt=sse&key=$encodedKey"

        val recent = history.filter { it.role == "user" || it.role == "assistant" }.takeLast(30)
        val contents = JSONArray()

        recent.forEachIndexed { index, msg ->
            val roleName = if (msg.role == "assistant") "model" else "user"
            val includeMedia = index >= recent.size - 4
            contents.put(
                JSONObject().apply {
                    put("role", roleName)
                    put("parts", buildGeminiParts(msg, includeMedia))
                }
            )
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
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val accumulated = StringBuilder()
        var lastEmitTime = 0L

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw ApiHttpException(response.code, extractErrorMessage(errBody))
            }

            val body = response.body ?: throw IOException("Пустой поток ответа")
            val reader = body.charStream().buffered()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val currentLine = line?.trim().orEmpty()
                if (!currentLine.startsWith("data:")) continue
                val data = currentLine.removePrefix("data:").trim()
                if (data.isEmpty() || data == "[DONE]") continue

                try {
                    val json = JSONObject(data)
                    val candidates = json.optJSONArray("candidates") ?: continue
                    if (candidates.length() == 0) continue
                    val parts = candidates.getJSONObject(0)
                        .optJSONObject("content")
                        ?.optJSONArray("parts") ?: continue

                    var added = false
                    for (i in 0 until parts.length()) {
                        val delta = parts.getJSONObject(i).optString("text", "")
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            added = true
                        }
                    }

                    val now = System.currentTimeMillis()
                    if (added && now - lastEmitTime >= 45L) {
                        lastEmitTime = now
                        val parsed = parseStreamingReply(accumulated.toString(), expectThought)
                        withContext(Dispatchers.Main) { onPartial(parsed) }
                    }
                } catch (_: Exception) {
                    // Ignore malformed SSE keepalive frames
                }
            }
        }

        val finalParsed = parseStreamingReply(accumulated.toString(), expectThought)
        withContext(Dispatchers.Main) { onPartial(finalParsed) }
        return finalParsed
    }

    private fun buildOpenAiMessageContent(msg: ChatMessage, includeMedia: Boolean): Any {
        val textBlocks = mutableListOf<String>()
        if (msg.content.isNotBlank()) {
            textBlocks.add(msg.content)
        }

        val imageUrls = mutableListOf<String>()
        msg.attachments.forEach { att ->
            when {
                isReadableTextAttachment(att) -> {
                    val fileText = readAttachmentText(att)
                    if (fileText != null) {
                        textBlocks.add("[Прикреплённый файл: ${att.name}]\n```\n$fileText\n```")
                    } else {
                        textBlocks.add("[Прикреплённый файл: ${att.name}]")
                    }
                }
                att.isImage && includeMedia -> {
                    val b64 = readAttachmentBase64(att)
                    if (b64 != null) {
                        imageUrls.add("data:${att.mimeType};base64,$b64")
                    } else {
                        textBlocks.add("[Изображение: ${att.name}]")
                    }
                }
                else -> {
                    textBlocks.add("[Вложение: ${att.name} (${att.mimeType})]")
                }
            }
        }

        val combinedText = textBlocks.joinToString("\n\n").ifBlank { "Проанализируй вложение." }
        if (imageUrls.isEmpty()) {
            return combinedText
        }

        val contentArray = JSONArray()
        contentArray.put(
            JSONObject().apply {
                put("type", "text")
                put("text", combinedText)
            }
        )
        imageUrls.forEach { dataUrl ->
            contentArray.put(
                JSONObject().apply {
                    put("type", "image_url")
                    put(
                        "image_url",
                        JSONObject().apply { put("url", dataUrl) }
                    )
                }
            )
        }
        return contentArray
    }

    private suspend fun streamOpenAiCompatibleOnce(
        settings: ApiSettings,
        systemPrompt: String,
        history: List<ChatMessage>,
        expectThought: Boolean,
        onPartial: (AiReplyResult) -> Unit
    ): AiReplyResult {
        val messagesArray = JSONArray()
        messagesArray.put(
            JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
        )

        val recent = history.filter { it.role == "user" || it.role == "assistant" }.takeLast(30)
        recent.forEachIndexed { index, msg ->
            val includeMedia = index >= recent.size - 4
            messagesArray.put(
                JSONObject().apply {
                    put("role", msg.role)
                    put("content", buildOpenAiMessageContent(msg, includeMedia))
                }
            )
        }

        val payload = JSONObject().apply {
            put("model", settings.realModel)
            put("messages", messagesArray)
            put("stream", true)
        }

        val request = Request.Builder()
            .url(settings.apiUrl)
            .addHeader("Authorization", "Bearer ${settings.apiKey}")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val accumulated = StringBuilder()
        var lastEmitTime = 0L

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw ApiHttpException(response.code, extractErrorMessage(errBody))
            }

            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val body = response.body ?: throw IOException("Пустой поток ответа")

            // If a proxy/provider returned non-streaming JSON despite stream=true, handle gracefully
            if (contentType.contains("application/json") && !contentType.contains("event-stream")) {
                val raw = body.string()
                val json = JSONObject(raw)
                val fullText = json.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                val parsed = parseStreamingReply(fullText, expectThought)
                withContext(Dispatchers.Main) { onPartial(parsed) }
                return parsed
            }

            val reader = body.charStream().buffered()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val currentLine = line?.trim().orEmpty()
                if (!currentLine.startsWith("data:")) continue
                val data = currentLine.removePrefix("data:").trim()
                if (data.isEmpty() || data == "[DONE]") continue

                try {
                    val json = JSONObject(data)
                    val choices = json.optJSONArray("choices") ?: continue
                    if (choices.length() == 0) continue
                    val deltaObj = choices.getJSONObject(0).optJSONObject("delta") ?: continue
                    val delta = deltaObj.optString("content", "")
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 45L) {
                            lastEmitTime = now
                            val parsed = parseStreamingReply(accumulated.toString(), expectThought)
                            withContext(Dispatchers.Main) { onPartial(parsed) }
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }

        val finalParsed = parseStreamingReply(accumulated.toString(), expectThought)
        withContext(Dispatchers.Main) { onPartial(finalParsed) }
        return finalParsed
    }

    /**
     * Streams AI replies in real time with automatic retry on HTTP 503/429/5xx.
     */
    suspend fun streamAi(
        settings: ApiSettings,
        history: List<ChatMessage>,
        onStatusUpdate: (String) -> Unit = {},
        onPartial: (AiReplyResult) -> Unit = {}
    ): AiReplyResult = withContext(Dispatchers.IO) {
        if (settings.apiKey.isBlank()) {
            throw RuntimeException("Не задан API-ключ. Открой настройки и вставь рабочий ключ.")
        }

        val systemPrompt = buildSystemPrompt(settings)
        val expectThought = settings.reasoningLevel.showThoughtBlock
        val isGoogleEndpoint = settings.apiUrl.contains("generativelanguage.googleapis.com") ||
            settings.apiUrl.contains("aiplatform.googleapis.com")

        if (isGoogleEndpoint && settings.apiKey.startsWith("AQ.")) {
            try {
                val res = executeWithRetry(onStatusUpdate) {
                    streamVertexGeminiOnce(
                        apiKey = settings.apiKey,
                        model = settings.realModel,
                        systemPrompt = systemPrompt,
                        history = history,
                        expectThought = expectThought,
                        onPartial = onPartial
                    )
                }
                if (res.content.isNotBlank() || res.thought.isNotBlank()) {
                    return@withContext res
                }
            } catch (e: ApiHttpException) {
                if (e.code !in setOf(401, 403, 404)) {
                    throw e
                }
            }
        }

        executeWithRetry(onStatusUpdate) {
            streamOpenAiCompatibleOnce(
                settings = settings,
                systemPrompt = systemPrompt,
                history = history,
                expectThought = expectThought,
                onPartial = onPartial
            )
        }
    }
}
