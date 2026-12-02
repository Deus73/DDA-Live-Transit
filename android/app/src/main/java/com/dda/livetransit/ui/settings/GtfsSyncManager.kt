package com.dda.livetransit.ui.settings

import android.content.Context
import android.os.Environment
import com.dda.livetransit.core.transit.repository.GtfsStaticRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GtfsSyncManager @Inject constructor(
    private val staticRepo: GtfsStaticRepository,
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val _syncStatus = MutableStateFlow(initialSyncStatus())
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()
    private val _syncProgress = MutableStateFlow<Float?>(null)
    val syncProgress: StateFlow<Float?> = _syncProgress.asStateFlow()
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    fun resolveGtfsDir(): File {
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
        val gtfsDir = resolveGtfsDir()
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

    fun sync() {
        scope.launch {
            if (!mutex.tryLock()) {
                _syncStatus.value = "Sync loopt al op de achtergrond..."
                return@launch
            }
            try {
                _isSyncing.value = true
                val gtfsDir = resolveGtfsDir()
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
                val ovapiSummary = "${ovapi.routes.size}/${ovapi.stops.size}"
                @Suppress("UNUSED_VALUE") val _ovapiDrop = ovapi
                System.gc()

                _syncProgress.value = 0f
                _syncStatus.value = "OVapi klaar ($ovapiSummary). Bezig met De Lijn (GitHub)..."
                val delijnHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/delijn-wov-oov.gtfs.zip"
                val delijnFile = File(gtfsDir, "delijn-static.zip")
                val delijn = staticRepo.syncSource("DeLijn", delijnHosted, delijnFile, onProgress = { read, total ->
                    _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _syncStatus.value = if (total > 0) "De Lijn GitHub: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "De Lijn GitHub: ${read / 1024 / 1024}MB"
                }, onParsing = { stage, fraction ->
                    _syncProgress.value = fraction
                    _syncStatus.value = "De Lijn parsen: $stage (${(fraction * 100).toInt()}%)"
                })
                val delijnSummary = "${delijn.routes.size}/${delijn.stops.size}"
                @Suppress("UNUSED_VALUE") val _delijnDrop = delijn
                System.gc()

                _syncProgress.value = 0f
                _syncStatus.value = "De Lijn klaar ($delijnSummary). Bezig met NMBS/SNCB..."
                val nmbsHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/nmbs-sncb.gtfs.zip"
                val nmbsFile = File(gtfsDir, "nmbs-static.zip")
                val nmbs = staticRepo.syncSource("NMBS-SNCB", nmbsHosted, nmbsFile, onProgress = { read, total ->
                    _syncProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _syncStatus.value = if (total > 0) "NMBS: ${read / 1024 / 1024}MB / ${total / 1024 / 1024}MB" else "NMBS: ${read / 1024 / 1024}MB"
                }, onParsing = { stage, fraction ->
                    _syncProgress.value = fraction
                    _syncStatus.value = "NMBS parsen: $stage (${(fraction * 100).toInt()}%)"
                })
                val nmbsSummary = "${nmbs.routes.size}/${nmbs.stops.size}"

                _syncProgress.value = null
                _syncStatus.value = "Klaar. OVapi: $ovapiSummary. De Lijn: $delijnSummary. NMBS: $nmbsSummary."
            } catch (e: Throwable) {
                _syncProgress.value = null
                val msg = when (e) {
                    is OutOfMemoryError -> "Onvoldoende geheugen tijdens sync. Sluit andere apps en probeer opnieuw."
                    else -> e.message ?: e.javaClass.simpleName
                }
                _syncStatus.value = "Sync mislukt: $msg"
            } finally {
                _isSyncing.value = false
                mutex.unlock()
            }
        }
    }
}
