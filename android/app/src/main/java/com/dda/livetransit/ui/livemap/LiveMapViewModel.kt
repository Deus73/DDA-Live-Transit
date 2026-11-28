package com.dda.livetransit.ui.livemap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.filter.Line42Filter
import com.dda.livetransit.core.transit.model.FeedStatus
import com.dda.livetransit.core.transit.model.TransitVehicle
import com.dda.livetransit.core.transit.repository.TransitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LiveMapUiState(
    val vehicles: List<TransitVehicle> = emptyList(),
    val feedStatuses: List<FeedStatus> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val selectedVehicleId: String? = null,
    val lineFilter: String? = "42",
    val lastUpdateEpochSeconds: Long? = null,
)

@HiltViewModel
class LiveMapViewModel @Inject constructor(
    private val repository: TransitRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveMapUiState(loading = true))
    val uiState: StateFlow<LiveMapUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null

    init {
        startPolling()
    }

    fun startPolling(intervalMs: Long = 15_000L) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                refresh()
                delay(intervalMs)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            val (vehicles, status) = repository.fetchVehicles(BuildConfig.OVAPI_VEHICLE_POSITIONS_URL, "OVapi-NL")
            val filter = _uiState.value.lineFilter?.trim()
            val filtered = when {
                filter.isNullOrBlank() -> vehicles
                filter == "42" -> Line42Filter.filter(vehicles)
                else -> vehicles.filter { v ->
                    val f = filter.lowercase()
                    v.lineNumber?.lowercase() == f || v.routeId?.lowercase()?.contains(f) == true
                }
            }
            _uiState.value = _uiState.value.copy(
                vehicles = filtered,
                feedStatuses = listOf(status),
                loading = false,
                error = status.lastError,
                lastUpdateEpochSeconds = System.currentTimeMillis() / 1000,
            )
        }
    }

    fun selectVehicle(vehicleId: String?) {
        _uiState.value = _uiState.value.copy(selectedVehicleId = vehicleId)
    }

    fun setLineFilter(filter: String?) {
        _uiState.value = _uiState.value.copy(lineFilter = filter)
        refresh()
    }
}
