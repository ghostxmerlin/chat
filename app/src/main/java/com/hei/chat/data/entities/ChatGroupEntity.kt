package com.hei.chat.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_groups")
data class ChatGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long
)
