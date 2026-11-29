package com.dda.livetransit.ui.stops

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.core.transit.staticdb.StaticDao
import com.dda.livetransit.core.transit.staticdb.StopEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StopsUiState(
    val query: String = "",
    val stops: List<StopEntity> = emptyList(),
    val loading: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class StopsViewModel @Inject constructor(
    private val dao: StaticDao,
) : ViewModel() {
    private val _uiState = MutableStateFlow(StopsUiState(loading = true))
    val uiState: StateFlow<StopsUiState> = _uiState.asStateFlow()

    init { load() }

    fun setQuery(q: String) {
        _uiState.value = _uiState.value.copy(query = q)
        load(q)
    }

    fun load(query: String = _uiState.value.query) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true)
            try {
                val stops = if (query.isBlank()) {
                    val routeIds = dao.routesByShortName("42").map { it.routeId }
                    if (routeIds.isEmpty()) emptyList() else dao.stopsForRoutes(routeIds).distinctBy { it.stopId }
                } else {
                    dao.searchStops(query).distinctBy { it.stopId }
                }
                _uiState.value = _uiState.value.copy(
                    stops = stops,
                    loading = false,
                    message = if (stops.isEmpty()) "Geen haltes gevonden. Sync eerst GTFS static in Instellingen." else null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(loading = false, message = e.message ?: "Fout bij laden")
            }
        }
    }
}
