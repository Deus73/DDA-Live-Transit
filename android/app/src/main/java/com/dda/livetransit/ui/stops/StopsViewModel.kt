package com.dda.livetransit.ui.stops

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.staticdb.StaticDao
import com.dda.livetransit.core.transit.staticdb.StopEntity
import com.dda.livetransit.ui.favorites.FavoritesRepository
import com.dda.livetransit.ui.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StopsUiState(
    val query: String = "",
    val stops: List<StopEntity> = emptyList(),
    val loading: Boolean = false,
    val message: String? = null,
    val selectedStop: StopEntity? = null,
    val departures: List<Departure> = emptyList(),
    val departuresLoading: Boolean = false,
    val departuresMessage: String? = null,
)

@HiltViewModel
class StopsViewModel @Inject constructor(
    private val dao: StaticDao,
    private val favoritesRepository: FavoritesRepository,
    private val departuresRepository: DeparturesRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(StopsUiState(loading = true))
    val uiState: StateFlow<StopsUiState> = _uiState.asStateFlow()
    val favorites: StateFlow<Set<String>> = favoritesRepository.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    private var searchJob: Job? = null
    private var loadJob: Job? = null

    init { load() }

    fun setQuery(q: String) {
        _uiState.value = _uiState.value.copy(query = q)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(250)
            load(q)
        }
    }

    fun toggleFavorite(stop: StopEntity) {
        viewModelScope.launch { favoritesRepository.toggle("stop:${stop.source}:${stop.stopId}:${stop.name ?: ""}") }
    }

    fun selectStop(stop: StopEntity?) {
        _uiState.value = _uiState.value.copy(selectedStop = stop, departures = emptyList(), departuresMessage = null)
        if (stop != null) loadDepartures(stop)
    }

    fun loadDepartures(stop: StopEntity) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(departuresLoading = true, departuresMessage = null)
            val backend = settingsRepository.settings.first().backendBaseUrl.trim().trimEnd('/').ifBlank { BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') }
            val deps = departuresRepository.fetchOvapiDepartures(stop.stopId, backend)
            _uiState.value = _uiState.value.copy(
                departures = deps,
                departuresLoading = false,
                departuresMessage = if (deps.isEmpty()) "Geen realtime vertrektijden gevonden voor deze halte (OVapi TPC/stopcode match). Sync GTFS en controleer stopcode." else null
            )
        }
    }

    fun load(query: String = _uiState.value.query) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true)
            try {
                val stops = if (query.isBlank()) {
                    dao.allStopsLimited(5000).distinctBy { it.stopId }
                } else {
                    dao.searchStops(query.trim()).distinctBy { it.stopId }
                }
                _uiState.value = _uiState.value.copy(
                    stops = stops,
                    loading = false,
                    message = if (stops.isEmpty()) "Geen haltes gevonden. Sync eerst GTFS static in Instellingen." else null
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.value = _uiState.value.copy(loading = false, message = e.message ?: "Fout bij laden")
            }
        }
    }
}
