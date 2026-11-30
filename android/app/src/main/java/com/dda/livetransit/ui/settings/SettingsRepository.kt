package com.dda.livetransit.ui.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore("dda_settings")

data class AppSettings(
    val refreshSeconds: Int = 15,
    val backendBaseUrl: String = "https://api.transit.dda.network",
    val historyRetentionHours: Int = 6,
    val locationEnabled: Boolean = false,
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val refreshKey = intPreferencesKey("refresh_seconds")
    private val backendKey = stringPreferencesKey("backend_base_url")
    private val retentionKey = intPreferencesKey("history_retention_hours")
    private val locationKey = booleanPreferencesKey("location_enabled")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { p ->
        AppSettings(
            refreshSeconds = p[refreshKey] ?: 15,
            backendBaseUrl = p[backendKey]?.ifBlank { "https://api.transit.dda.network" } ?: "https://api.transit.dda.network",
            historyRetentionHours = p[retentionKey] ?: 6,
            locationEnabled = p[locationKey] ?: false,
        )
    }

    suspend fun setRefreshSeconds(value: Int) {
        context.settingsDataStore.edit { it[refreshKey] = value.coerceIn(5, 60) }
    }

    suspend fun setBackendBaseUrl(value: String) {
        context.settingsDataStore.edit { it[backendKey] = value.trim() }
    }

    suspend fun setHistoryRetentionHours(value: Int) {
        context.settingsDataStore.edit { it[retentionKey] = value.coerceIn(1, 24) }
    }

    suspend fun setLocationEnabled(value: Boolean) {
        context.settingsDataStore.edit { it[locationKey] = value }
    }
}
