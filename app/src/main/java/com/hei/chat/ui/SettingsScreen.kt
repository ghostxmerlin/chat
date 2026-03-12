package com.hei.chat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hei.chat.data.AppConfig

@Composable
fun SettingsScreen(
    padding: PaddingValues,
    config: AppConfig,
    onSave: (AppConfig) -> Unit,
    onClose: () -> Unit
) {
    var baseUrl by remember { mutableStateOf(config.baseUrl) }
    var apiKey by remember { mutableStateOf(config.apiKey) }
    var accessToken by remember { mutableStateOf(config.accessToken) }
    var model by remember { mutableStateOf(config.model) }
    var singleMainChat by remember { mutableStateOf(config.singleMainChat) }
    var userName by remember { mutableStateOf(config.userName) }
    var agentName by remember { mutableStateOf(config.agentName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = baseUrl,
            onValueChange = { baseUrl = it },
            label = { Text("Base URL") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("API key") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = accessToken,
            onValueChange = { accessToken = it },
            label = { Text("Access token") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text("Model") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = userName,
            onValueChange = { userName = it },
            label = { Text("User name") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = agentName,
            onValueChange = { agentName = it },
            label = { Text("Agent name") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = singleMainChat, onCheckedChange = { singleMainChat = it })
            Text(text = "Use single main chat")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                onSave(
                    AppConfig(
                        baseUrl = baseUrl,
                        apiKey = apiKey,
                        accessToken = accessToken,
                        model = model,
                        singleMainChat = singleMainChat,
                        userName = userName,
                        agentName = agentName
                    )
                )
            }) {
                Text(text = "Save")
            }
            Button(onClick = onClose) {
                Text(text = "Cancel")
            }
        }
    }
}
