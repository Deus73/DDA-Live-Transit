package com.dda.livetransit.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.repository.GtfsStaticRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val staticRepo: GtfsStaticRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings()
    )

    private val _syncStatus = MutableStateFlow("Nog niet gesynchroniseerd")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()
    private val _syncProgress = MutableStateFlow<Float?>(null)
    val syncProgress: StateFlow<Float?> = _syncProgress.asStateFlow()

    fun setRefreshSeconds(value: Int) { viewModelScope.launch { repo.setRefreshSeconds(value) } }
    fun setBackendBaseUrl(value: String) { viewModelScope.launch { repo.setBackendBaseUrl(value) } }
    fun setHistoryRetentionHours(value: Int) { viewModelScope.launch { repo.setHistoryRetentionHours(value) } }
    fun setLocationEnabled(value: Boolean) { viewModelScope.launch { repo.setLocationEnabled(value) } }

    fun syncStaticData() {
        viewModelScope.launch {
            try {
                _syncProgress.value = 0f
                _syncStatus.value = "Bezig met OVapi static..."
                val ovapiFile = File(context.filesDir, "gtfs/gtfs-nl.zip")
                val ovapiHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/ovapi-zeeland.gtfs.zip"
                var ovapi = staticRepo.syncSource("OVapi-NL", ovapiHosted, ovapiFile, onProgress = { read, total ->
                    _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _syncStatus.value = if (total > 0) "OVapi hosted: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "OVapi hosted: ${read / 1024 / 1024}MB"
                }, onParsing = { stage, fraction ->
                    _syncProgress.value = fraction
                    _syncStatus.value = "OVapi parsen: $stage (${(fraction * 100).toInt()}%)"
                })
                if (ovapi.routes.isEmpty()) {
                    _syncProgress.value = 0f
                    _syncStatus.value = "Hosted OVapi niet beschikbaar - fallback naar bron..."
                    ovapi = staticRepo.syncSource("OVapi-NL", BuildConfig.OVAPI_GTFS_STATIC_URL, ovapiFile, onProgress = { read, total ->
                        _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                        _syncStatus.value = if (total > 0) "OVapi static: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "OVapi static: ${read / 1024 / 1024}MB"
                    }, onParsing = { stage, fraction ->
                        _syncProgress.value = fraction
                        _syncStatus.value = "OVapi parsen: $stage (${(fraction * 100).toInt()}%)"
                    })
                }

                val backend = settings.value.backendBaseUrl.trim().trimEnd('/').ifBlank { BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') }
                val delijnHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/delijn-wov-oov.gtfs.zip"
                val delijnFallback = if (backend.isNotBlank()) "$backend/api/v1/feeds/delijn/static" else BuildConfig.DELIJN_STATIC_GTFS_URL
                _syncProgress.value = 0f
                _syncStatus.value = "OVapi klaar (${ovapi.routes.size} routes). Bezig met De Lijn static..."
                val delijnFile = File(context.filesDir, "gtfs/delijn-static.zip")
                var delijn = staticRepo.syncSource("DeLijn", delijnHosted, delijnFile, onProgress = { read, total ->
                    _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _syncStatus.value = if (total > 0) "De Lijn hosted: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "De Lijn hosted: ${read / 1024 / 1024}MB"
                }, onParsing = { stage, fraction ->
                    _syncProgress.value = fraction
                    _syncStatus.value = "De Lijn parsen: $stage (${(fraction * 100).toInt()}%)"
                })
                if (delijn.routes.isEmpty()) {
                    _syncProgress.value = 0f
                    _syncStatus.value = "Hosted De Lijn niet beschikbaar - fallback naar bron..."
                    delijn = staticRepo.syncSource("DeLijn", delijnFallback, delijnFile, onProgress = { read, total ->
                        _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                        _syncStatus.value = if (total > 0) "De Lijn static: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "De Lijn static: ${read / 1024 / 1024}MB"
                    }, onParsing = { stage, fraction ->
                        _syncProgress.value = fraction
                        _syncStatus.value = "De Lijn parsen: $stage (${(fraction * 100).toInt()}%)"
                    })
                }

                _syncProgress.value = null
                _syncStatus.value = "OVapi: ${ovapi.routes.size} routes/${ovapi.stops.size} haltes. De Lijn: ${delijn.routes.size} routes/${delijn.stops.size} haltes."
            } catch (e: Exception) {
                _syncProgress.value = null
                _syncStatus.value = "Sync mislukt: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }
}
