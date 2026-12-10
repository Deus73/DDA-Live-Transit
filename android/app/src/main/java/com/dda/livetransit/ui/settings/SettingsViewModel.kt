package com.dda.livetransit.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.BuildConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val syncManager: GtfsSyncManager,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings()
    )

    val syncStatus: StateFlow<String> = syncManager.syncStatus
    val syncProgress: StateFlow<Float?> = syncManager.syncProgress

    private val _updateStatus = MutableStateFlow("")
    val updateStatus: StateFlow<String> = _updateStatus.asStateFlow()
    private val _updateUrl = MutableStateFlow<String?>(null)
    val updateUrl: StateFlow<String?> = _updateUrl.asStateFlow()

    fun setRefreshSeconds(value: Int) { viewModelScope.launch { repo.setRefreshSeconds(value) } }
    fun setBackendBaseUrl(value: String) { viewModelScope.launch { repo.setBackendBaseUrl(value) } }
    fun setHistoryRetentionHours(value: Int) { viewModelScope.launch { repo.setHistoryRetentionHours(value) } }
    fun setLocationEnabled(value: Boolean) { viewModelScope.launch { repo.setLocationEnabled(value) } }
    fun setShowBusStops(value: Boolean) { viewModelScope.launch { repo.setShowBusStops(value) } }
    fun setShowBusRoutes(value: Boolean) { viewModelScope.launch { repo.setShowBusRoutes(value) } }
    fun setShowTrainStops(value: Boolean) { viewModelScope.launch { repo.setShowTrainStops(value) } }
    fun setShowTrainRoutes(value: Boolean) { viewModelScope.launch { repo.setShowTrainRoutes(value) } }
    fun setShowHuub(value: Boolean) { viewModelScope.launch { repo.setShowHuub(value) } }
    fun setShowTrails(value: Boolean) { viewModelScope.launch { repo.setShowTrails(value) } }
    fun setBeepSoundIndex(value: Int) { viewModelScope.launch { repo.setBeepSoundIndex(value) } }
    fun setBeepVolume(value: Int) { viewModelScope.launch { repo.setBeepVolume(value) } }
    fun setThemeMode(value: String) { viewModelScope.launch { repo.setThemeMode(value) } }

    fun setAppIconId(value: String) { viewModelScope.launch { repo.setAppIconId(value) } }

    fun checkForUpdates(onUpdateUrl: (String) -> Unit = {}) {
        viewModelScope.launch {
            _updateStatus.value = "Controleren..."
            _updateUrl.value = null
            try {
                val json = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    java.net.URL("https://transit.dda.network/app/version.json?ts=${System.currentTimeMillis()}").readText()
                }
                val obj = org.json.JSONObject(json)
                val latest = obj.optString("version", "")
                val url = obj.optString("apkUrl", "https://transit.dda.network/app/dda-live-transit.apk")
                val notes = obj.optString("releaseNotes", "")
                val current = BuildConfig.VERSION_NAME
                val currentCode = BuildConfig.VERSION_CODE
                val latestCode = obj.optInt("versionCode", 0)
                val hasUpdate = if (latestCode > 0) latestCode > currentCode else (latest.isNotBlank() && latest != current && latest > current)
                if (hasUpdate) {
                    _updateStatus.value = "Update beschikbaar: v$latest (huidig v$current)" + if (notes.isNotBlank()) "\n$notes" else ""
                    _updateUrl.value = url
                } else {
                    _updateStatus.value = "Je hebt de nieuwste versie (v$current)."
                }
            } catch (e: Exception) {
                _updateStatus.value = "Update-check mislukt: ${e.message ?: "onbekend"}"
            }
        }
    }

    fun syncStaticData() {
        syncManager.sync()
    }
}
