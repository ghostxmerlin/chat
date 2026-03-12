package com.hei.chat.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hei.chat.ChatViewModel
import com.hei.chat.ChatViewModel.Companion.provideFactory
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import com.hei.chat.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatApp() {
    val context = LocalContext.current
    val viewModel: ChatViewModel = viewModel(factory = provideFactory(context.applicationContext as Application))
    val uiState by viewModel.uiState.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }

    if (showPreview) {
        val scrollState = rememberScrollState()
        AlertDialog(
            onDismissRequest = { showPreview = false },
            confirmButton = {
                Button(onClick = { showPreview = false }) { Text("Close") }
            },
            title = { Text("Request & Memory Preview") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(scrollState)
                ) {
                    Text(
                        text = "Request:\n" + uiState.lastRequestPreview + "\n\nMemory:\n" + uiState.lastMemoryPreview,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = if (showSettings) "Settings" else "Chat")
                        if (!showSettings) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                },
                navigationIcon = {
                    when {
                        showSettings -> {
                            IconButton(onClick = { showSettings = false }) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                        uiState.showGroupList && uiState.selectedGroupId != null -> {
                            IconButton(onClick = { viewModel.clearSelection() }) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    }
                },
                actions = {
                    if (!showSettings) {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(imageVector = Icons.Filled.Settings, contentDescription = "Settings")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (showSettings) {
            SettingsScreen(
                padding = padding,
                config = uiState.config,
                onSave = {
                    viewModel.saveConfig(it)
                    showSettings = false
                },
                onClose = { showSettings = false }
            )
        } else if (uiState.showGroupList && uiState.selectedGroupId == null) {
            GroupListScreen(
                padding = padding,
                groups = uiState.groups,
                onSelect = viewModel::selectGroup,
                onNewChat = viewModel::newChat
            )
        } else {
            ChatScreen(
                padding = padding,
                uiState = uiState,
                onInputChange = viewModel::updateInput,
                onSend = viewModel::sendMessage,
                onClearChat = viewModel::clearChat,
                onAddImage = viewModel::addImage,
                onRemoveImage = viewModel::removeImage,
                onAddAttachment = viewModel::addAttachment,
                onRemoveAttachment = viewModel::removeAttachment,
                onDismissError = viewModel::clearError,
                onShowPreview = { showPreview = true }
            )
        }
    }
}
