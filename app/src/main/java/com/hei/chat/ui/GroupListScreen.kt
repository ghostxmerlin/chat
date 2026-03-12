package com.hei.chat.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hei.chat.data.entities.ChatGroupEntity

@Composable
fun GroupListScreen(
    padding: PaddingValues,
    groups: List<ChatGroupEntity>,
    onSelect: (Long) -> Unit,
    onNewChat: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(onClick = onNewChat) {
            Text(text = "New chat")
        }
        if (groups.isEmpty()) {
            Text(text = "No chats yet. Start a new chat to begin.")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups) { group ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(group.id) }
                ) {
                    Text(
                        text = group.name,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}
