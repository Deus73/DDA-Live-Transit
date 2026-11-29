package com.dda.livetransit.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

    fun setRefreshSeconds(value: Int) { viewModelScope.launch { repo.setRefreshSeconds(value) } }
    fun setBackendBaseUrl(value: String) { viewModelScope.launch { repo.setBackendBaseUrl(value) } }

    fun syncLine42Static() {
        viewModelScope.launch {
            _syncStatus.value = "Bezig met downloaden/parsen van GTFS static..."
            val url = "https://gtfs.ovapi.nl/nl/gtfs-nl.zip"
            val cache = File(context.filesDir, "gtfs/gtfs-nl.zip")
            val file = staticRepo.downloadIfNeeded(url, cache)
            if (file == null) {
                _syncStatus.value = "Download mislukt"
                return@launch
            }
            val data = staticRepo.loadLine42Subset(file)
            _syncStatus.value = "Lijn 42 subset: ${data.routes.size} routes, ${data.stops.size} haltes, ${data.trips.size} trips, ${data.shapes.size} shape-punten"
        }
    }
}
