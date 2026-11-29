package com.dda.livetransit.ui.livemap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.filter.Line42Filter
import com.dda.livetransit.core.transit.model.FeedStatus
import com.dda.livetransit.core.transit.model.TransitAlert
import com.dda.livetransit.core.transit.model.TransitVehicle
import com.dda.livetransit.core.transit.repository.TransitRepository
import com.dda.livetransit.ui.settings.AppSettings
import com.dda.livetransit.ui.settings.SettingsRepository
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
    val alerts: List<TransitAlert> = emptyList(),
    val feedStatuses: List<FeedStatus> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val selectedVehicleId: String? = null,
    val followSelected: Boolean = false,
    val lineFilter: String? = "42",
    val lastUpdateEpochSeconds: Long? = null,
)

@HiltViewModel
class LiveMapViewModel @Inject constructor(
    private val repository: TransitRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveMapUiState(loading = true))
    val uiState: StateFlow<LiveMapUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    @Volatile private var currentSettings: AppSettings = AppSettings()

    init {
        viewModelScope.launch {
            var first = true
            settingsRepository.settings.collect { s ->
                val changed = first || s.refreshSeconds != currentSettings.refreshSeconds || s.backendBaseUrl != currentSettings.backendBaseUrl
                currentSettings = s
                if (changed) startPolling((s.refreshSeconds.coerceIn(5, 60) * 1000L))
                first = false
            }
        }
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

            val results = mutableListOf<Pair<List<TransitVehicle>, FeedStatus>>()
            results += repository.fetchVehicles(BuildConfig.OVAPI_VEHICLE_POSITIONS_URL, "OVapi-NL")

            val backend = currentSettings.backendBaseUrl.trim().trimEnd('/').ifBlank { BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') }
            if (backend.isNotBlank()) {
                results += repository.fetchVehicles("$backend/api/v1/feeds/delijn/vehicle-positions", "DeLijn")
            }

            val allVehicles = dedupeVehicles(results.flatMap { it.first })
            val statuses = results.map { it.second }
            val allAlerts = mutableListOf<TransitAlert>()
            allAlerts += repository.fetchAlerts(BuildConfig.OVAPI_ALERTS_URL, "OVapi-NL")
            if (backend.isNotBlank()) {
                allAlerts += repository.fetchAlerts("$backend/api/v1/feeds/delijn/alerts", "DeLijn")
            }
            val filter = _uiState.value.lineFilter?.trim()
            val filtered = when {
                filter.isNullOrBlank() -> allVehicles
                filter == "42" -> Line42Filter.filter(allVehicles)
                else -> allVehicles.filter { v ->
                    val f = filter.lowercase()
                    v.lineNumber?.lowercase() == f || v.routeId?.lowercase()?.contains(f) == true
                }
            }
            _uiState.value = _uiState.value.copy(
                vehicles = filtered,
                alerts = allAlerts,
                feedStatuses = statuses,
                loading = false,
                error = statuses.firstOrNull { !it.ok }?.lastError,
                lastUpdateEpochSeconds = System.currentTimeMillis() / 1000,
            )
        }
    }

    fun selectVehicle(vehicleId: String?) {
        _uiState.value = _uiState.value.copy(selectedVehicleId = vehicleId, followSelected = if (vehicleId == null) false else _uiState.value.followSelected)
    }

    fun toggleFollow() {
        _uiState.value = _uiState.value.copy(followSelected = !_uiState.value.followSelected)
    }

    fun setLineFilter(filter: String?) {
        _uiState.value = _uiState.value.copy(lineFilter = filter)
        refresh()
    }

    private fun dedupeVehicles(vehicles: List<TransitVehicle>): List<TransitVehicle> {
        val byKey = LinkedHashMap<String, TransitVehicle>()
        for (v in vehicles) {
            val key = listOf(v.operator.lowercase(), v.tripId ?: "", v.routeId ?: "", v.lineNumber ?: "", v.directionId?.toString() ?: "").joinToString("|")
            val existing = byKey[key]
            if (existing == null) byKey[key] = v
            else {
                val newer = (v.lastUpdateEpochSeconds ?: 0L) >= (existing.lastUpdateEpochSeconds ?: 0L)
                byKey[key] = if (newer) v else existing
            }
        }
        return byKey.values.toList()
    }
}
