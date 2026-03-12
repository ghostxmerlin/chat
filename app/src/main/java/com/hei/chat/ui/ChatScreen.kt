package com.hei.chat.ui

import android.Manifest
import android.net.Uri
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.hei.chat.ChatUiState
import com.hei.chat.voice.SpeechInputManager
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    padding: PaddingValues,
    uiState: ChatUiState,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onClearChat: () -> Unit,
    onAddImage: (Uri) -> Unit,
    onRemoveImage: (String) -> Unit,
    onAddAttachment: (Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onDismissError: () -> Unit,
    onShowPreview: () -> Unit
) {
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val speechManager = remember { SpeechInputManager(context) }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun sendAndHideKeyboard() {
        keyboardController?.hide()
        onSend()
    }

    DisposableEffect(Unit) {
        onDispose { speechManager.release() }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(onAddImage)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onAddAttachment)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            speechManager.start { onInputChange(it) }
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Microphone permission is required for voice input.")
            }
        }
    }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            onDismissError()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(16.dp)
        ) {
            items(uiState.messages) { message ->
                MessageBubble(
                    message = message,
                    userName = uiState.config.userName,
                    agentName = uiState.config.agentName
                )
            }
        }

        if (uiState.pendingImages.isNotEmpty() || uiState.pendingAttachments.isNotEmpty()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                if (uiState.pendingImages.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.pendingImages) { uri ->
                            Box {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Selected image",
                                    modifier = Modifier.size(56.dp)
                                )
                                IconButton(
                                    onClick = { onRemoveImage(uri.toString()) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(20.dp)
                                ) {
                                    Icon(imageVector = Icons.Filled.Close, contentDescription = "Remove image")
                                }
                            }
                        }
                    }
                }
                if (uiState.pendingAttachments.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.pendingAttachments.forEach { attachment ->
                            AssistChip(
                                onClick = { onRemoveAttachment(attachment.uri) },
                                label = { Text(text = attachment.displayName) }
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { imagePicker.launch("image/*") }) {
                    Icon(imageVector = Icons.Filled.Image, contentDescription = "Add image")
                }
                IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                    Icon(imageVector = Icons.Filled.AttachFile, contentDescription = "Add file")
                }
                IconButton(onClick = {
                    if (SpeechRecognizer.isRecognitionAvailable(context)) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Speech recognition not available on this device.")
                        }
                    }
                }) {
                    Icon(imageVector = Icons.Filled.Mic, contentDescription = "Voice input")
                }
                IconButton(onClick = onShowPreview) {
                    Icon(imageVector = Icons.Filled.Visibility, contentDescription = "Preview request")
                }
                Text(
                    text = "API: ${uiState.apiStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 12.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier.fillMaxWidth(0.8f),
                    placeholder = { Text("Type a message") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendAndHideKeyboard() })
                )
                IconButton(onClick = { sendAndHideKeyboard() }, enabled = !uiState.isSending) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = onClearChat) {
                Icon(imageVector = Icons.Filled.Delete, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Clear chat")
            }
            Text(
                text = "In ${uiState.inputTokens} / Out ${uiState.outputTokens} / Balance ${uiState.balanceText}",
                style = MaterialTheme.typography.labelSmall
            )
            if (uiState.isSending) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
    }

    SnackbarHost(hostState = snackbarHostState)
}
