package com.hei.chat

import com.hei.chat.api.PromptBuilder
import com.hei.chat.data.model.ChatMessageModel
import com.hei.chat.data.model.MessageContent
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    @Test
    fun systemPromptIncludesMemory() {
        val builder = PromptBuilder("Memory line")
        val request = builder.buildRequest(
            model = "test-model",
            messages = listOf(
                ChatMessageModel(role = "user", content = MessageContent(text = "Hello"))
            )
        )

        assertEquals("system", request.messages.first().role)
        val systemText = request.messages.first().content.jsonPrimitive.content
        assertTrue(systemText.contains("Memory line"))
    }
}
