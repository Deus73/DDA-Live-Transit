package com.dda.livetransit.ui.livemap

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.filter.RegionTransitFilter
import com.dda.livetransit.core.transit.filter.ServiceCalendarFilter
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
import com.dda.livetransit.ui.settings.GtfsSyncManager
import com.dda.livetransit.ui.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class StaticStop(val stopId: String, val name: String, val lat: Double, val lon: Double, val kind: String = "bus", val stopIds: List<String> = listOf(stopId), val routeCount: Int = 1) // bus, train, hub

data class NextDeparture(
    val departureTime: String,
    val stopName: String,
    val lat: Double?,
    val lon: Double?,
    val headsign: String?,
    val routeShortName: String?,
)

data class StopDeparture(
    val departureTime: String,
    val headsign: String?,
    val routeShortName: String?,
    val routeLongName: String? = null,
    val realtime: Boolean = false,
    val sourceLabel: String? = null,
    val isLastOfDay: Boolean = false,
)

data class NearbyStop(
    val stop: StaticStop,
    val distanceMeters: Float,
    val walkMinutes: Int,
    val departures: List<StopDeparture> = emptyList(),
    val walkRoute: List<Pair<Double, Double>> = emptyList(),
)

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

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
    val mapMode: String = "normal", // normal, satellite, dark, terrain
    val use3D: Boolean = false,
    val locationEnabled: Boolean = false,
    val routeFocusNonce: Int = 0,
    val userRouteDistanceMeters: Double? = null,
    val nextDepartures: List<NextDeparture> = emptyList(),
    val selectedStop: StaticStop? = null,
    val stopDepartures: List<StopDeparture> = emptyList(),
    val showVehicleRoutes: Boolean = false,
    val nearbyStops: List<NearbyStop> = emptyList(),
    val nearbyLoading: Boolean = false,
    val nearbyPanelOpen: Boolean = false,
    val stopRouteShapes: List<List<Pair<Double, Double>>> = emptyList(),
    val showBusStops: Boolean = true,
    val showBusRoutes: Boolean = true,
    val showTrainStops: Boolean = true,
    val showTrainRoutes: Boolean = true,
    val vehicleModeFilter: String = "all", // all|bus|train (UI not wired yet)
    val busCount: Int = 0,
    val trainCount: Int = 0,
    val showHuub: Boolean = true,
    val showTrails: Boolean = false,
    val vehicleTrails: List<List<Pair<Double, Double>>> = emptyList(),
    val tripPlanResult: String? = null,
    val tripPlanLoading: Boolean = false,
    val tripPlanDestName: String? = null,
    val tripPlanDestLat: Double? = null,
    val tripPlanDestLon: Double? = null,
    val beepSoundIndex: Int = 0,
    val beepVolume: Int = 80,
    val allVehicles: List<TransitVehicle> = emptyList(),
    val backendBaseUrl: String = "",
)

