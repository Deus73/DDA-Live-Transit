package com.dda.livetransit.core.transit.repository

import com.dda.livetransit.core.transit.api.GtfsRtApi
import com.dda.livetransit.core.transit.gtfs.GtfsRealtimeParser
import com.dda.livetransit.core.transit.model.FeedStatus
import com.dda.livetransit.core.transit.model.PositionType
import com.dda.livetransit.core.transit.model.TransitAlert
import com.dda.livetransit.core.transit.model.TransitVehicle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import timber.log.Timber
import java.io.File

class TransitRepository(
    private val api: GtfsRtApi,
    private val parser: GtfsRealtimeParser,
    private val cacheDir: File? = null,
    private val httpClient: OkHttpClient? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }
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

    suspend fun fetchVehiclesFromBackend(baseUrl: String): Pair<List<TransitVehicle>, List<FeedStatus>> = withContext(Dispatchers.IO) {
        val url = baseUrl.trimEnd('/') + "/api/v1/transit/vehicles"
        val cacheFile = cacheFile("vehicles", "backend", url)
        try {
            val client = httpClient ?: OkHttpClient()
            val req = Request.Builder().url(url).header("Accept", "application/json").build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw HttpException(retrofit2.Response.error<Any>(resp.code, okhttp3.ResponseBody.create(null, resp.message)))
                resp.body?.string() ?: throw IllegalStateException("Empty backend response")
            }
            cacheFile?.writeText(body)
            parseBackendVehicles(body)
        } catch (e: Exception) {
            Timber.e(e, "Failed fetching backend vehicles")
            val cached = cacheFile?.takeIf { it.exists() }?.readText()
            if (cached != null) runCatching { return@withContext parseBackendVehicles(cached, staleError = e.message ?: e.javaClass.simpleName) }
            val msg = when {
                e is HttpException && e.code() == 429 -> "HTTP 429 rate limit - even wachten"
                e is HttpException -> "HTTP ${e.code()}"
                else -> e.message ?: e.javaClass.simpleName
            }
            emptyList<TransitVehicle>() to listOf(FeedStatus(source = "Backend", ok = false, lastError = msg))
        }
    }

    private fun parseBackendVehicles(body: String, staleError: String? = null): Pair<List<TransitVehicle>, List<FeedStatus>> {
        val root = json.parseToJsonElement(body).jsonObject
        val vehicles = (root["vehicles"] as? JsonArray)?.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val lat = o["latitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = o["longitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val op = o["operator"]?.jsonPrimitive?.contentOrNull ?: "Backend"
            val posType = when (o["positionType"]?.jsonPrimitive?.contentOrNull) {
                "ESTIMATED" -> PositionType.ESTIMATED
                "SCHEDULED" -> PositionType.SCHEDULED
                "STALE" -> PositionType.STALE
                "UNAVAILABLE" -> PositionType.UNAVAILABLE
                else -> PositionType.LIVE_GPS
            }
            TransitVehicle(
                id = id,
                operator = op,
                lineNumber = o["lineNumber"]?.jsonPrimitive?.contentOrNull,
                tripId = o["tripId"]?.jsonPrimitive?.contentOrNull,
                latitude = lat,
                longitude = lon,
                bearing = o["bearing"]?.jsonPrimitive?.floatOrNull,
                speedKmh = o["speedKmh"]?.jsonPrimitive?.floatOrNull,
                destination = o["destination"]?.jsonPrimitive?.contentOrNull,
                previousStop = o["previousStop"]?.jsonPrimitive?.contentOrNull,
                nextStop = o["nextStop"]?.jsonPrimitive?.contentOrNull,
                expectedArrivalEpochSeconds = o["expectedArrivalEpochSeconds"]?.jsonPrimitive?.longOrNull,
                delaySeconds = o["delaySeconds"]?.jsonPrimitive?.intOrNull,
                lastUpdateEpochSeconds = o["lastUpdateEpochSeconds"]?.jsonPrimitive?.longOrNull,
                source = op,
                positionType = posType,
                dataQuality = o["dataQuality"]?.jsonPrimitive?.contentOrNull,
                routeId = o["routeId"]?.jsonPrimitive?.contentOrNull,
                directionId = o["directionId"]?.jsonPrimitive?.intOrNull,
            )
        } ?: emptyList()
        val now = System.currentTimeMillis() / 1000
        val sources = root["sources"]?.jsonObject
        val statuses = if (sources != null) {
            sources.map { (k, v) ->
                val so = v.jsonObject
                FeedStatus(
                    source = "Backend-$k",
                    ok = staleError == null && (so["error"]?.jsonPrimitive?.contentOrNull == null),
                    lastError = staleError ?: so["error"]?.jsonPrimitive?.contentOrNull,
                    lastSuccessEpochSeconds = if (staleError == null) now else null,
                    vehicleCount = so["count"]?.jsonPrimitive?.intOrNull ?: 0,
                )
            }
        } else {
            listOf(FeedStatus(source = "Backend", ok = staleError == null, lastError = staleError, lastSuccessEpochSeconds = if (staleError == null) now else null, vehicleCount = vehicles.size))
        }
        return vehicles to statuses
    }

    private fun cacheFile(kind: String, source: String, url: String): File? {
        val dir = cacheDir ?: return null
        dir.mkdirs()
        val name = "${kind}_${source}_${url.hashCode()}.pb"
        return File(dir, name)
    }
}
