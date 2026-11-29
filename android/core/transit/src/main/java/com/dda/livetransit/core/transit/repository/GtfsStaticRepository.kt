package com.dda.livetransit.core.transit.repository

import com.dda.livetransit.core.transit.gtfs.GtfsStaticData
import com.dda.livetransit.core.transit.gtfs.GtfsStaticParser
import com.dda.livetransit.core.transit.staticdb.RouteEntity
import com.dda.livetransit.core.transit.staticdb.ShapePointEntity
import com.dda.livetransit.core.transit.staticdb.StaticDao
import com.dda.livetransit.core.transit.staticdb.StopEntity
import com.dda.livetransit.core.transit.staticdb.StopTimeEntity
import com.dda.livetransit.core.transit.staticdb.TripEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.util.concurrent.TimeUnit

class GtfsStaticRepository(
    private val client: OkHttpClient,
    private val dao: StaticDao? = null,
    private val parser: GtfsStaticParser = GtfsStaticParser(),
) {
    private val downloadClient: OkHttpClient = client.newBuilder()
        .readTimeout(5, TimeUnit.MINUTES)
        .writeTimeout(5, TimeUnit.MINUTES)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    suspend fun downloadIfNeeded(url: String, cacheFile: File, onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null): File? = withContext(Dispatchers.IO) {
        try {
            cacheFile.parentFile?.mkdirs()
            val etagFile = File(cacheFile.parentFile, cacheFile.name + ".etag")
            val lmFile = File(cacheFile.parentFile, cacheFile.name + ".lastmod")
            val hasCache = cacheFile.exists() && cacheFile.length() > 0
            val reqBuilder = Request.Builder().url(url).header("User-Agent", "DDA-Live-Transit/1.0")
            if (hasCache) {
                if (etagFile.exists()) reqBuilder.header("If-None-Match", etagFile.readText().trim())
                if (lmFile.exists()) reqBuilder.header("If-Modified-Since", lmFile.readText().trim())
            }
            downloadClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 304 && hasCache) {
                    onProgress?.invoke(cacheFile.length(), cacheFile.length())
                    return@withContext cacheFile
                }
                if (!resp.isSuccessful) {
                    Timber.w("GTFS static download failed: ${resp.code} $url")
                    return@withContext if (hasCache) cacheFile else null
                }
                val total = resp.body?.contentLength() ?: -1L
                val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
                resp.body?.byteStream()?.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var readTotal = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            readTotal += n
                            onProgress?.invoke(readTotal, total)
                        }
                    }
                }
                if (tmp.exists()) tmp.renameTo(cacheFile)
                resp.header("ETag")?.let { etagFile.writeText(it) }
                resp.header("Last-Modified")?.let { lmFile.writeText(it) }
            }
            if (cacheFile.exists()) cacheFile else null
        } catch (e: Exception) {
            Timber.e(e, "GTFS static download error")
            if (cacheFile.exists() && cacheFile.length() > 0) cacheFile else null
        }
    }

    suspend fun loadLine42Subset(zipFile: File, onProgress: ((stage: String, fraction: Float) -> Unit)? = null): GtfsStaticData = withContext(Dispatchers.IO) {
        try {
            val routes = parser.parseRoutesOnly(zipFile)
            val line42RouteIds = routes.filter { r -> r.shortName?.trim() == "42" || r.shortName?.trim() == "N42" }.map { it.routeId }.toSet()
            if (line42RouteIds.isEmpty()) return@withContext GtfsStaticData(routes = routes.filter { it.shortName == "42" || it.shortName == "N42" })
            parser.parse(zipFile, line42RouteIds, onProgress)
        } catch (e: Exception) { Timber.e(e, "GTFS static parse error"); GtfsStaticData() }
    }

    suspend fun syncSource(source: String, url: String, cacheFile: File, onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null, onParsing: ((stage: String, fraction: Float) -> Unit)? = null): GtfsStaticData = withContext(Dispatchers.IO) {
        val file = downloadIfNeeded(url, cacheFile, onProgress) ?: return@withContext GtfsStaticData()
        onParsing?.invoke("start", 0f)
        val data = loadLine42Subset(file, onParsing)
        dao?.replaceSource(
            source,
            data.routes.map { RouteEntity(it.routeId, it.agencyId, it.shortName, it.longName, it.type, source) },
            data.stops.map { StopEntity(it.stopId, it.name, it.lat, it.lon, source) },
            data.trips.map { TripEntity(it.tripId, it.routeId, it.serviceId, it.headsign, it.directionId, it.shapeId, source) },
            data.shapes.map { ShapePointEntity(shapeId = it.shapeId, lat = it.lat, lon = it.lon, sequence = it.sequence, source = source) },
            data.stopTimes.map { StopTimeEntity(tripId = it.tripId, stopId = it.stopId, arrivalTime = it.arrivalTime, departureTime = it.departureTime, stopSequence = it.stopSequence, source = source) }
        )
        data
    }

    suspend fun getLine42Stops(): List<StopEntity> = withContext(Dispatchers.IO) {
        val dao = dao ?: return@withContext emptyList()
        val routeIds = dao.routesByShortName("42").map { it.routeId }
        if (routeIds.isEmpty()) emptyList() else dao.stopsForRoutes(routeIds)
    }
}
