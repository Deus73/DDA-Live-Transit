package com.dda.livetransit.ui.settings

import android.content.Context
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
    val backendBaseUrl: String = "",
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val refreshKey = intPreferencesKey("refresh_seconds")
    private val backendKey = stringPreferencesKey("backend_base_url")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { p ->
        AppSettings(
            refreshSeconds = p[refreshKey] ?: 15,
            backendBaseUrl = p[backendKey] ?: "",
        )
    }

    suspend fun setRefreshSeconds(value: Int) {
        context.settingsDataStore.edit { it[refreshKey] = value.coerceIn(5, 60) }
    }

    suspend fun setBackendBaseUrl(value: String) {
        context.settingsDataStore.edit { it[backendKey] = value.trim() }
    }
}
