package com.omnihome.launcher.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.omnihome.launcher.data.model.LauncherSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.omniDataStore: DataStore<Preferences> by preferencesDataStore(name = "omnihome_prefs")

class LauncherPreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        coerceInputValues = true
    }

    private val settingsKey = stringPreferencesKey("launcher_settings_v2")

    val settingsFlow: Flow<LauncherSettings> = context.omniDataStore.data.map { prefs ->
        val raw = prefs[settingsKey]
        if (raw.isNullOrBlank()) {
            LauncherSettings()
        } else {
            runCatching { json.decodeFromString<LauncherSettings>(raw) }
                .getOrElse { LauncherSettings() }
        }
    }

    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        context.omniDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                runCatching { json.decodeFromString<LauncherSettings>(it) }.getOrNull()
            } ?: LauncherSettings()
            val updated = transform(current)
            prefs[settingsKey] = json.encodeToString(updated)
        }
    }

    suspend fun exportBackupJson(): String {
        val current = settingsFlow.first()
        return json.encodeToString(current)
    }

    suspend fun importBackupJson(rawJson: String): Result<Unit> = runCatching {
        val parsed = json.decodeFromString<LauncherSettings>(rawJson)
        context.omniDataStore.edit { prefs ->
            prefs[settingsKey] = json.encodeToString(parsed)
        }
    }
}
