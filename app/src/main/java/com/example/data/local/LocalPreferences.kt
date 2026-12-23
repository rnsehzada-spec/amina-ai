package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aminaDataStore by preferencesDataStore(name = "amina_local_prefs")

class LocalPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val LAST_WEATHER_CITY = stringPreferencesKey("last_weather_city")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
    }

    val themeMode: Flow<String> = context.aminaDataStore.data.map { prefs ->
        prefs[Keys.THEME_MODE] ?: "DARK"
    }

    val wakeWordEnabled: Flow<Boolean> = context.aminaDataStore.data.map { prefs ->
        prefs[Keys.WAKE_WORD_ENABLED] ?: false
    }

    val lastWeatherCity: Flow<String> = context.aminaDataStore.data.map { prefs ->
        prefs[Keys.LAST_WEATHER_CITY] ?: "New Delhi"
    }

    val preferredLanguage: Flow<String> = context.aminaDataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_LANGUAGE] ?: "AUTO"
    }

    suspend fun setThemeMode(mode: String) {
        context.aminaDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.aminaDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setLastWeatherCity(city: String) {
        context.aminaDataStore.edit { it[Keys.LAST_WEATHER_CITY] = city.trim().take(100) }
    }

    suspend fun setPreferredLanguage(lang: String) {
        context.aminaDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = lang }
    }
}
