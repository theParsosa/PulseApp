package com.pulse.data.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ByokAiClient(
    engine: HttpClientEngine,
) {
    private val client = HttpClient(engine) {
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000L
            connectTimeoutMillis = 15_000L
            socketTimeoutMillis = 30_000L
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun generateProposal(
        config: AiProviderConfig,
        apiKey: String,
        prompt: String,
    ): Result<AiActionProposal> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "کلید API وارد نشده است." }
            val rawContent = when (config.provider) {
                AiProviderType.GEMINI -> callGemini(config, cleanKey, prompt)
                AiProviderType.OPENAI,
                AiProviderType.OPENROUTER,
                AiProviderType.CUSTOM_OPENAI -> callOpenAiCompatible(config, cleanKey, prompt)
            }
            ZeroKeyPromptBridge.parseProposalJson(rawContent).getOrThrow()
        }
    }

    suspend fun testConnection(
        config: AiProviderConfig,
        apiKey: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "کلید API وارد نشده است." }
            val pingPrompt = """فقط یک JSON معتبر برگردان: {"summaryFa":"اتصال برقرار شد","tasksToCreate":[{"title":"تست اتصال","estimatedMinutes":15}],"flashcardsToCreate":[],"reschedules":[]}"""
            when (config.provider) {
                AiProviderType.GEMINI -> callGemini(config, cleanKey, pingPrompt)
                AiProviderType.OPENAI,
                AiProviderType.OPENROUTER,
                AiProviderType.CUSTOM_OPENAI -> callOpenAiCompatible(config, cleanKey, pingPrompt)
            }
            "اتصال با ${config.provider.labelFa} برقرار شد"
        }
    }

    private suspend fun callGemini(
        config: AiProviderConfig,
        apiKey: String,
        prompt: String,
    ): String {
        val model = config.modelId.ifBlank { AiProviderType.GEMINI.defaultModel }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val body = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", JsonPrimitive(prompt)) })
                                },
                            )
                        },
                    )
                },
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("responseMimeType", JsonPrimitive("application/json"))
                },
            )
        }
        val response = client.post(url) {
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        val status = response.status.value
        val responseText = response.bodyAsText()
        if (status !in 200..299) {
            throw IllegalStateException(mapHttpError(status, responseText))
        }
        val root = json.parseToJsonElement(responseText).jsonObject
        val candidates = root["candidates"]?.jsonArray
            ?: throw IllegalStateException("پاسخی از Gemini دریافت نشد.")
        val firstPart = candidates.firstOrNull()
            ?.jsonObject?.get("content")
            ?.jsonObject?.get("parts")
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("text")
            ?.jsonPrimitive?.content
            ?: throw IllegalStateException("ساختار پاسخ Gemini نامعتبر است.")
        return firstPart
    }

    private suspend fun callOpenAiCompatible(
        config: AiProviderConfig,
        apiKey: String,
        prompt: String,
    ): String {
        val baseUrl = when (config.provider) {
            AiProviderType.OPENAI -> "https://api.openai.com/v1"
            AiProviderType.OPENROUTER -> "https://openrouter.ai/api/v1"
            AiProviderType.CUSTOM_OPENAI -> config.customBaseUrl.trim().trimEnd('/')
            AiProviderType.GEMINI -> error("unreachable")
        }
        require(baseUrl.startsWith("http")) { "آدرس سرویس سفارشی معتبر نیست." }
        val model = config.modelId.ifBlank { config.provider.defaultModel }
        val body = buildJsonObject {
            put("model", JsonPrimitive(model))
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("content", JsonPrimitive(prompt))
                        },
                    )
                },
            )
            put(
                "response_format",
                buildJsonObject { put("type", JsonPrimitive("json_object")) },
            )
        }
        val response = client.post("$baseUrl/chat/completions") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            setBody(body.toString())
        }
        val status = response.status.value
        val responseText = response.bodyAsText()
        if (status !in 200..299) {
            throw IllegalStateException(mapHttpError(status, responseText))
        }
        val root = json.parseToJsonElement(responseText).jsonObject
        val content = root["choices"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("message")
            ?.jsonObject?.get("content")
            ?.jsonPrimitive?.content
            ?: throw IllegalStateException("پاسخ سرویس هوش مصنوعی نامعتبر است.")
        return content
    }

    private fun mapHttpError(status: Int, body: String): String = when (status) {
        401, 403 -> "کلید API نامعتبر است یا دسترسی ندارد ($status)."
        429 -> "سهمیه یا محدودیت نرخ درخواست پر شده است (429)."
        in 500..599 -> "خطای موقت از سمت سرور هوش مصنوعی ($status)."
        else -> "خطا در ارتباط با سرویس هوش مصنوعی (کد $status): ${body.take(120)}"
    }
}
