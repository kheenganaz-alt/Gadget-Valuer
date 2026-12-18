package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "gadget_valuer_settings")

class ThemePreferences(private val context: Context) {
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")
    private val alertsEnabledKey = booleanPreferencesKey("alerts_enabled")

    val isDarkMode: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[darkModeKey] ?: false
    }

    val isAlertsEnabled: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[alertsEnabledKey] ?: false
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }

    suspend fun setAlertsEnabled(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[alertsEnabledKey] = enabled
        }
    }
}
