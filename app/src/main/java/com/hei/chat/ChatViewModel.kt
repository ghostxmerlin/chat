package com.hei.chat

import android.app.Application
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hei.chat.data.AppConfig
import com.hei.chat.data.ChatRepository
import com.hei.chat.data.entities.ChatGroupEntity
import com.hei.chat.data.model.AttachmentInfo
import com.hei.chat.data.model.MessageContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import android.util.Base64

class ChatViewModel(
    application: Application,
    private val repository: ChatRepository
) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null

    init {
        observeConfig()
        observeGroups()
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun addImage(uri: Uri) {
        _uiState.update { it.copy(pendingImages = it.pendingImages + uri.toString()) }
    }

    fun removeImage(uri: String) {
        _uiState.update { it.copy(pendingImages = it.pendingImages - uri) }
    }

    fun addAttachment(uri: Uri) {
        val context = getApplication<Application>()
        val document = DocumentFile.fromSingleUri(context, uri)
        if (document != null) {
            val attachment = AttachmentInfo(
                displayName = document.name ?: "attachment-${UUID.randomUUID()}",
                mimeType = document.type ?: "application/octet-stream",
                uri = uri.toString(),
                sizeBytes = document.length()
            )
            _uiState.update { it.copy(pendingAttachments = it.pendingAttachments + attachment) }
        }
    }

    fun removeAttachment(uri: String) {
        _uiState.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.uri == uri })
        }
    }

    fun selectGroup(groupId: Long) {
        _uiState.update { it.copy(selectedGroupId = groupId) }
        observeMessages(groupId)
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedGroupId = null, messages = emptyList()) }
    }

    fun newChat() {
        viewModelScope.launch {
            val name = "Chat " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
            val group = repository.createGroup(name)
            selectGroup(group.id)
        }
    }

    fun clearChat() {
        val groupId = _uiState.value.selectedGroupId ?: return
        viewModelScope.launch {
            repository.clearMessages(groupId)
        }
    }

    fun saveConfig(config: AppConfig) {
        viewModelScope.launch {
            repository.saveConfig(config)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun sendMessage() {
        val state = _uiState.value
        val groupId = state.selectedGroupId ?: return
        if (state.inputText.isBlank() && state.pendingImages.isEmpty() && state.pendingAttachments.isEmpty()) {
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isSending = true, apiStatus = "Connecting...") }
            val imageUrls = state.pendingImages.mapNotNull { toDataUrl(Uri.parse(it)) }
            val attachmentText = state.pendingAttachments.mapNotNull { readAttachmentText(it) }
                .joinToString("\n\n")
            val combinedText = listOf(state.inputText.trim(), attachmentText)
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
            val content = MessageContent(
                text = combinedText,
                imageUrls = imageUrls,
                attachments = state.pendingAttachments
            )
            repository.addUserMessage(groupId, content)
            _uiState.update {
                it.copy(inputText = "", pendingImages = emptyList(), pendingAttachments = emptyList())
            }
            val requestPreview = repository.buildRequestPreview(groupId)
            _uiState.update { it.copy(lastRequestPreview = requestPreview) }
            val result = repository.sendToModel(groupId)
            result.onSuccess { reply ->
                repository.addAssistantMessage(groupId, reply.content)
                val balance = repository.fetchBalanceText()
                _uiState.update {
                    it.copy(
                        apiStatus = "Connected",
                        inputTokens = reply.usage?.promptTokens ?: it.inputTokens,
                        outputTokens = reply.usage?.completionTokens ?: it.outputTokens,
                        balanceText = balance
                    )
                }
            }.onFailure { error ->
                val detail = error.message ?: "Request failed"
                _uiState.update { it.copy(error = detail, apiStatus = "Error: $detail") }
            }
            val memoryText = repository.getMemoryText(groupId)
            _uiState.update {
                it.copy(
                    isSending = false,
                    lastMemoryPreview = memoryText
                )
            }
        }
    }

    private fun readAttachmentText(attachment: AttachmentInfo): String? {
        val type = attachment.mimeType
        val isText = type.startsWith("text/") || type.contains("json") || type.contains("xml") || type.contains("csv") || type.contains("markdown")
        if (!isText || attachment.sizeBytes > 200_000) return null
        return try {
            val context = getApplication<Application>()
            val bytes = context.contentResolver.openInputStream(Uri.parse(attachment.uri))?.use { it.readBytes() }
                ?: return null
            val content = bytes.toString(Charset.defaultCharset()).trim()
            if (content.isBlank()) null else "File ${attachment.displayName}:\n$content"
        } catch (ex: Exception) {
            null
        }
    }

    private fun observeConfig() {
        viewModelScope.launch {
            repository.observeConfig().collectLatest { config ->
                _uiState.update { it.copy(config = config) }
                if (config.singleMainChat) {
                    val group = repository.ensureMainGroup()
                    selectGroup(group.id)
                }
            }
        }
    }

    private fun observeGroups() {
        viewModelScope.launch {
            repository.observeGroups().collectLatest { groups ->
                _uiState.update { it.copy(groups = groups) }
                val state = _uiState.value
                if (!state.config.singleMainChat && state.selectedGroupId == null && groups.isNotEmpty()) {
                    selectGroup(groups.first().id)
                }
            }
        }
    }

    private fun observeMessages(groupId: Long) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            repository.observeMessages(groupId).collectLatest { entities ->
                val messages = entities.map { entity ->
                    UiMessage(
                        id = entity.id,
                        role = entity.role,
                        content = repository.decodeMessage(entity)
                    )
                }
                _uiState.update { it.copy(messages = messages) }
            }
        }
    }

    private fun toDataUrl(uri: Uri): String? {
        return try {
            val context = getApplication<Application>()
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val type = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:$type;base64,$encoded"
        } catch (ex: Exception) {
            null
        }
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory {
            val app = application as ChatApplication
            return object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ChatViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return ChatViewModel(app, app.container.repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
        }
    }
}

data class ChatUiState(
    val config: AppConfig = AppConfig(
        baseUrl = "https://api.openai.com/v1",
        apiKey = "",
        accessToken = "",
        model = "gpt-4o-mini",
        singleMainChat = false,
        userName = "User",
        agentName = "Agent"
    ),
    val groups: List<ChatGroupEntity> = emptyList(),
    val selectedGroupId: Long? = null,
    val messages: List<UiMessage> = emptyList(),
    val inputText: String = "",
    val pendingImages: List<String> = emptyList(),
    val pendingAttachments: List<AttachmentInfo> = emptyList(),
    val isSending: Boolean = false,
    val error: String? = null,
    val apiStatus: String = "Idle",
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val balanceText: String = "-",
    val lastRequestPreview: String = "",
    val lastMemoryPreview: String = ""
) {
    val showGroupList: Boolean get() = !config.singleMainChat
}

data class UiMessage(
    val id: Long,
    val role: String,
    val content: MessageContent
)
