package com.dda.livetransit.ui.settings

import android.content.Context
import android.os.Environment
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

    private val gtfsDir: File = resolveGtfsDir()

    private fun resolveGtfsDir(): File {
        val candidates = listOf(
            File(Environment.getExternalStorageDirectory(), "DDA-Live-Transit/gtfs"),
            context.getExternalFilesDir("gtfs"),
            File(context.filesDir, "gtfs"),
        ).filterNotNull()
        for (dir in candidates) {
            try {
                if (dir.exists() || dir.mkdirs()) {
                    val probe = File(dir, ".probe")
                    if (probe.createNewFile() || probe.exists()) { probe.delete(); return dir }
                }
            } catch (_: Exception) {}
        }
        return File(context.filesDir, "gtfs").apply { mkdirs() }
    }

    private fun initialSyncStatus(): String {
        val files = listOf("gtfs-nl.zip", "delijn-static.zip", "nmbs-static.zip")
        val dirs = listOf(
            gtfsDir,
            File(Environment.getExternalStorageDirectory(), "DDA-Live-Transit/gtfs"),
            context.getExternalFilesDir("gtfs"),
            File(context.filesDir, "gtfs"),
        ).filterNotNull().distinctBy { it.absolutePath }
        val present = files.filter { name -> dirs.any { File(it, name).exists() } }
        return if (present.isNotEmpty()) "GTFS-data aanwezig (${present.size}/3). Sync indien nodig." else "Nog niet gesynchroniseerd"
    }

    private val _syncStatus = MutableStateFlow(initialSyncStatus())
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()
    private val _syncProgress = MutableStateFlow<Float?>(null)
    val syncProgress: StateFlow<Float?> = _syncProgress.asStateFlow()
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
                val hasUpdate = (latestCode > currentCode) || (latest.isNotBlank() && latest != current)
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
        viewModelScope.launch {
            try {
                _syncProgress.value = 0f
                _syncStatus.value = "Bezig met OVapi (GitHub)..."
                val ovapiFile = File(gtfsDir, "gtfs-nl.zip")
                val ovapiHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/ovapi-zeeland.gtfs.zip"
                val ovapi = staticRepo.syncSource("OVapi-NL", ovapiHosted, ovapiFile, onProgress = { read, total ->
                    _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _syncStatus.value = if (total > 0) "OVapi GitHub: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "OVapi GitHub: ${read / 1024 / 1024}MB"
                }, onParsing = { stage, fraction ->
                    _syncProgress.value = fraction
                    _syncStatus.value = "OVapi parsen: $stage (${(fraction * 100).toInt()}%)"
                })

                _syncProgress.value = 0f
                _syncStatus.value = "OVapi klaar (${ovapi.routes.size} routes). Bezig met De Lijn (GitHub)..."
                val delijnHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/delijn-wov-oov.gtfs.zip"
                val delijnFile = File(gtfsDir, "delijn-static.zip")
                val delijn = staticRepo.syncSource("DeLijn", delijnHosted, delijnFile, onProgress = { read, total ->
                    _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _syncStatus.value = if (total > 0) "De Lijn GitHub: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "De Lijn GitHub: ${read / 1024 / 1024}MB"
                }, onParsing = { stage, fraction ->
                    _syncProgress.value = fraction
                    _syncStatus.value = "De Lijn parsen: $stage (${(fraction * 100).toInt()}%)"
                })

                _syncProgress.value = 0f
                _syncStatus.value = "De Lijn klaar (${delijn.routes.size} routes). Bezig met NMBS/SNCB..."
                val nmbsHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/nmbs-sncb.gtfs.zip"
                val nmbsFile = File(gtfsDir, "nmbs-static.zip")
                val nmbs = staticRepo.syncSource("NMBS-SNCB", nmbsHosted, nmbsFile, onProgress = { read, total ->
                    _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _syncStatus.value = if (total > 0) "NMBS: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "NMBS: ${read / 1024 / 1024}MB"
                }, onParsing = { stage, fraction ->
                    _syncProgress.value = fraction
                    _syncStatus.value = "NMBS parsen: $stage (${(fraction * 100).toInt()}%)"
                })

                _syncProgress.value = null
                _syncStatus.value = "OVapi: ${ovapi.routes.size}/${ovapi.stops.size}. De Lijn: ${delijn.routes.size}/${delijn.stops.size}. NMBS: ${nmbs.routes.size}/${nmbs.stops.size}. (GitHub)"
            } catch (e: Exception) {
                _syncProgress.value = null
                _syncStatus.value = "Sync mislukt: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }
}
