package com.hei.chat

import android.content.Context
import com.hei.chat.api.OpenAiClient
import com.hei.chat.data.ChatDatabase
import com.hei.chat.data.ChatRepository
import com.hei.chat.data.SettingsDataStore

class AppContainer(context: Context) {
    private val database = ChatDatabase.create(context)
    private val settingsDataStore = SettingsDataStore(context)
    private val apiClient = OpenAiClient()

    val repository = ChatRepository(
        database = database,
        settingsDataStore = settingsDataStore,
        apiClient = apiClient,
        appContext = context.applicationContext
    )
}
