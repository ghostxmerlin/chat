package com.hei.chat.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("chat_settings")

class SettingsDataStore(private val context: Context) {
    private val baseUrlKey = stringPreferencesKey("base_url")
    private val apiKeyKey = stringPreferencesKey("api_key")
    private val accessTokenKey = stringPreferencesKey("access_token")
    private val modelKey = stringPreferencesKey("model")
    private val singleMainChatKey = booleanPreferencesKey("single_main_chat")
    private val userNameKey = stringPreferencesKey("user_name")
    private val agentNameKey = stringPreferencesKey("agent_name")

    fun observeSettings(defaults: AppConfig): Flow<AppConfig> {
        return context.dataStore.data.map { prefs ->
            AppConfig(
                baseUrl = prefs[baseUrlKey] ?: defaults.baseUrl,
                apiKey = prefs[apiKeyKey] ?: defaults.apiKey,
                accessToken = prefs[accessTokenKey] ?: defaults.accessToken,
                model = prefs[modelKey] ?: defaults.model,
                singleMainChat = prefs[singleMainChatKey] ?: defaults.singleMainChat,
                userName = prefs[userNameKey] ?: defaults.userName,
                agentName = prefs[agentNameKey] ?: defaults.agentName
            )
        }
    }

    suspend fun updateSettings(config: AppConfig) {
        context.dataStore.edit { prefs ->
            prefs[baseUrlKey] = config.baseUrl
            prefs[apiKeyKey] = config.apiKey
            prefs[accessTokenKey] = config.accessToken
            prefs[modelKey] = config.model
            prefs[singleMainChatKey] = config.singleMainChat
            prefs[userNameKey] = config.userName
            prefs[agentNameKey] = config.agentName
        }
    }
}


data class AppConfig(
    val baseUrl: String,
    val apiKey: String,
    val accessToken: String,
    val model: String,
    val singleMainChat: Boolean,
    val userName: String,
    val agentName: String
)
