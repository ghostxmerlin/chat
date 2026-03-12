package com.hei.chat.api

import com.hei.chat.data.model.MessageContent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class OpenAiClient {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val http = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    fun createChatCompletion(
        baseUrl: String,
        apiKey: String,
        request: ChatCompletionRequest
    ): Result<ChatCompletionResult> {
        val url = baseUrl.trimEnd('/') + "/chat/completions"
        val body = json.encodeToString(ChatCompletionRequest.serializer(), request)
            .toRequestBody("application/json".toMediaType())
        val httpRequest = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(body)
            .build()
        return try {
            http.newCall(httpRequest).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val snippet = payload.take(500)
                    return Result.failure(IllegalStateException("API error: ${response.code} $snippet"))
                }
                val parsed = json.decodeFromString(ChatCompletionResponse.serializer(), payload)
                val message = parsed.choices.firstOrNull()?.message
                    ?: return Result.failure(IllegalStateException("Empty response"))
                Result.success(ChatCompletionResult(message.toMessageContent(), parsed.usage))
            }
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    fun fetchBalance(baseUrl: String, accessToken: String): Result<BalanceInfo> {
        if (accessToken.isBlank()) {
            return Result.failure(IllegalStateException("Access token missing"))
        }
        val rootUrl = baseUrl.trimEnd('/').removeSuffix("/v1")
        val url = "$rootUrl/api/user/self"
        val httpRequest = Request.Builder()
            .url(url)
            .addHeader("Authorization", accessToken)
            .addHeader("Content-Type", "application/json")
            .get()
            .build()
        return try {
            http.newCall(httpRequest).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val snippet = payload.take(500)
                    return Result.failure(IllegalStateException("Balance error: ${response.code} $snippet"))
                }
                val node = json.decodeFromString(JsonObject.serializer(), payload)
                val success = node["success"]?.jsonPrimitive?.booleanOrNull == true
                if (!success) {
                    val message = node["message"]?.jsonPrimitive?.content ?: "Unknown error"
                    return Result.failure(IllegalStateException(message))
                }
                val data = node["data"]?.jsonObject
                val quota = data?.get("quota")?.jsonPrimitive?.longOrNull ?: 0L
                val usedQuota = data?.get("used_quota")?.jsonPrimitive?.longOrNull ?: 0L
                val remaining = quota - usedQuota
                Result.success(BalanceInfo(quota = quota, usedQuota = usedQuota, remaining = remaining))
            }
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }
}

@Serializable
data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessage>
)

@Serializable
data class ChatMessage(
    val role: String,
    val content: JsonElement
)

@Serializable
data class ChatCompletionResponse(
    val choices: List<ChatChoice>,
    val usage: ChatCompletionUsage? = null
)

@Serializable
data class ChatChoice(
    val message: ChatMessageResponse
)

@Serializable
data class ChatMessageResponse(
    val role: String,
    val content: JsonElement? = null
)

@Serializable
data class ContentPart(
    val type: String,
    val text: String? = null,
    @SerialName("image_url") val imageUrl: ImageUrl? = null
)

@Serializable
data class ImageUrl(
    val url: String
)

@Serializable
data class ChatCompletionUsage(
    @SerialName("prompt_tokens") val promptTokens: Int = 0,
    @SerialName("completion_tokens") val completionTokens: Int = 0
)

@Serializable
data class ChatCompletionResult(
    val content: MessageContent,
    val usage: ChatCompletionUsage? = null
)

@Serializable
data class BalanceInfo(
    val quota: Long,
    val usedQuota: Long,
    val remaining: Long
)

private fun ChatMessageResponse.toMessageContent(): MessageContent {
    val element = content ?: return MessageContent(text = "")
    if (element is JsonPrimitive) {
        return MessageContent(text = element.content)
    }
    if (element is JsonArray) {
        val parts = element.mapNotNull { it.jsonObject }
        val text = parts.mapNotNull { it["text"]?.jsonPrimitive?.content }.joinToString("\n")
        val images = parts.mapNotNull { it["image_url"]?.jsonObject?.get("url")?.jsonPrimitive?.content }
        return MessageContent(text = text, imageUrls = images)
    }
    return MessageContent(text = element.toString())
}
