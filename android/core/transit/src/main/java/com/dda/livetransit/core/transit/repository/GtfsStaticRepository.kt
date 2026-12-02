package com.dda.livetransit.core.transit.repository

import com.dda.livetransit.core.transit.filter.RegionTransitFilter
import com.dda.livetransit.core.transit.gtfs.GtfsStaticData
import com.dda.livetransit.core.transit.gtfs.GtfsStaticParser
import com.dda.livetransit.core.transit.staticdb.CalendarDateEntity
import com.dda.livetransit.core.transit.staticdb.CalendarEntity
import com.dda.livetransit.core.transit.staticdb.RouteEntity
import com.dda.livetransit.core.transit.staticdb.ShapePointEntity
import com.dda.livetransit.core.transit.staticdb.StaticDao
import com.dda.livetransit.core.transit.staticdb.StaticDatabase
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
import java.util.zip.ZipFile

class GtfsStaticRepository(
    private val client: OkHttpClient,
    private val dao: StaticDao? = null,
    private val parser: GtfsStaticParser = GtfsStaticParser(),
    private val db: StaticDatabase? = null,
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

    suspend fun loadRegionSubset(source: String, zipFile: File, onProgress: ((stage: String, fraction: Float) -> Unit)? = null, onStopTimesBatch: ((List<com.dda.livetransit.core.transit.gtfs.GtfsStopTime>) -> Unit)? = null, onShapesBatch: ((List<com.dda.livetransit.core.transit.gtfs.GtfsShapePoint>) -> Unit)? = null): GtfsStaticData = withContext(Dispatchers.IO) {
        try {
            onProgress?.invoke("routes", 0.05f)
            val routes = parser.parseRoutesOnly(zipFile)
            onProgress?.invoke("stops", 0.15f)
            val allStops = parser.parseStopsOnly(zipFile)
            val stopsInRegion = allStops.filter { s ->
                val lat = s.lat ?: return@filter false
                val lon = s.lon ?: return@filter false
                when {
                    source.contains("delijn", ignoreCase = true) -> RegionTransitFilter.inWestOrEastFlanders(lat, lon)
                    source.contains("ovapi", ignoreCase = true) || source.contains("nl", ignoreCase = true) -> RegionTransitFilter.inZeeland(lat, lon)
                    else -> RegionTransitFilter.inServiceArea(lat, lon)
                }
            }
            val regionStopIds = stopsInRegion.map { it.stopId }.toHashSet()
            if (regionStopIds.isEmpty()) return@withContext GtfsStaticData()

            onProgress?.invoke("trips", 0.30f)
            val routeIdsByType = routes.filter { r ->
                val type = r.type
                val isBe = source.contains("delijn", ignoreCase = true)
                if (isBe) true else type == null || type == 3 || type in 700..799 || type == 11
            }.map { it.routeId }.toHashSet()
            val candidateRoutes = if (routeIdsByType.isEmpty()) routes.map { it.routeId }.toHashSet() else routeIdsByType
            val trips = parser.parseTripsForRoutes(zipFile, candidateRoutes)
            val candidateTripIds = trips.map { it.tripId }.toHashSet()
            if (candidateTripIds.isEmpty()) return@withContext GtfsStaticData()

            // Single pass: find trips that serve a stop in the region (avoids extra full stop_times scan)
            onProgress?.invoke("mapping", 0.45f)
            val tripIdsServingRegion = HashSet<String>(candidateTripIds.size / 4 + 1)
            ZipFile(zipFile).use { zip ->
                val entry = zip.entries().asSequence().firstOrNull { it.name.substringAfterLast('/').equals("stop_times.txt", ignoreCase = true) }
                if (entry != null) {
                    zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { reader ->
                        val header = reader.readLine() ?: return@use
                        val headers = parseCsvHeader(header.removePrefix("\uFEFF"))
                        val tripIdx = headers.indexOf("trip_id")
                        val stopIdx = headers.indexOf("stop_id")
                        if (tripIdx >= 0 && stopIdx >= 0) {
                            var line: String? = reader.readLine()
                            while (line != null) {
                                if (line.isNotEmpty()) {
                                    val cols = parseCsvLineFast(line)
                                    val tripId = cols.getOrElse(tripIdx) { "" }
                                    if (tripId in candidateTripIds) {
                                        val stopId = cols.getOrElse(stopIdx) { "" }
                                        if (stopId in regionStopIds) tripIdsServingRegion.add(tripId)
                                    }
                                }
                                line = reader.readLine()
                            }
                        }
                    }
                }
            }
            val selectedTrips = trips.filter { it.tripId in tripIdsServingRegion }
            val selectedRouteIds = selectedTrips.map { it.routeId }.toHashSet()
            if (selectedRouteIds.isEmpty()) return@withContext GtfsStaticData()

            onProgress?.invoke("subset", 0.60f)
            val servingTripIds = selectedTrips.map { it.tripId }.toHashSet()
            val data = parser.parse(zipFile, selectedRouteIds, { stage, frac ->
                val mapped = 0.60f + (frac * 0.40f)
                onProgress?.invoke(stage, mapped)
            }, onStopTimesBatch, wantedTripIds = servingTripIds, onShapesBatch = onShapesBatch)
            val regionStops = data.stops.filter { s -> s.lat != null && s.lon != null && regionStopIds.contains(s.stopId) }
            data.copy(stops = regionStops)
        } catch (e: Exception) {
            Timber.e(e, "GTFS static parse error for $source")
            throw e
        }
    }

    suspend fun syncSource(source: String, url: String, cacheFile: File, onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null, onParsing: ((stage: String, fraction: Float) -> Unit)? = null): GtfsStaticData = withContext(Dispatchers.IO) {
        val file = downloadIfNeeded(url, cacheFile, onProgress) ?: return@withContext GtfsStaticData()
        onParsing?.invoke("start", 0f)
        val localDao = dao
        var streamedStopTimes = 0
        var clearedStopTimes = false
        var streamedShapes = 0
        var clearedShapes = false
        val data = loadRegionSubset(source, file, onParsing, onStopTimesBatch = { batch ->
            if (localDao != null) {
                kotlinx.coroutines.runBlocking {
                    if (!clearedStopTimes) {
                        localDao.clearStopTimes(source)
                        clearedStopTimes = true
                    }
                    localDao.insertStopTimes(batch.map { StopTimeEntity(tripId = it.tripId, stopId = it.stopId, arrivalTime = it.arrivalTime, departureTime = it.departureTime, stopSequence = it.stopSequence, source = source) })
                }
                streamedStopTimes += batch.size
            }
        }, onShapesBatch = { batch ->
            if (localDao != null) {
                kotlinx.coroutines.runBlocking {
                    if (!clearedShapes) {
                        localDao.clearShapes(source)
                        clearedShapes = true
                    }
                    localDao.insertShapes(batch.map { ShapePointEntity(shapeId = it.shapeId, lat = it.lat, lon = it.lon, sequence = it.sequence, source = source) })
                }
                streamedShapes += batch.size
            }
        })
        if (localDao != null) {
            val hasUsableData = data.stops.isNotEmpty() || data.routes.isNotEmpty()
            if (!hasUsableData) {
                Timber.w("GTFS sync $source produced no usable stops/routes; keeping existing DB data")
            } else {
                if (!clearedStopTimes) localDao.clearStopTimes(source)
                localDao.clearCalendarDates(source)
                localDao.clearCalendar(source)
                if (!clearedShapes) localDao.clearShapes(source)
                localDao.clearTrips(source)
                localDao.clearStops(source)
                localDao.clearRoutes(source)
                data.routes.chunked(2000).forEach { chunk -> localDao.insertRoutes(chunk.map { RouteEntity(it.routeId, it.agencyId, it.shortName, it.longName, it.type, source) }) }
                data.stops.chunked(2000).forEach { chunk -> localDao.insertStops(chunk.map { StopEntity(it.stopId, it.name, it.lat, it.lon, source) }) }
                data.trips.chunked(2000).forEach { chunk -> localDao.insertTrips(chunk.map { TripEntity(it.tripId, it.routeId, it.serviceId, it.headsign, it.directionId, it.shapeId, source) }) }
                if (streamedShapes == 0 && data.shapes.isNotEmpty()) {
                    data.shapes.chunked(2000).forEach { chunk -> localDao.insertShapes(chunk.map { ShapePointEntity(shapeId = it.shapeId, lat = it.lat, lon = it.lon, sequence = it.sequence, source = source) }) }
                }
                data.calendar.chunked(2000).forEach { chunk -> localDao.insertCalendar(chunk.map { CalendarEntity(serviceId = it.serviceId, monday = it.monday, tuesday = it.tuesday, wednesday = it.wednesday, thursday = it.thursday, friday = it.friday, saturday = it.saturday, sunday = it.sunday, startDate = it.startDate, endDate = it.endDate, source = source) }) }
                data.calendarDates.chunked(2000).forEach { chunk -> localDao.insertCalendarDates(chunk.map { CalendarDateEntity(serviceId = it.serviceId, date = it.date, exceptionType = it.exceptionType, source = source) }) }
                if (streamedStopTimes == 0 && data.stopTimes.isNotEmpty()) {
                    data.stopTimes.chunked(2000).forEach { chunk -> localDao.insertStopTimes(chunk.map { StopTimeEntity(tripId = it.tripId, stopId = it.stopId, arrivalTime = it.arrivalTime, departureTime = it.departureTime, stopSequence = it.stopSequence, source = source) }) }
                }
                pruneAfterSync(source)
            }
        }
        GtfsStaticData(routes = data.routes, stops = data.stops)
    }

    private fun pruneAfterSync(source: String) {
        val database = db ?: return
        runCatching {
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").close()
        }.onFailure { Timber.w(it, "WAL checkpoint failed after sync $source") }
        runCatching {
            val freelist = database.openHelper.writableDatabase.query("PRAGMA freelist_count").use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
            // VACUUM only when significant free pages exist (avoids expensive rebuild on small DBs)
            if (freelist > 1000L) {
                database.openHelper.writableDatabase.execSQL("VACUUM")
                Timber.i("GTFS DB VACUUM after $source sync, freelist=$freelist")
            }
        }.onFailure { Timber.w(it, "VACUUM/check failed after sync $source") }
    }

    suspend fun getStopsForRegion(): List<StopEntity> = withContext(Dispatchers.IO) {
        val dao = dao ?: return@withContext emptyList()
        dao.allStops().filter { s ->
            val lat = s.lat ?: return@filter false
            val lon = s.lon ?: return@filter false
            RegionTransitFilter.inServiceArea(lat, lon)
        }
    }

    private fun parseCsvHeader(line: String): List<String> = parseCsvLineFast(line).map { it.trim() }

    private fun parseCsvLineFast(line: String): List<String> {
        val out = ArrayList<String>(8)
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> { out.add(cur.toString()); cur.setLength(0) }
                else -> cur.append(c)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }
}
