package com.dda.livetransit.core.transit.repository

import com.dda.livetransit.core.transit.api.GtfsRtApi
import com.dda.livetransit.core.transit.gtfs.GtfsRealtimeParser
import com.dda.livetransit.core.transit.model.FeedStatus
import com.dda.livetransit.core.transit.model.TransitAlert
import com.dda.livetransit.core.transit.model.TransitVehicle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

class TransitRepository(
    private val api: GtfsRtApi,
    private val parser: GtfsRealtimeParser,
) {
    suspend fun fetchVehicles(url: String, source: String): Pair<List<TransitVehicle>, FeedStatus> = withContext(Dispatchers.IO) {
        try {
            val body = api.getFeed(url)
            val bytes = body.bytes()
            val feed = parser.parseVehiclePositions(bytes, source)
            val now = System.currentTimeMillis() / 1000
            val vehicles = feed.vehicles
            vehicles to FeedStatus(source = source, ok = true, lastSuccessEpochSeconds = now, vehicleCount = vehicles.size)
        } catch (e: Exception) {
            Timber.e(e, "Failed fetching feed $source")
            emptyList<TransitVehicle>() to FeedStatus(source = source, ok = false, lastError = e.message ?: e.javaClass.simpleName)
        }
    }

    suspend fun fetchAlerts(url: String, source: String): List<TransitAlert> = withContext(Dispatchers.IO) {
        try {
            val bytes = api.getFeed(url).bytes()
            parser.parseAlerts(bytes, source)
        } catch (e: Exception) {
            Timber.e(e, "Failed fetching alerts $source")
            emptyList()
        }
    }
}
