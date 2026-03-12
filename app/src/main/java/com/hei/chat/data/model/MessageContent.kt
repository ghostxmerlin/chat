package com.hei.chat.data.model

import kotlinx.serialization.Serializable

@Serializable
data class MessageContent(
    val text: String = "",
    val imageUrls: List<String> = emptyList(),
    val attachments: List<AttachmentInfo> = emptyList()
)

@Serializable
data class AttachmentInfo(
    val displayName: String,
    val mimeType: String,
    val uri: String,
    val sizeBytes: Long
)

@Serializable
data class ChatMessageModel(
    val role: String,
    val content: MessageContent
)
