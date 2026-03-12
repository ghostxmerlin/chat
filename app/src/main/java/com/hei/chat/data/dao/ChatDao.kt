package com.hei.chat.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.hei.chat.data.entities.ChatGroupEntity
import com.hei.chat.data.entities.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_groups ORDER BY updatedAt DESC")
    fun observeGroups(): Flow<List<ChatGroupEntity>>

    @Query("SELECT * FROM chat_groups WHERE id = :groupId")
    suspend fun getGroup(groupId: Long): ChatGroupEntity?

    @Query("SELECT * FROM chat_groups WHERE name = :name LIMIT 1")
    suspend fun getGroupByName(name: String): ChatGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: ChatGroupEntity): Long

    @Query("DELETE FROM chat_groups WHERE id = :groupId")
    suspend fun deleteGroup(groupId: Long)

    @Query("SELECT * FROM messages WHERE groupId = :groupId ORDER BY createdAt ASC")
    fun observeMessages(groupId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE groupId = :groupId ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentMessages(groupId: Long, limit: Int): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("DELETE FROM messages WHERE groupId = :groupId")
    suspend fun clearMessages(groupId: Long)

    @Transaction
    suspend fun deleteGroupWithMessages(groupId: Long) {
        clearMessages(groupId)
        deleteGroup(groupId)
    }
}
