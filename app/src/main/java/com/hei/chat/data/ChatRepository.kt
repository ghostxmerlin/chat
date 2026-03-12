package com.hei.chat.data

import android.content.Context
import com.hei.chat.api.BalanceInfo
import com.hei.chat.api.ChatCompletionResult
import com.hei.chat.api.OpenAiClient
import com.hei.chat.api.PromptBuilder
import com.hei.chat.data.dao.ChatDao
import com.hei.chat.data.entities.ChatGroupEntity
import com.hei.chat.data.entities.MessageEntity
import com.hei.chat.data.model.ChatMessageModel
import com.hei.chat.data.model.MessageContent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class ChatRepository(
    private val database: ChatDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val apiClient: OpenAiClient,
    private val appContext: Context
) {
    private val dao: ChatDao = database.chatDao()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val defaultConfig: AppConfig by lazy { loadDefaultConfig() }

    fun observeConfig(): Flow<AppConfig> = settingsDataStore.observeSettings(defaultConfig)

    suspend fun saveConfig(config: AppConfig) {
        settingsDataStore.updateSettings(config)
    }

    fun observeGroups(): Flow<List<ChatGroupEntity>> = dao.observeGroups()

    fun observeMessages(groupId: Long): Flow<List<MessageEntity>> = dao.observeMessages(groupId)

    suspend fun ensureMainGroup(): ChatGroupEntity {
        val existing = dao.getGroupByName("main")
        if (existing != null) return existing
        val now = System.currentTimeMillis()
        val id = dao.upsertGroup(ChatGroupEntity(name = "main", createdAt = now, updatedAt = now))
        val group = dao.getGroup(id) ?: ChatGroupEntity(id = id, name = "main", createdAt = now, updatedAt = now)
        ensureMemoryFile(group.id)
        return group
    }

    suspend fun createGroup(name: String): ChatGroupEntity {
        val now = System.currentTimeMillis()
        val id = dao.upsertGroup(ChatGroupEntity(name = name, createdAt = now, updatedAt = now))
        val group = dao.getGroup(id) ?: ChatGroupEntity(id = id, name = name, createdAt = now, updatedAt = now)
        ensureMemoryFile(group.id)
        return group
    }

    suspend fun deleteGroup(groupId: Long) {
        dao.deleteGroupWithMessages(groupId)
        deleteMemoryFile(groupId)
    }

    suspend fun clearMessages(groupId: Long) {
        dao.clearMessages(groupId)
    }

    suspend fun addUserMessage(groupId: Long, content: MessageContent): MessageEntity {
        val now = System.currentTimeMillis()
        val entity = MessageEntity(
            groupId = groupId,
            role = "user",
            contentJson = json.encodeToString(MessageContent.serializer(), content),
            createdAt = now
        )
        val id = dao.insertMessage(entity)
        updateGroupTimestamp(groupId, now)
        return entity.copy(id = id)
    }

    suspend fun addAssistantMessage(groupId: Long, content: MessageContent): MessageEntity {
        val now = System.currentTimeMillis()
        val entity = MessageEntity(
            groupId = groupId,
            role = "assistant",
            contentJson = json.encodeToString(MessageContent.serializer(), content),
            createdAt = now
        )
        val id = dao.insertMessage(entity)
        updateGroupTimestamp(groupId, now)
        return entity.copy(id = id)
    }

    suspend fun sendToModel(groupId: Long): Result<ChatCompletionResult> {
        val config = observeConfig().first()
        val recentMessages = dao.getRecentMessages(groupId, limit = 30)
        val memory = readMemoryFile(groupId)
        val promptBuilder = PromptBuilder(memory)
        val request = promptBuilder.buildRequest(
            model = config.model,
            messages = recentMessages.map { it.toDomain(json) }
        )
        return apiClient.createChatCompletion(
            baseUrl = config.baseUrl,
            apiKey = config.apiKey,
            request = request
        )
    }

    suspend fun buildRequestPreview(groupId: Long): String {
        val config = observeConfig().first()
        val recentMessages = dao.getRecentMessages(groupId, limit = 30)
        val memory = readMemoryFile(groupId)
        val promptBuilder = PromptBuilder(memory)
        val request = promptBuilder.buildRequest(
            model = config.model,
            messages = recentMessages.map { it.toDomain(json) }
        )
        return json.encodeToString(request)
    }

    fun decodeMessage(entity: MessageEntity): MessageContent {
        return json.decodeFromString(MessageContent.serializer(), entity.contentJson)
    }

    private suspend fun updateGroupTimestamp(groupId: Long, time: Long) {
        val current = dao.getGroup(groupId) ?: return
        dao.upsertGroup(current.copy(updatedAt = time))
    }

    private fun loadDefaultConfig(): AppConfig {
        val asset = appContext.assets.open("config.json").bufferedReader().use { it.readText() }
        val node = Json.parseToJsonElement(asset).jsonObject
        return AppConfig(
            baseUrl = node["base_url"]?.jsonPrimitive?.content ?: "https://api.openai.com/v1",
            apiKey = node["api_key"]?.jsonPrimitive?.content ?: "",
            accessToken = node["access_token"]?.jsonPrimitive?.content ?: "",
            model = node["model"]?.jsonPrimitive?.content ?: "gpt-4o-mini",
            singleMainChat = node["single_main_chat"]?.jsonPrimitive?.booleanOrNull ?: false,
            userName = node["user_name"]?.jsonPrimitive?.content ?: "User",
            agentName = node["agent_name"]?.jsonPrimitive?.content ?: "Agent"
        )
    }

    fun getMemoryText(groupId: Long): String {
        return readMemoryFile(groupId)
    }

    private fun memoryDir(groupId: Long): File {
        return File(appContext.filesDir, "group_$groupId")
    }

    private fun ensureMemoryFile(groupId: Long) {
        val dir = memoryDir(groupId)
        if (!dir.exists()) dir.mkdirs()
        val mem = File(dir, "mem.md")
        if (!mem.exists()) {
            val template = appContext.assets.open("default_mem.md").bufferedReader().use { it.readText() }
            mem.writeText(template)
        }
    }

    private fun deleteMemoryFile(groupId: Long) {
        val dir = memoryDir(groupId)
        if (dir.exists()) dir.deleteRecursively()
    }

    private fun readMemoryFile(groupId: Long): String {
        val mem = File(memoryDir(groupId), "mem.md")
        return if (mem.exists()) mem.readText() else ""
    }

    suspend fun fetchBalanceText(): String {
        val config = observeConfig().first()
        if (config.accessToken.isBlank()) {
            return "Token missing"
        }
        val result = apiClient.fetchBalance(config.baseUrl, config.accessToken)
        return result.fold(
            onSuccess = { info ->
                formatBalance(info)
            },
            onFailure = { error ->
                "Error: ${error.message ?: "unknown"}"
            }
        )
    }

    private fun formatBalance(info: BalanceInfo): String {
        val total = info.quota / 500000.0
        val remaining = info.remaining / 500000.0
        return "${"%.4f".format(remaining)} / ${"%.4f".format(total)}"
    }
}

private fun MessageEntity.toDomain(json: Json): ChatMessageModel {
    val content = json.decodeFromString(MessageContent.serializer(), contentJson)
    return ChatMessageModel(role = role, content = content)
}
