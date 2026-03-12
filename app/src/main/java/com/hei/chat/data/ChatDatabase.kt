package com.hei.chat.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.hei.chat.data.dao.ChatDao
import com.hei.chat.data.entities.ChatGroupEntity
import com.hei.chat.data.entities.MessageEntity

@Database(
    entities = [ChatGroupEntity::class, MessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ChatDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao

    companion object {
        fun create(context: Context): ChatDatabase {
            return Room.databaseBuilder(
                context,
                ChatDatabase::class.java,
                "chat.db"
            ).build()
        }
    }
}
