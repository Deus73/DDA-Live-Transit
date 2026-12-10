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
    val showBusStops: Boolean = true,
    val showBusRoutes: Boolean = true,
    val showTrainStops: Boolean = true,
    val showTrainRoutes: Boolean = true,
    val showHuub: Boolean = true,
    val showTrails: Boolean = false,
    val beepSoundIndex: Int = 0,
    val beepVolume: Int = 100,
    val themeMode: String = "system", // system, light, dark
    val appIconId: String = "icon01",
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val refreshKey = intPreferencesKey("refresh_seconds")
    private val backendKey = stringPreferencesKey("backend_base_url")
    private val retentionKey = intPreferencesKey("history_retention_hours")
    private val locationKey = booleanPreferencesKey("location_enabled")
    private val showBusStopsKey = booleanPreferencesKey("show_bus_stops")
    private val showBusRoutesKey = booleanPreferencesKey("show_bus_routes")
    private val showTrainStopsKey = booleanPreferencesKey("show_train_stops")
    private val showTrainRoutesKey = booleanPreferencesKey("show_train_routes")
    private val showHuubKey = booleanPreferencesKey("show_huub")
    private val showTrailsKey = booleanPreferencesKey("show_trails")
    private val beepSoundIndexKey = intPreferencesKey("beep_sound_index")
    private val beepVolumeKey = intPreferencesKey("beep_volume")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val appIconIdKey = stringPreferencesKey("app_icon_id")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { p ->
        AppSettings(
            refreshSeconds = p[refreshKey] ?: 15,
            backendBaseUrl = p[backendKey]?.ifBlank { "https://api.transit.dda.network" } ?: "https://api.transit.dda.network",
            historyRetentionHours = p[retentionKey] ?: 6,
            locationEnabled = p[locationKey] ?: false,
            showBusStops = p[showBusStopsKey] ?: true,
            showBusRoutes = p[showBusRoutesKey] ?: true,
            showTrainStops = p[showTrainStopsKey] ?: true,
            showTrainRoutes = p[showTrainRoutesKey] ?: true,
            showHuub = p[showHuubKey] ?: true,
            showTrails = p[showTrailsKey] ?: false,
            beepSoundIndex = (p[beepSoundIndexKey] ?: 0).coerceIn(0, 1),
            beepVolume = (p[beepVolumeKey] ?: 80).coerceIn(0, 100),
            themeMode = p[themeModeKey]?.takeIf { it in setOf("system","light","dark") } ?: "system",
            appIconId = p[appIconIdKey]?.takeIf { it in setOf("icon01","icon02","icon03","icon04","icon05","icon06","icon07","icon08","icon09","icon10") } ?: "icon01",
        )
    }

    suspend fun setRefreshSeconds(value: Int) { context.settingsDataStore.edit { it[refreshKey] = value.coerceIn(5, 60) } }
    suspend fun setBackendBaseUrl(value: String) { context.settingsDataStore.edit { it[backendKey] = value.trim() } }
    suspend fun setHistoryRetentionHours(value: Int) { context.settingsDataStore.edit { it[retentionKey] = value.coerceIn(1, 24) } }
    suspend fun setLocationEnabled(value: Boolean) { context.settingsDataStore.edit { it[locationKey] = value } }
    suspend fun setShowBusStops(value: Boolean) { context.settingsDataStore.edit { it[showBusStopsKey] = value } }
    suspend fun setShowBusRoutes(value: Boolean) { context.settingsDataStore.edit { it[showBusRoutesKey] = value } }
    suspend fun setShowTrainStops(value: Boolean) { context.settingsDataStore.edit { it[showTrainStopsKey] = value } }
    suspend fun setShowTrainRoutes(value: Boolean) { context.settingsDataStore.edit { it[showTrainRoutesKey] = value } }
    suspend fun setShowHuub(value: Boolean) { context.settingsDataStore.edit { it[showHuubKey] = value } }
    suspend fun setShowTrails(value: Boolean) { context.settingsDataStore.edit { it[showTrailsKey] = value } }
    suspend fun setBeepSoundIndex(value: Int) { context.settingsDataStore.edit { it[beepSoundIndexKey] = value.coerceIn(0, 1) } }
    suspend fun setBeepVolume(value: Int) { context.settingsDataStore.edit { it[beepVolumeKey] = value.coerceIn(0, 100) } }
    suspend fun setThemeMode(value: String) { context.settingsDataStore.edit { it[themeModeKey] = value } }
    suspend fun setAppIconId(value: String) { context.settingsDataStore.edit { it[appIconIdKey] = value } }
}
