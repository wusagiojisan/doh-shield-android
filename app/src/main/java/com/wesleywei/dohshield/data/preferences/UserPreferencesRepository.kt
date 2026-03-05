package com.wesleywei.dohshield.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wesleywei.dohshield.core.network.DohServers
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

data class UserPreferences(
    val selectedServerId: String = DohServers.CLOUDFLARE.id,
    val selectedServerUrl: String = DohServers.CLOUDFLARE.url,
    val useCustomServer: Boolean = false,
    val customServerUrl: String = "",
    val queryLogEnabled: Boolean = false,
    val excludedApps: Set<String> = emptySet()
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val SELECTED_SERVER_ID = stringPreferencesKey("selected_server_id")
        val SELECTED_SERVER_URL = stringPreferencesKey("selected_server_url")
        val USE_CUSTOM_SERVER = booleanPreferencesKey("use_custom_server")
        val CUSTOM_SERVER_URL = stringPreferencesKey("custom_server_url")
        val QUERY_LOG_ENABLED = booleanPreferencesKey("query_log_enabled")
        val EXCLUDED_APPS = stringSetPreferencesKey("excluded_apps")
    }

    val userPreferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            selectedServerId = prefs[Keys.SELECTED_SERVER_ID] ?: DohServers.CLOUDFLARE.id,
            selectedServerUrl = prefs[Keys.SELECTED_SERVER_URL] ?: DohServers.CLOUDFLARE.url,
            useCustomServer = prefs[Keys.USE_CUSTOM_SERVER] ?: false,
            customServerUrl = prefs[Keys.CUSTOM_SERVER_URL] ?: "",
            queryLogEnabled = prefs[Keys.QUERY_LOG_ENABLED] ?: false,
            excludedApps = prefs[Keys.EXCLUDED_APPS] ?: emptySet()
        )
    }

    suspend fun selectPresetServer(config: com.wesleywei.dohshield.core.network.DohServerConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_SERVER_ID] = config.id
            prefs[Keys.SELECTED_SERVER_URL] = config.url
            prefs[Keys.USE_CUSTOM_SERVER] = false
        }
    }

    suspend fun setCustomServer(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_SERVER_URL] = url
            prefs[Keys.USE_CUSTOM_SERVER] = url.isNotBlank()
        }
    }

    /** 停用自訂伺服器，但保留 URL（方便下次重新啟用） */
    suspend fun disableCustomServer() {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_CUSTOM_SERVER] = false
        }
    }

    suspend fun setQueryLogEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUERY_LOG_ENABLED] = enabled
        }
    }

    suspend fun setExcludedApps(apps: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EXCLUDED_APPS] = apps
        }
    }
}
