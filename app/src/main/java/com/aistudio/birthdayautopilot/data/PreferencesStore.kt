package com.aistudio.birthdayautopilot.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "birthday_autopilot_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val USE_DARK_THEME = booleanPreferencesKey("use_dark_theme")
        val FOLLOW_SYSTEM_THEME = booleanPreferencesKey("follow_system_theme")
    }

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    val followSystemTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FOLLOW_SYSTEM_THEME] ?: true
    }

    val useDarkTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.USE_DARK_THEME] ?: false
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemePreference(followSystem: Boolean, dark: Boolean) {
        context.dataStore.edit {
            it[Keys.FOLLOW_SYSTEM_THEME] = followSystem
            it[Keys.USE_DARK_THEME] = dark
        }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
