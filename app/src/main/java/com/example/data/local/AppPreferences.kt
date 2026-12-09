package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppPreferencesState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "faunafield_prefs")

class AppPreferences(private val context: Context) {
    private object Keys {
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val RARE_ALERTS = booleanPreferencesKey("rare_alerts")
    }

    val state: Flow<AppPreferencesState> = context.dataStore.data.map { prefs ->
        AppPreferencesState(
            darkMode = prefs[Keys.DARK_MODE] ?: "system",
            language = prefs[Keys.LANGUAGE] ?: "en",
            offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
            rareAlertsEnabled = prefs[Keys.RARE_ALERTS] ?: true
        )
    }

    suspend fun setDarkMode(mode: String) {
        context.dataStore.edit { it[Keys.DARK_MODE] = mode }
    }

    suspend fun setLanguage(code: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setOfflineMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OFFLINE_MODE] = enabled }
    }

    suspend fun setRareAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RARE_ALERTS] = enabled }
    }
}