@HiltViewModel
class LiveMapViewModel @Inject constructor(
    private val application: Application,
    private val repository: TransitRepository,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: HistoryRepository,
    private val staticDao: StaticDao,
    private val alarmRepository: AlarmRepository,
    private val gtfsSyncManager: GtfsSyncManager,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(LiveMapUiState(loading = true))
    val uiState: StateFlow<LiveMapUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    private var overlayJob: Job? = null
    private val refreshMutex = Mutex()
    @Volatile private var currentSettings: AppSettings = AppSettings()
    @Volatile private var backoffMs: Long = 0L
    private val trailPoints = mutableMapOf<String, MutableList<Pair<Double, Double>>>()
    @Volatile private var visibleBbox: DoubleArray? = null // minLat,minLon,maxLat,maxLon
    @Volatile private var lastOverlayBbox: DoubleArray? = null
    @Volatile private var lastOverlayBboxMs: Long = 0L

    fun reportVisibleBbox(minLat: Double, minLon: Double, maxLat: Double, maxLon: Double) {
        visibleBbox = doubleArrayOf(minLat, minLon, maxLat, maxLon)
        val now = System.currentTimeMillis()
        if (now - lastOverlayBboxMs < 5000L) return
        if (!_uiState.value.lineFilter.isNullOrBlank()) return
        val prev = lastOverlayBbox
        val centerLat = (minLat + maxLat) / 2
        val centerLon = (minLon + maxLon) / 2
        val moved = prev == null || kotlin.math.abs(centerLat - (prev[0] + prev[2]) / 2) > 0.03 || kotlin.math.abs(centerLon - (prev[1] + prev[3]) / 2) > 0.03
        if (moved) {
            lastOverlayBbox = visibleBbox
            lastOverlayBboxMs = now
            loadStaticOverlay()
        }
    }

    init {
        loadStaticOverlay()
        viewModelScope.launch {
            var wasSyncing = gtfsSyncManager.isSyncing.value
            gtfsSyncManager.isSyncing.collect { syncing ->
                if (wasSyncing && !syncing) {
                    loadStaticOverlay()
                }
                wasSyncing = syncing
            }
        }
        viewModelScope.launch {
            var first = true
            settingsRepository.settings.collect { s ->
                val changed = first || s.refreshSeconds != currentSettings.refreshSeconds || s.backendBaseUrl != currentSettings.backendBaseUrl
                currentSettings = s
                val trails = if (s.showTrails) _uiState.value.vehicles.mapNotNull { v -> trailPoints[v.id]?.takeIf { it.size >= 2 }?.toList() } else emptyList()
                _uiState.value = _uiState.value.copy(
                    locationEnabled = s.locationEnabled,
                    showBusStops = s.showBusStops,
                    showBusRoutes = s.showBusRoutes,
                    showTrainStops = s.showTrainStops,
                    showTrainRoutes = s.showTrainRoutes,
                    showHuub = s.showHuub,
                    showTrails = s.showTrails,
                    vehicleTrails = trails,
                    beepSoundIndex = s.beepSoundIndex,
                    beepVolume = s.beepVolume,
                    backendBaseUrl = s.backendBaseUrl.trim().trimEnd('/').ifBlank { com.dda.livetransit.BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') },
                )
                if (changed) startPolling((s.refreshSeconds.coerceIn(5, 60) * 1000L))
                first = false
            }
        }
    }

    fun loadStaticOverlay(lineFilter: String? = _uiState.value.lineFilter) {
        overlayJob?.cancel()
        overlayJob = viewModelScope.launch {
            runCatching {
                val filter = lineFilter?.trim()?.takeIf { it.isNotBlank() }
                val showRoutes = _uiState.value.showVehicleRoutes
                val vehicleHints = if (filter == null && showRoutes) _uiState.value.vehicles.mapNotNull { it.lineNumber?.trim()?.lowercase() }.distinct().take(40) else emptyList()
                val nowTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
                val (routeIds, rawStops, rawShapes, nextDeps) = withContext(Dispatchers.IO) {
                    val allRoutes = if (filter != null || vehicleHints.isNotEmpty()) staticDao.allRoutes() else emptyList()
                    val routeIds = when {
                        filter != null -> {
                            val q = filter.lowercase()
                            var ids = allRoutes.filter { r -> r.shortName?.lowercase() == q || r.shortName?.lowercase()?.contains(q) == true || r.longName?.lowercase()?.contains(q) == true }.map { it.routeId }
                            if (ids.isEmpty()) ids = staticDao.routeIdsByHeadsign(filter.trim())
                            ids
                        }
                        vehicleHints.isNotEmpty() -> {
                            val hintSet = vehicleHints.toSet()
                            allRoutes.filter { r -> val sn = r.shortName?.lowercase(); sn != null && (sn in hintSet || hintSet.any { h -> sn.contains(h) || h.contains(sn) }) }.take(30).map { it.routeId }
                        }
                        else -> emptyList()
                    }
                    val stops = if (routeIds.isNotEmpty()) staticDao.stopsForRoutes(routeIds) else staticDao.allStops()
                    val shapes = if (routeIds.isNotEmpty()) staticDao.shapesForRoutes(routeIds) else emptyList()
                    val next = if (routeIds.isNotEmpty()) {
                        val rows = staticDao.nextDeparturesForRoutes(routeIds, nowTime, 30).toMutableList()
                        val today = java.time.LocalDate.now()
                        val tomorrow = today.plusDays(1)
                        val ymd = today.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
                        val dow = today.dayOfWeek.value
                        val ymdTomorrow = tomorrow.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
                        val dowTomorrow = tomorrow.dayOfWeek.value
                        if (nowTime >= "18:00:00") {
                            rows += staticDao.nextDeparturesForRoutes(routeIds, "00:00:00", 30).filter { (it.departureTime ?: "99") < "06:00:00" }
                        }
                        val serviceIds = rows.mapNotNull { it.serviceId }.distinct()
                        val cal = if (serviceIds.isNotEmpty()) staticDao.calendarForServices(serviceIds).groupBy { it.serviceId } else emptyMap()
                        val calDatesToday = if (serviceIds.isNotEmpty()) staticDao.calendarDatesForServices(serviceIds, ymd).groupBy { it.serviceId } else emptyMap()
                        val calDatesTomorrow = if (serviceIds.isNotEmpty()) staticDao.calendarDatesForServices(serviceIds, ymdTomorrow).groupBy { it.serviceId } else emptyMap()
                        val hasCalendarData = cal.isNotEmpty() || calDatesToday.isNotEmpty() || calDatesTomorrow.isNotEmpty()
                        rows.mapNotNull { r ->
                            val dep = r.departureTime ?: return@mapNotNull null
                            val isEarlyMorning = dep < "06:00:00"
                            val useTomorrow = nowTime >= "18:00:00" && isEarlyMorning
                            val active = if (useTomorrow) {
                                ServiceCalendarFilter.isActiveOn(r.serviceId, ymdTomorrow, dowTomorrow, cal, calDatesTomorrow, hasCalendarData)
                            } else {
                                ServiceCalendarFilter.isActiveOn(r.serviceId, ymd, dow, cal, calDatesToday, hasCalendarData)
                            }
                            if (!active) return@mapNotNull null
                            val sortKey = if (useTomorrow) 24 * 3600 + dep.substring(0, 2).toInt() * 3600 + dep.substring(3, 5).toInt() * 60 else dep.substring(0, 2).toInt() * 3600 + dep.substring(3, 5).toInt() * 60
                            Triple(sortKey, dep, r)
                        }.sortedBy { it.first }.distinctBy { "${it.third.stopId}|${it.second}|${it.third.routeShortName}" }.take(8).map { (_, dep, r) ->
                            NextDeparture(com.dda.livetransit.core.transit.filter.ServiceDayHelper.displayTime(dep), r.stopName ?: r.stopId, r.stopLat, r.stopLon, r.headsign, r.routeShortName)
                        }
                    } else emptyList()
                    Quad(routeIds, stops, shapes, next)
                }
                val (stops, shapes) = withContext(Dispatchers.Default) {
                    val baseStops = rawStops.mapNotNull { s ->
                        val lat = s.lat ?: return@mapNotNull null
                        val lon = s.lon ?: return@mapNotNull null
                        if (!RegionTransitFilter.inServiceArea(lat, lon)) return@mapNotNull null
                        val name = s.name ?: s.stopId
                        val kind = when {
                            name.contains("station", true) || name.contains("treinstation", true) -> "train"
                            else -> "bus"
                        }
                        StaticStop(s.stopId, name, lat, lon, kind)
                    }
                    val stops = runCatching {
                        val merged = baseStops.groupBy { s ->
                            val gLat = (s.lat * 2000).toInt()
                            val gLon = (s.lon * 2000).toInt()
                            "${s.kind}|$gLat|$gLon|${s.name.lowercase().trim()}"
                        }.map { (_, group) ->
                            val first = group.first()
                            val ids = group.map { it.stopId }.distinct()
                            first.copy(stopIds = ids, routeCount = ids.size)
                        }
                        val byGrid = merged.groupBy { s -> "${s.kind}|${(s.lat*4000).toInt()}|${(s.lon*4000).toInt()}" }
                        val deduped = byGrid.map { (_, group) ->
                            if (group.size == 1) group.first()
                            else {
                                val primary = group.maxByOrNull { it.routeCount } ?: group.first()
                                val ids = group.flatMap { it.stopIds }.distinct()
                                primary.copy(stopIds = ids, routeCount = ids.size)
                            }
                        }
                        val bb = visibleBbox
                        if (bb != null) {
                            val pad = 0.08
                            val minLat = bb[0] - pad; val minLon = bb[1] - pad; val maxLat = bb[2] + pad; val maxLon = bb[3] + pad
                            val (inside, outside) = deduped.partition { it.lat in minLat..maxLat && it.lon in minLon..maxLon }
                            (inside + outside).take(4000)
                        } else {
                            deduped.take(4000)
                        }
                    }.getOrElse {
                        baseStops.distinctBy { "${it.lat},${it.lon}" }.take(4000)
                    }
                    val shapes = if (routeIds.isNotEmpty()) {
                        rawShapes.groupBy { it.shapeId }
                            .map { (_, pts) -> pts.sortedBy { it.sequence }.map { it.lat to it.lon } }
                            .filter { it.size >= 2 }
                            .take(60)
                    } else emptyList()
                    stops to shapes
                }
                if (isActive) {
                    _uiState.value = _uiState.value.copy(routeShapes = shapes, staticStops = stops, nextDepartures = nextDeps)
                }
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
            if (!refreshMutex.tryLock()) return@launch
            try {
                _uiState.value = _uiState.value.copy(loading = true, error = null)

                val backend = currentSettings.backendBaseUrl.trim().trimEnd('/').ifBlank { BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') }
                val bbox = visibleBbox
                val backendResult = if (backend.isNotBlank()) runCatching {
                    repository.fetchVehiclesFromBackend(backend, bbox?.getOrNull(0), bbox?.getOrNull(1), bbox?.getOrNull(2), bbox?.getOrNull(3))
                }.getOrNull() else null
                val (vehicleList, statuses) = backendResult ?: (emptyList<TransitVehicle>() to listOf(
                    FeedStatus(source = "Backend", ok = false, lastError = "Backend niet bereikbaar - geen directe OVapi fallback")
                ))
                val backendAlerts = if (backend.isNotBlank()) runCatching { repository.fetchBackendAlerts(backend) }.getOrDefault(emptyList()) else emptyList()

                val currentFilter = _uiState.value.lineFilter?.trim()
                val currentAlarmId = _uiState.value.alarmVehicleId
                val nowTs = System.currentTimeMillis() / 1000

                val processed = withContext(Dispatchers.Default) {
                    val allVehicles = dedupeVehicles(vehicleList)
                    val allAlerts = backendAlerts.distinctBy { it.id }
                    val inRegion = RegionTransitFilter.filter(allVehicles)
                    val filtered = when {
                        currentFilter.isNullOrBlank() -> inRegion
                        else -> inRegion.filter { v ->
                            val f = currentFilter.lowercase()
                            val ln = v.lineNumber?.lowercase()?.trim().orEmpty()
                            val rid = v.routeId?.lowercase()?.trim().orEmpty()
                            val dest = v.destination?.lowercase().orEmpty()
                            val looksLikeLine = f.length <= 6 && f.any { it.isDigit() }
                            if (looksLikeLine) {
                                ln == f || ln.startsWith(f) || f.startsWith(ln) || rid == f
                            } else {
                                ln.contains(f) || dest.contains(f) || rid.contains(f)
                            }
                        }
                    }
                    var alarmId = currentAlarmId
                    var triggeredAlarmId: String? = null
                    if (alarmId != null) {
                        val hit = allVehicles.firstOrNull { it.id == alarmId }
                        if (hit != null) { triggeredAlarmId = alarmId; alarmId = null }
                    }
                    val historyPoints = filtered.mapNotNull { v ->
                        val lat = v.latitude ?: return@mapNotNull null
                        val lon = v.longitude ?: return@mapNotNull null
                        HistoryPoint(ts = v.lastUpdateEpochSeconds ?: nowTs, vehicleId = v.id, line = v.lineNumber, lat = lat, lon = lon, source = v.operator)
                    }
                    ProcessedRefresh(filtered, allAlerts, statuses, alarmId, historyPoints, allVehicles, triggeredAlarmId)
                }

                if (processed.triggeredAlarmId != null) {
                    val hit = processed.allVehicles.firstOrNull { it.id == processed.triggeredAlarmId }
                    if (hit != null) NotificationHelper.notify(getApplication(), processed.triggeredAlarmId.hashCode(), "Busalarm", "Lijn ${hit.lineNumber ?: "?"} gezien (${hit.operator})")
                }
                if (processed.historyPoints.isNotEmpty()) runCatching { historyRepository.append(processed.historyPoints, currentSettings.historyRetentionHours) }
                val activeIds = processed.filtered.map { it.id }.toSet()
                trailPoints.keys.retainAll(activeIds)
                for (v in processed.filtered) {
                    val lat = v.latitude ?: continue
                    val lon = v.longitude ?: continue
                    val pts = trailPoints.getOrPut(v.id) { mutableListOf() }
                    val last = pts.lastOrNull()
                    if (last == null || kotlin.math.abs(last.first - lat) > 0.00001 || kotlin.math.abs(last.second - lon) > 0.00001) {
                        pts.add(lat to lon)
                        if (pts.size > 20) repeat(pts.size - 20) { pts.removeAt(0) }
                    }
                }
                val trails = if (_uiState.value.showTrails) processed.filtered.mapNotNull { v -> trailPoints[v.id]?.takeIf { it.size >= 2 }?.toList() } else emptyList()
                val busCount = processed.allVehicles.count { !looksLikeTrain(it) }
                val trainCount = processed.allVehicles.count { looksLikeTrain(it) }
                _uiState.value = _uiState.value.copy(
                    vehicles = processed.filtered,
                    allVehicles = processed.allVehicles,
                    alerts = processed.alerts,
                    feedStatuses = processed.statuses,
                    loading = false,
                    error = processed.statuses.firstOrNull { !it.ok }?.lastError,
                    lastUpdateEpochSeconds = nowTs,
                    alarmVehicleId = processed.alarmId,
                    vehicleTrails = trails,
                    busCount = busCount,
                    trainCount = trainCount,
                )
                if (_uiState.value.showVehicleRoutes && _uiState.value.lineFilter.isNullOrBlank()) loadStaticOverlay()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(loading = false, error = e.message ?: "Refresh failed")
            } finally {
                refreshMutex.unlock()
            }
        }
    }

    private data class ProcessedRefresh(
        val filtered: List<TransitVehicle>,
        val alerts: List<TransitAlert>,
        val statuses: List<FeedStatus>,
        val alarmId: String?,
        val historyPoints: List<HistoryPoint>,
        val allVehicles: List<TransitVehicle>,
        val triggeredAlarmId: String?,
    )

    fun selectVehicle(vehicleId: String?) {
        _uiState.value = _uiState.value.copy(selectedVehicleId = vehicleId, selectedStop = null, stopDepartures = emptyList(), followSelected = if (vehicleId == null) false else _uiState.value.followSelected)
    }

    fun selectStop(stop: StaticStop?) {
        if (stop == null) { _uiState.value = _uiState.value.copy(selectedStop = null, stopDepartures = emptyList(), stopRouteShapes = emptyList()); return }
        _uiState.value = _uiState.value.copy(selectedStop = stop, selectedVehicleId = null, followSelected = false, stopDepartures = emptyList(), stopRouteShapes = emptyList())
        viewModelScope.launch {
            val deps = withContext(Dispatchers.IO) {
                val nowTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
                val ids = stop.stopIds.ifEmpty { listOf(stop.stopId) }
                val rows = ids.flatMap { sid -> staticDao.departuresForStop(sid, nowTime, 40) }.toMutableList()
                val today = java.time.LocalDate.now()
                val tomorrow = today.plusDays(1)
                val ymd = today.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
                val dow = today.dayOfWeek.value
                val ymdTomorrow = tomorrow.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
                val dowTomorrow = tomorrow.dayOfWeek.value
                if (nowTime >= "18:00:00") {
                    rows += ids.flatMap { sid -> staticDao.departuresForStop(sid, "00:00:00", 40).filter { (it.departureTime ?: "99") < "06:00:00" } }
                }
                val serviceIds = rows.mapNotNull { it.serviceId }.distinct()
                val cal = if (serviceIds.isNotEmpty()) staticDao.calendarForServices(serviceIds).groupBy { it.serviceId } else emptyMap()
                val calDatesToday = if (serviceIds.isNotEmpty()) staticDao.calendarDatesForServices(serviceIds, ymd).groupBy { it.serviceId } else emptyMap()
                val calDatesTomorrow = if (serviceIds.isNotEmpty()) staticDao.calendarDatesForServices(serviceIds, ymdTomorrow).groupBy { it.serviceId } else emptyMap()
                val hasCalendarData = cal.isNotEmpty() || calDatesToday.isNotEmpty() || calDatesTomorrow.isNotEmpty()
                rows.mapNotNull { r ->
                    val dep = r.departureTime ?: return@mapNotNull null
                    val isEarlyMorning = dep < "06:00:00"
                    val useTomorrow = nowTime >= "18:00:00" && isEarlyMorning
                    val active = if (useTomorrow) {
                        ServiceCalendarFilter.isActiveOn(r.serviceId, ymdTomorrow, dowTomorrow, cal, calDatesTomorrow, hasCalendarData)
                    } else {
                        ServiceCalendarFilter.isActiveOn(r.serviceId, ymd, dow, cal, calDatesToday, hasCalendarData)
                    }
                    if (!active) return@mapNotNull null
                    val sortKey = if (useTomorrow) 24 * 3600 + dep.substring(0, 2).toInt() * 3600 + dep.substring(3, 5).toInt() * 60 else dep.substring(0, 2).toInt() * 3600 + dep.substring(3, 5).toInt() * 60
                    Triple(sortKey, dep, r)
                }.sortedBy { it.first }.distinctBy { depKey ->
                    val (_, dep, r) = depKey
                    "${dep.take(5)}|${r.routeShortName}|${r.routeLongName}|${r.headsign}"
                }.take(15).map { (_, dep, r) ->
                    StopDeparture(com.dda.livetransit.core.transit.filter.ServiceDayHelper.displayTime(dep), r.headsign, r.routeShortName, r.routeLongName)
                }
            }
            val lastTwoTimes = withContext(Dispatchers.IO) {
                runCatching {
                    val ids = stop.stopIds.ifEmpty { listOf(stop.stopId) }
                    ids.flatMap { sid -> staticDao.departuresForStop(sid, "00:00:00", 500) }
                        .mapNotNull { it.departureTime?.take(5) }
                        .distinct()
                        .sorted()
                        .takeLast(2)
                        .toSet()
                }.getOrDefault(emptySet())
            }
            val depsMarked = deps.map { d -> if (d.departureTime.take(5) in lastTwoTimes) d.copy(isLastOfDay = true) else d }
            if (_uiState.value.selectedStop?.stopId == stop.stopId) {
                _uiState.value = _uiState.value.copy(stopDepartures = depsMarked)
            }

            // Realtime enrichment via backend (v0 OVapi, fallback drgl)
            val realtime = withContext(Dispatchers.IO) {
                runCatching {
                    val base = currentSettings.backendBaseUrl.trim().trimEnd('/').ifBlank { com.dda.livetransit.BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') }
                    repository.fetchRealtimeStopPasses(base, stop.lat, stop.lon, stop.name)
                }.getOrDefault(emptyList())
            }
            if (_uiState.value.selectedStop?.stopId == stop.stopId && realtime.isNotEmpty()) {
                val rtDeps = realtime.map { p ->
                    StopDeparture(
                        departureTime = p.time,
                        headsign = p.destination,
                        routeShortName = p.line,
                        routeLongName = p.operator ?: p.mode,
                        realtime = p.realtime,
                        sourceLabel = p.source,
                        isLastOfDay = p.time.take(5) in lastTwoTimes,
                    )
                }
                val merged = (rtDeps + _uiState.value.stopDepartures)
                    .distinctBy { "${it.departureTime.take(5)}|${it.routeShortName}|${it.headsign}" }
                    .take(15)
                _uiState.value = _uiState.value.copy(stopDepartures = merged)
            }

            // Load route shapes for routes passing through this stop
            val stopShapes = withContext(Dispatchers.IO) {
                runCatching {
                    val ids = stop.stopIds.ifEmpty { listOf(stop.stopId) }
                    val routeIds = ids.flatMap { sid -> staticDao.routeIdsForStop(sid) }.distinct().take(20)
                    if (routeIds.isEmpty()) emptyList()
                    else staticDao.shapesForRoutes(routeIds).groupBy { it.shapeId }
                        .map { (_, pts) -> pts.sortedBy { it.sequence }.map { it.lat to it.lon } }
                        .filter { it.size >= 2 }.take(30)
                }.getOrDefault(emptyList())
            }
            if (_uiState.value.selectedStop?.stopId == stop.stopId && stopShapes.isNotEmpty()) {
                _uiState.value = _uiState.value.copy(stopRouteShapes = stopShapes)
            }
        }
    }

    fun toggleFollow() {
        _uiState.value = _uiState.value.copy(followSelected = !_uiState.value.followSelected)
    }

    fun followBusForRoute(routeShortName: String?) {
        val needle = routeShortName?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return
        val pool = (_uiState.value.vehicles + _uiState.value.allVehicles).distinctBy { it.id }
        fun norm(s: String?) = s?.trim()?.lowercase().orEmpty()
        val vehicle = pool.firstOrNull { norm(it.lineNumber) == needle }
            ?: pool.firstOrNull { norm(it.lineNumber).startsWith(needle) || needle.startsWith(norm(it.lineNumber)) }
            ?: pool.firstOrNull { norm(it.lineNumber).contains(needle) }
            ?: pool.firstOrNull { norm(it.routeId) == needle }
        if (vehicle != null) {
            _uiState.value = _uiState.value.copy(selectedVehicleId = vehicle.id, selectedStop = null, stopDepartures = emptyList(), stopRouteShapes = emptyList(), followSelected = true, lineFilter = vehicle.lineNumber ?: routeShortName, error = null)
        } else {
            _uiState.value = _uiState.value.copy(error = "Geen live bus gevonden op lijn ${routeShortName?.trim()}. De route/haltes worden wel getoond als ze in de GTFS-data zitten.")
        }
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
        val normalized = filter?.trim()?.takeIf { it.isNotBlank() }
        _uiState.value = _uiState.value.copy(
            lineFilter = normalized,
            routeFocusNonce = if (normalized != null) _uiState.value.routeFocusNonce + 1 else _uiState.value.routeFocusNonce,
            userRouteDistanceMeters = null,
        )
        loadStaticOverlay(normalized)
        refresh()
    }

    fun reportUserRouteDistance(distanceMeters: Double?) {
        _uiState.value = _uiState.value.copy(userRouteDistanceMeters = distanceMeters)
    }

    fun setMapMode(mode: String) { _uiState.value = _uiState.value.copy(mapMode = mode) }
    fun cycleMapMode() {
        val next = when (_uiState.value.mapMode) {
            "normal" -> "satellite"
            "satellite" -> "dark"
            "dark" -> "nightvision"
            "nightvision" -> "terrain"
            else -> "normal"
        }
        _uiState.value = _uiState.value.copy(mapMode = next)
    }
    fun toggle3D() { _uiState.value = _uiState.value.copy(use3D = !_uiState.value.use3D) }
    fun toggleShowVehicleRoutes() {
        val next = !_uiState.value.showVehicleRoutes
        _uiState.value = _uiState.value.copy(showVehicleRoutes = next)
        loadStaticOverlay()
    }

    fun closeNearbyPanel() {
        _uiState.value = _uiState.value.copy(nearbyPanelOpen = false, nearbyStops = emptyList())
    }

    fun openNearbyStops(userLat: Double, userLon: Double) {
        _uiState.value = _uiState.value.copy(nearbyLoading = true, nearbyPanelOpen = true, selectedStop = null, selectedVehicleId = null, followSelected = false)
        viewModelScope.launch {
            val base = currentSettings.backendBaseUrl.trim().trimEnd('/').ifBlank { BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') }
            val stops = withContext(Dispatchers.IO) {
                val all = staticDao.allStops()
                all.mapNotNull { s ->
                    val lat = s.lat ?: return@mapNotNull null
                    val lon = s.lon ?: return@mapNotNull null
                    val r = FloatArray(1)
                    android.location.Location.distanceBetween(userLat, userLon, lat, lon, r)
                    val name = s.name ?: s.stopId
                    val kind = if (name.contains("station", true) || name.contains("treinstation", true)) "train" else "bus"
                    StaticStop(s.stopId, name, lat, lon, kind) to r[0]
                }.sortedBy { it.second }.take(6)
            }
            val nearest = stops.firstOrNull()
            val walkRoute = if (nearest != null) withContext(Dispatchers.IO) {
                repository.fetchWalkingRoute(userLat, userLon, nearest.first.lat, nearest.first.lon)?.geometry ?: emptyList()
            } else emptyList()

            val enriched = stops.mapIndexed { idx, (stop, dist) ->
                val walkMin = (dist / 80f).toInt().coerceAtLeast(1) // ~4.8km/h
                val deps = if (idx < 3) withContext(Dispatchers.IO) { loadDeparturesForStop(stop, base) } else emptyList()
                NearbyStop(stop = stop, distanceMeters = dist, walkMinutes = walkMin, departures = deps, walkRoute = if (idx == 0) walkRoute else emptyList())
            }
            if (_uiState.value.nearbyPanelOpen) {
                _uiState.value = _uiState.value.copy(nearbyLoading = false, nearbyStops = enriched)
            }
        }
    }

    private suspend fun loadDeparturesForStop(stop: StaticStop, base: String): List<StopDeparture> {
        val deps = withContext(Dispatchers.IO) {
            val ids = stop.stopIds.ifEmpty { listOf(stop.stopId) }
            val nowTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
            val rows = ids.flatMap { sid -> staticDao.departuresForStop(sid, nowTime, 40) }.toMutableList()
            val today = java.time.LocalDate.now()
            val tomorrow = today.plusDays(1)
            val ymd = today.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
            val dow = today.dayOfWeek.value
            val ymdTomorrow = tomorrow.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
            val dowTomorrow = tomorrow.dayOfWeek.value
            if (nowTime >= "18:00:00") {
                rows += ids.flatMap { sid -> staticDao.departuresForStop(sid, "00:00:00", 40).filter { (it.departureTime ?: "99") < "06:00:00" } }
            }
            val serviceIds = rows.mapNotNull { it.serviceId }.distinct()
            val cal = if (serviceIds.isNotEmpty()) staticDao.calendarForServices(serviceIds).groupBy { it.serviceId } else emptyMap()
            val calDatesToday = if (serviceIds.isNotEmpty()) staticDao.calendarDatesForServices(serviceIds, ymd).groupBy { it.serviceId } else emptyMap()
            val calDatesTomorrow = if (serviceIds.isNotEmpty()) staticDao.calendarDatesForServices(serviceIds, ymdTomorrow).groupBy { it.serviceId } else emptyMap()
            val hasCalendarData = cal.isNotEmpty() || calDatesToday.isNotEmpty() || calDatesTomorrow.isNotEmpty()
            val mapped = rows.mapNotNull { r ->
                val dep = r.departureTime ?: return@mapNotNull null
                val isEarlyMorning = dep < "06:00:00"
                val useTomorrow = nowTime >= "18:00:00" && isEarlyMorning
                val active = if (useTomorrow) {
                    ServiceCalendarFilter.isActiveOn(r.serviceId, ymdTomorrow, dowTomorrow, cal, calDatesTomorrow, hasCalendarData)
                } else {
                    ServiceCalendarFilter.isActiveOn(r.serviceId, ymd, dow, cal, calDatesToday, hasCalendarData)
                }
                if (!active) return@mapNotNull null
                val sortKey = if (useTomorrow) 24 * 3600 + dep.substring(0, 2).toInt() * 3600 + dep.substring(3, 5).toInt() * 60 else dep.substring(0, 2).toInt() * 3600 + dep.substring(3, 5).toInt() * 60
                Triple(sortKey, dep, r)
            }.sortedBy { it.first }.distinctBy { depKey ->
                val (_, dep, r) = depKey
                "${dep.take(5)}|${r.routeShortName}|${r.routeLongName}|${r.headsign}"
            }.take(15).map { (_, dep, r) ->
                StopDeparture(com.dda.livetransit.core.transit.filter.ServiceDayHelper.displayTime(dep), r.headsign, r.routeShortName, r.routeLongName)
            }
            val lastTwoTimes = runCatching {
                ids.flatMap { sid -> staticDao.departuresForStop(sid, "00:00:00", 500) }
                    .mapNotNull { it.departureTime?.take(5) }.distinct().sorted().takeLast(2).toSet()
            }.getOrDefault(emptySet())
            val marked = mapped.map { d -> if (d.departureTime.take(5) in lastTwoTimes) d.copy(isLastOfDay = true) else d }
            val realtime = runCatching { repository.fetchRealtimeStopPasses(base, stop.lat, stop.lon, stop.name) }.getOrDefault(emptyList())
            if (realtime.isEmpty()) marked else {
                val rtDeps = realtime.map { p ->
                    StopDeparture(p.time, p.destination, p.line, p.operator ?: p.mode, p.realtime, p.source, p.time.take(5) in lastTwoTimes)
                }
                (rtDeps + marked).distinctBy { "${it.departureTime.take(5)}|${it.routeShortName}|${it.headsign}" }.take(15)
            }
        }
        return deps
    }

    fun planTrip(destination: String, departureTime: String) {
        val dest = destination.trim()
        if (dest.isBlank()) {
            _uiState.value = _uiState.value.copy(tripPlanResult = "Vul een bestemming in.", tripPlanDestName = null, tripPlanDestLat = null, tripPlanDestLon = null)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(tripPlanLoading = true, tripPlanResult = null, tripPlanDestName = null, tripPlanDestLat = null, tripPlanDestLon = null)
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val lm = ctx.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
                    val fine = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val coarse = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val loc = if (fine || coarse) listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER, android.location.LocationManager.FUSED_PROVIDER).firstNotNullOfOrNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() } else null
                    val fromLat = loc?.latitude ?: 51.5000
                    val fromLon = loc?.longitude ?: 3.6130
                    val ua = "DDA-Live-Transit/1.0 (+https://transit.dda.network; contact: info@digitaldopeadvisors.com)"
                    fun httpGet(url: String): String {
                        val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                        conn.setRequestProperty("User-Agent", ua)
                        conn.setRequestProperty("Accept", "application/json")
                        conn.connectTimeout = 10000
                        conn.readTimeout = 10000
                        return conn.inputStream.bufferedReader().readText()
                    }
                    val q = java.net.URLEncoder.encode(dest, "UTF-8")
                    val geoJson = org.json.JSONArray(httpGet("https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=nl,be&q=$q"))
                    if (geoJson.length() == 0) return@runCatching Triple("Bestemming niet gevonden. Probeer een adres, plaats of halte.", null as String?, null as Pair<Double,Double>?)
                    val g = geoJson.getJSONObject(0)
                    val toLat = g.getString("lat").toDouble()
                    val toLon = g.getString("lon").toDouble()
                    val name = g.optString("display_name").split(",").take(3).joinToString(",").trim()
                    val routeJson = org.json.JSONObject(httpGet("https://router.project-osrm.org/route/v1/driving/$fromLon,$fromLat;$toLon,$toLat?overview=false"))
                    val routes = routeJson.optJSONArray("routes")
                    if (routes == null || routes.length() == 0) return@runCatching Triple("Geen route gevonden naar $name.", name, (toLat to toLon))
                    val sec = routes.getJSONObject(0).optDouble("duration", 0.0)
                    val distKm = routes.getJSONObject(0).optDouble("distance", 0.0) / 1000.0
                    val mins = (sec / 60).toInt()
                    val dep = runCatching { java.time.LocalTime.parse(departureTime.trim()) }.getOrDefault(java.time.LocalTime.now())
                    val arr = dep.plusMinutes(mins.toLong())
                    val msg = "→ $name\n${"%.1f".format(distKm)} km • ~${mins} min (auto/indicatie)\nVertrek $dep → aankomst ~${arr.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))}\nGebruik OV-knoppen hieronder voor echt OV-reisadvies."
                    Triple(msg, name, (toLat to toLon))
                }.getOrElse { Triple("Kon rit niet berekenen: ${it.message?.take(70) ?: "fout"}", null as String?, null as Pair<Double,Double>?) }
            }
            _uiState.value = _uiState.value.copy(
                tripPlanLoading = false,
                tripPlanResult = result.first,
                tripPlanDestName = result.second,
                tripPlanDestLat = result.third?.first,
                tripPlanDestLon = result.third?.second,
            )
        }
    }

    private fun looksLikeTrain(v: TransitVehicle): Boolean {
        val op = (v.operator ?: "").lowercase()
        val line = (v.lineNumber ?: "").uppercase()
        val route = (v.routeId ?: "").uppercase()
        val trip = (v.tripId ?: "").uppercase()
        if (op.contains("ns") || op.contains("train") || op.contains("nmbs") || op.contains("sncb")) return true
        if (line.startsWith("SPR") || line.startsWith("IC") || line.contains("SPRINTER") || line.contains("INTERCITY")) return true
        if (Regex("^S\\d{1,3}$").matches(line)) return true
        if (route.contains("IFF:") || trip.contains("IFF:")) return true
        return false
    }

    private fun dedupeVehicles(vehicles: List<TransitVehicle>): List<TransitVehicle> {
        val byKey = LinkedHashMap<String, TransitVehicle>()
        for (v in vehicles) {
            val base = listOf(v.operator.lowercase(), v.tripId ?: "", v.routeId ?: "", v.lineNumber ?: "", v.directionId?.toString() ?: "").joinToString("|")
            val key = if (base == "${v.operator.lowercase()}||||") "${v.operator.lowercase()}|id:${v.id}" else base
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
