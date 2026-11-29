package com.dda.livetransit.core.transit.repository

import com.dda.livetransit.core.transit.api.GtfsRtApi
import com.dda.livetransit.core.transit.gtfs.GtfsRealtimeParser
import com.dda.livetransit.core.transit.model.FeedStatus
import com.dda.livetransit.core.transit.model.TransitAlert
import com.dda.livetransit.core.transit.model.TransitVehicle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import timber.log.Timber
import java.io.File

class TransitRepository(
    private val api: GtfsRtApi,
    private val parser: GtfsRealtimeParser,
    private val cacheDir: File? = null,
) {
    suspend fun fetchVehicles(url: String, source: String): Pair<List<TransitVehicle>, FeedStatus> = withContext(Dispatchers.IO) {
        val cacheFile = cacheFile("vehicles", source, url)
        try {
            val body = api.getFeed(url)
            val bytes = body.bytes()
            cacheFile?.writeBytes(bytes)
            val feed = parser.parseVehiclePositions(bytes, source)
            val now = System.currentTimeMillis() / 1000
            val vehicles = feed.vehicles
            vehicles to FeedStatus(source = source, ok = true, lastSuccessEpochSeconds = now, vehicleCount = vehicles.size)
        } catch (e: Exception) {
            Timber.e(e, "Failed fetching feed $source")
            val cached = cacheFile?.takeIf { it.exists() }?.readBytes()
            if (cached != null) {
                runCatching {
                    val feed = parser.parseVehiclePositions(cached, source)
                    return@withContext feed.vehicles to FeedStatus(source = source, ok = true, lastError = "Cache: ${e.message ?: e.javaClass.simpleName}", vehicleCount = feed.vehicles.size)
                }
            }
            val msg = when {
                e is HttpException && e.code() == 429 -> "HTTP 429 rate limit - even wachten"
                e is HttpException -> "HTTP ${e.code()}"
                else -> e.message ?: e.javaClass.simpleName
            }
            emptyList<TransitVehicle>() to FeedStatus(source = source, ok = false, lastError = msg)
        }
    }

    suspend fun fetchAlerts(url: String, source: String): List<TransitAlert> = withContext(Dispatchers.IO) {
        val cacheFile = cacheFile("alerts", source, url)
        try {
            val bytes = api.getFeed(url).bytes()
            cacheFile?.writeBytes(bytes)
            parser.parseAlerts(bytes, source)
        } catch (e: Exception) {
            Timber.e(e, "Failed fetching alerts $source")
            val cached = cacheFile?.takeIf { it.exists() }?.readBytes()
            if (cached != null) runCatching { return@withContext parser.parseAlerts(cached, source) }
            emptyList()
        }
    }

    private fun cacheFile(kind: String, source: String, url: String): File? {
        val dir = cacheDir ?: return null
        dir.mkdirs()
        val name = "${kind}_${source}_${url.hashCode()}.pb"
        return File(dir, name)
    }
}
