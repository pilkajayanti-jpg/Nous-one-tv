package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nous_one_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val pushAlertsEnabledKey = booleanPreferencesKey("push_alerts_enabled")
    private val lastNotifiedIdKey = stringPreferencesKey("last_notified_id")

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[themeModeKey] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val pushAlertsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[pushAlertsEnabledKey] ?: true
    }

    val lastNotifiedIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[lastNotifiedIdKey]
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setPushAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[pushAlertsEnabledKey] = enabled
        }
    }

    suspend fun setLastNotifiedId(id: String) {
        context.dataStore.edit { prefs ->
            prefs[lastNotifiedIdKey] = id
        }
    }
}
