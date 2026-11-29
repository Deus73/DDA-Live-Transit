package com.dda.livetransit.ui.livemap

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.filter.RegionTransitFilter
import com.dda.livetransit.core.transit.model.FeedStatus
import com.dda.livetransit.core.transit.model.TransitAlert
import com.dda.livetransit.core.transit.model.TransitVehicle
import com.dda.livetransit.core.transit.repository.TransitRepository
import com.dda.livetransit.core.transit.staticdb.StaticDao
import com.dda.livetransit.ui.settings.AppSettings
import com.dda.livetransit.ui.alerts.AlarmRepository
import com.dda.livetransit.ui.alerts.NotificationHelper
import com.dda.livetransit.ui.history.HistoryPoint
import com.dda.livetransit.ui.history.HistoryRepository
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

data class StaticStop(val name: String, val lat: Double, val lon: Double)

data class LiveMapUiState(
    val vehicles: List<TransitVehicle> = emptyList(),
    val alerts: List<TransitAlert> = emptyList(),
    val feedStatuses: List<FeedStatus> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val selectedVehicleId: String? = null,
    val followSelected: Boolean = false,
    val alarmVehicleId: String? = null,
    val lineFilter: String? = null,
    val lastUpdateEpochSeconds: Long? = null,
    val routeShapes: List<List<Pair<Double, Double>>> = emptyList(),
    val staticStops: List<StaticStop> = emptyList(),
    val useSatellite: Boolean = false,
    val use3D: Boolean = false,
    val locationEnabled: Boolean = false,
)

@HiltViewModel
class LiveMapViewModel @Inject constructor(
    private val application: Application,
    private val repository: TransitRepository,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: HistoryRepository,
    private val staticDao: StaticDao,
    private val alarmRepository: AlarmRepository,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(LiveMapUiState(loading = true))
    val uiState: StateFlow<LiveMapUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    @Volatile private var currentSettings: AppSettings = AppSettings()
    @Volatile private var backoffMs: Long = 0L

    init {
        loadStaticOverlay()
        viewModelScope.launch {
            var first = true
            settingsRepository.settings.collect { s ->
                val changed = first || s.refreshSeconds != currentSettings.refreshSeconds || s.backendBaseUrl != currentSettings.backendBaseUrl
                currentSettings = s
                _uiState.value = _uiState.value.copy(locationEnabled = s.locationEnabled)
                if (changed) startPolling((s.refreshSeconds.coerceIn(5, 60) * 1000L))
                first = false
            }
        }
    }

    fun loadStaticOverlay(lineFilter: String? = _uiState.value.lineFilter) {
        viewModelScope.launch {
            runCatching {
                val filter = lineFilter?.trim()?.takeIf { it.isNotBlank() }
                val routeIds = if (filter != null) {
                    val q = filter.lowercase()
                    staticDao.allRoutes().filter { r ->
                        r.shortName?.lowercase() == q || r.shortName?.lowercase()?.contains(q) == true || r.longName?.lowercase()?.contains(q) == true
                    }.map { it.routeId }
                } else emptyList()

                val stops = if (routeIds.isNotEmpty()) {
                    staticDao.stopsForRoutes(routeIds)
                } else {
                    staticDao.allStopsLimited(3000)
                }.mapNotNull { s ->
                    val lat = s.lat ?: return@mapNotNull null
                    val lon = s.lon ?: return@mapNotNull null
                    if (!RegionTransitFilter.inServiceArea(lat, lon)) return@mapNotNull null
                    StaticStop(s.name ?: s.stopId, lat, lon)
                }.distinctBy { "${it.lat},${it.lon}" }.take(1500)

                val shapes = if (routeIds.isNotEmpty()) {
                    staticDao.shapesForRoutes(routeIds)
                        .groupBy { it.shapeId }
                        .map { (_, pts) -> pts.sortedBy { it.sequence }.map { it.lat to it.lon } }
                        .filter { it.size >= 2 }
                        .take(60)
                } else emptyList()

                _uiState.value = _uiState.value.copy(routeShapes = shapes, staticStops = stops)
            }
        }
    }

    fun startPolling(intervalMs: Long = 15_000L) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                refresh()
                val allFailed = _uiState.value.feedStatuses.isNotEmpty() && _uiState.value.feedStatuses.none { it.ok }
                backoffMs = if (allFailed) (if (backoffMs == 0L) intervalMs else (backoffMs * 2).coerceAtMost(120_000L)) else 0L
                delay(intervalMs + backoffMs)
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
            val inRegion = RegionTransitFilter.filter(allVehicles)
            val filtered = when {
                filter.isNullOrBlank() -> inRegion
                else -> inRegion.filter { v ->
                    val f = filter.lowercase()
                    v.lineNumber?.lowercase() == f || v.routeId?.lowercase()?.contains(f) == true || v.destination?.lowercase()?.contains(f) == true
                }
            }
            var alarmId = _uiState.value.alarmVehicleId
            if (alarmId != null) {
                val hit = allVehicles.firstOrNull { it.id == alarmId }
                if (hit != null) {
                    NotificationHelper.notify(getApplication(), alarmId.hashCode(), "Busalarm", "Lijn ${hit.lineNumber ?: "?"} gezien (${hit.operator})")
                    alarmId = null
                }
            }
            val nowTs = System.currentTimeMillis() / 1000
            val historyPoints = filtered.mapNotNull { v ->
                val lat = v.latitude ?: return@mapNotNull null
                val lon = v.longitude ?: return@mapNotNull null
                HistoryPoint(ts = v.lastUpdateEpochSeconds ?: nowTs, vehicleId = v.id, line = v.lineNumber, lat = lat, lon = lon, source = v.operator)
            }
            if (historyPoints.isNotEmpty()) runCatching { historyRepository.append(historyPoints, currentSettings.historyRetentionHours) }
            _uiState.value = _uiState.value.copy(
                vehicles = filtered,
                alerts = allAlerts,
                feedStatuses = statuses,
                loading = false,
                error = statuses.firstOrNull { !it.ok }?.lastError,
                lastUpdateEpochSeconds = nowTs,
                alarmVehicleId = alarmId,
            )
        }
    }

    fun selectVehicle(vehicleId: String?) {
        _uiState.value = _uiState.value.copy(selectedVehicleId = vehicleId, followSelected = if (vehicleId == null) false else _uiState.value.followSelected)
    }

    fun toggleFollow() {
        _uiState.value = _uiState.value.copy(followSelected = !_uiState.value.followSelected)
    }

    fun toggleAlarmForSelected() {
        val selected = _uiState.value.selectedVehicleId ?: return
        val current = _uiState.value.alarmVehicleId
        val newId = if (current == selected) null else selected
        _uiState.value = _uiState.value.copy(alarmVehicleId = newId)
        viewModelScope.launch {
            if (newId != null) {
                val line = _uiState.value.vehicles.firstOrNull { it.id == newId }?.lineNumber
                alarmRepository.setAlarm(newId, line)
            } else {
                alarmRepository.clear()
            }
        }
    }

    fun setLineFilter(filter: String?) {
        _uiState.value = _uiState.value.copy(lineFilter = filter)
        loadStaticOverlay(filter)
        refresh()
    }

    fun toggleSatellite() { _uiState.value = _uiState.value.copy(useSatellite = !_uiState.value.useSatellite) }
    fun toggle3D() { _uiState.value = _uiState.value.copy(use3D = !_uiState.value.use3D) }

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
