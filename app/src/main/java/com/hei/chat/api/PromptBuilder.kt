package com.hei.chat.api

import com.hei.chat.data.model.AttachmentInfo
import com.hei.chat.data.model.ChatMessageModel
import com.hei.chat.data.model.MessageContent
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class PromptBuilder(private val memory: String) {
    fun buildRequest(model: String, messages: List<ChatMessageModel>): ChatCompletionRequest {
        val chatMessages = buildList {
            add(ChatMessage(role = "system", content = JsonPrimitive(buildSystemPrompt())))
            messages.forEach { message ->
                add(ChatMessage(role = message.role, content = messageContentToJson(message.content)))
            }
        }
        return ChatCompletionRequest(model = model, messages = chatMessages)
    }

    private fun buildSystemPrompt(): String {
        val base = """
            You are a professional, trustworthy AI assistant. Respond in the user's language.
            Keep answers concise and structured. Ask clarifying questions when requirements are ambiguous.
            If the user provides files or images, use them directly and explain what you infer.
            Provide safe, practical steps; avoid hallucinating missing details.
            When you see file attachments, acknowledge them and ask before assuming missing content.
        """.trimIndent()
        return if (memory.isBlank()) {
            base
        } else {
            base + "\n\nMemory (read-only context):\n" + memory.trim()
        }
    }

    private fun messageContentToJson(message: MessageContent): JsonElement {
        val attachmentNote = buildAttachmentNote(message.attachments)
        val parts = buildJsonArray {
            if (message.text.isNotBlank() || attachmentNote.isNotBlank()) {
                val combined = listOf(message.text, attachmentNote).filter { it.isNotBlank() }.joinToString("\n\n")
                add(textPart(combined))
            }
            message.imageUrls.forEach { url ->
                add(imagePart(url))
            }
        }
        return if (parts.isEmpty()) {
            JsonPrimitive("")
        } else if (parts.size == 1 && message.imageUrls.isEmpty()) {
            JsonPrimitive(parts.first().jsonObject["text"]?.jsonPrimitive?.content.orEmpty())
        } else {
            parts
        }
    }

    private fun buildAttachmentNote(attachments: List<AttachmentInfo>): String {
        if (attachments.isEmpty()) return ""
        return attachments.joinToString(
            prefix = "Attachments:\n",
            separator = "\n"
        ) { info ->
            "- ${info.displayName} (${info.mimeType}, ${info.sizeBytes} bytes)"
        }
    }

    private fun textPart(text: String): JsonObject {
        return buildJsonObject {
            put("type", "text")
            put("text", text)
        }
    }

    private fun imagePart(url: String): JsonObject {
        return buildJsonObject {
            put("type", "image_url")
            put("image_url", buildJsonObject { put("url", url) })
        }
    }
}
