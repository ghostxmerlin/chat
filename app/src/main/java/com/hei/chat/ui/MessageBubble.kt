package com.hei.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.hei.chat.UiMessage

@Composable
fun MessageBubble(message: UiMessage, userName: String, agentName: String) {
    val isUser = message.role == "user"
    val background = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val label = if (isUser) userName else agentName
    val arrangement = if (isUser) Arrangement.End else Arrangement.Start

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .background(background, MaterialTheme.shapes.medium)
                .padding(12.dp)
        ) {
            Column {
                Text(text = label, fontWeight = FontWeight.SemiBold)
                if (message.content.text.isNotBlank()) {
                    Text(text = message.content.text)
                }
                message.content.imageUrls.forEach { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = "Image",
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(180.dp)
                    )
                }
            }
        }
    }
}
