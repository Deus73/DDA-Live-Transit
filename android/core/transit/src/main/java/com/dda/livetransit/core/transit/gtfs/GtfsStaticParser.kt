package com.dda.livetransit.core.transit.gtfs

import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipFile

class GtfsStaticParser {

    fun parseRoutesOnly(file: File): List<GtfsRoute> = ZipFile(file).use { zip ->
        readEntry(zip, "routes.txt") { parseRoutes(it) }.orEmpty()
    }

    fun parseStopsOnly(file: File): List<GtfsStop> = ZipFile(file).use { zip ->
        readEntry(zip, "stops.txt") { parseStops(it, null) }.orEmpty()
    }

    fun parseTripsForRoutes(file: File, wantedRouteIds: Set<String>): List<GtfsTrip> = ZipFile(file).use { zip ->
        readEntry(zip, "trips.txt") { parseTrips(it, wantedRouteIds) }.orEmpty()
    }

    fun parseStopIdsForTripIds(file: File, wantedTripIds: Set<String>): Set<String> = ZipFile(file).use { zip ->
        val out = HashSet<String>()
        readEntry(zip, "stop_times.txt") { input ->
            readCsv(input) { m ->
                val tripId = m["trip_id"] ?: return@readCsv null
                if (tripId in wantedTripIds) m["stop_id"]?.let { out.add(it) }
                null
            }
        }
        out
    }

    fun parse(file: File, wantedRouteIds: Set<String>? = null, onProgress: ((stage: String, fraction: Float) -> Unit)? = null, onStopTimesBatch: ((List<GtfsStopTime>) -> Unit)? = null, wantedTripIds: Set<String>? = null, onShapesBatch: ((List<GtfsShapePoint>) -> Unit)? = null): GtfsStaticData {
        ZipFile(file).use { zip ->
            onProgress?.invoke("routes", 0.1f)
            val routes = readEntry(zip, "routes.txt") { parseRoutes(it) }.orEmpty()
            val selectedRouteIds = wantedRouteIds ?: routes.map { it.routeId }.toSet()
            onProgress?.invoke("trips", 0.2f)
            val allTrips = readEntry(zip, "trips.txt") { parseTrips(it, selectedRouteIds) }.orEmpty()
            val trips = if (wantedTripIds != null) allTrips.filter { it.tripId in wantedTripIds } else allTrips
            val tripIds = trips.map { it.tripId }.toSet()
            val shapeIds = trips.mapNotNull { it.shapeId }.toSet()
            onProgress?.invoke("stop_times", 0.35f)
            val stopIdsSet = HashSet<String>()
            val tripFilter = if (wantedTripIds != null || wantedRouteIds != null) tripIds else null
            val stopTimes = if (onStopTimesBatch != null) {
                readEntry(zip, "stop_times.txt") { parseStopTimesBatched(it, tripFilter, onStopTimesBatch, stopIdsSet) }
                emptyList()
            } else {
                val st = readEntry(zip, "stop_times.txt") { parseStopTimes(it, tripFilter) }.orEmpty()
                st.forEach { stopIdsSet.add(it.stopId) }
                st
            }
            val stopIds = stopIdsSet.ifEmpty { null }
            onProgress?.invoke("stops", 0.7f)
            val stops = readEntry(zip, "stops.txt") { parseStops(it, stopIds) }.orEmpty()
            onProgress?.invoke("shapes", 0.8f)
            val shapes = if (onShapesBatch != null) {
                readEntry(zip, "shapes.txt") { parseShapesBatched(it, shapeIds.takeIf { wantedRouteIds != null }, onShapesBatch) }
                emptyList()
            } else {
                readEntry(zip, "shapes.txt") { parseShapes(it, shapeIds.takeIf { wantedRouteIds != null }) }.orEmpty()
            }
            onProgress?.invoke("calendar", 0.90f)
            val calendar = readEntry(zip, "calendar.txt") { parseCalendar(it) }.orEmpty()
            onProgress?.invoke("calendar_dates", 0.95f)
            val calendarDates = readEntry(zip, "calendar_dates.txt") { parseCalendarDates(it) }.orEmpty()
            onProgress?.invoke("done", 1f)
            return GtfsStaticData(
                routes = routes.filter { it.routeId in selectedRouteIds },
                stops = stops,
                trips = trips,
                shapes = shapes,
                stopTimes = stopTimes,
                calendar = calendar,
                calendarDates = calendarDates,
            )
        }
    }

    private fun <T> readEntry(zip: ZipFile, name: String, block: (InputStream) -> T): T? {
        val entry = zip.entries().asSequence().firstOrNull { it.name.substringAfterLast('/').equals(name, ignoreCase = true) } ?: return null
        return zip.getInputStream(entry).use(block)
    }

    private fun parseRoutes(input: InputStream): List<GtfsRoute> = readCsv(input) { m ->
        val id = m["route_id"] ?: return@readCsv null
        GtfsRoute(id, m["agency_id"], m["route_short_name"], m["route_long_name"], m["route_type"]?.toIntOrNull())
    }

    private fun parseStops(input: InputStream, wantedStopIds: Set<String>? = null): List<GtfsStop> = readCsv(input) { m ->
        val id = m["stop_id"] ?: return@readCsv null
        if (wantedStopIds != null && id !in wantedStopIds) return@readCsv null
        GtfsStop(id, m["stop_name"], m["stop_lat"]?.toDoubleOrNull(), m["stop_lon"]?.toDoubleOrNull())
    }

    private fun parseTrips(input: InputStream, wantedRouteIds: Set<String>): List<GtfsTrip> = readCsv(input) { m ->
        val routeId = m["route_id"] ?: return@readCsv null
        if (routeId !in wantedRouteIds) return@readCsv null
        val tripId = m["trip_id"] ?: return@readCsv null
        GtfsTrip(tripId, routeId, m["service_id"], m["trip_headsign"], m["direction_id"]?.toIntOrNull(), m["shape_id"])
    }

    private fun parseShapes(input: InputStream, wantedShapeIds: Set<String>?): List<GtfsShapePoint> = readCsv(input) { m ->
        val id = m["shape_id"] ?: return@readCsv null
        if (wantedShapeIds != null && id !in wantedShapeIds) return@readCsv null
        val lat = m["shape_pt_lat"]?.toDoubleOrNull() ?: return@readCsv null
        val lon = m["shape_pt_lon"]?.toDoubleOrNull() ?: return@readCsv null
        val seq = m["shape_pt_sequence"]?.toIntOrNull() ?: return@readCsv null
        GtfsShapePoint(id, lat, lon, seq)
    }

    private fun parseStopTimes(input: InputStream, wantedTripIds: Set<String>?): List<GtfsStopTime> = readCsv(input) { m ->
        val tripId = m["trip_id"] ?: return@readCsv null
        if (wantedTripIds != null && tripId !in wantedTripIds) return@readCsv null
        val stopId = m["stop_id"] ?: return@readCsv null
        val seq = m["stop_sequence"]?.toIntOrNull() ?: return@readCsv null
        GtfsStopTime(tripId, stopId, m["arrival_time"], m["departure_time"], seq)
    }

    private fun parseStopTimesBatched(input: InputStream, wantedTripIds: Set<String>?, onBatch: (List<GtfsStopTime>) -> Unit, stopIdsOut: MutableSet<String>) {
        readCsvBatched(input, 2000, { m ->
            val tripId = m["trip_id"] ?: return@readCsvBatched null
            if (wantedTripIds != null && tripId !in wantedTripIds) return@readCsvBatched null
            val stopId = m["stop_id"] ?: return@readCsvBatched null
            val seq = m["stop_sequence"]?.toIntOrNull() ?: return@readCsvBatched null
            stopIdsOut.add(stopId)
            GtfsStopTime(tripId, stopId, m["arrival_time"], m["departure_time"], seq)
        }, onBatch)
    }

    private fun parseShapesBatched(input: InputStream, wantedShapeIds: Set<String>?, onBatch: (List<GtfsShapePoint>) -> Unit) {
        readCsvBatched(input, 4000, { m ->
            val id = m["shape_id"] ?: return@readCsvBatched null
            if (wantedShapeIds != null && id !in wantedShapeIds) return@readCsvBatched null
            val lat = m["shape_pt_lat"]?.toDoubleOrNull() ?: return@readCsvBatched null
            val lon = m["shape_pt_lon"]?.toDoubleOrNull() ?: return@readCsvBatched null
            val seq = m["shape_pt_sequence"]?.toIntOrNull() ?: return@readCsvBatched null
            GtfsShapePoint(id, lat, lon, seq)
        }, onBatch)
    }

    private fun parseCalendar(input: InputStream): List<GtfsCalendar> = readCsv(input) { m ->
        val id = m["service_id"] ?: return@readCsv null
        fun b(k: String) = m[k] == "1"
        GtfsCalendar(id, b("monday"), b("tuesday"), b("wednesday"), b("thursday"), b("friday"), b("saturday"), b("sunday"), m["start_date"] ?: "", m["end_date"] ?: "")
    }

    private fun parseCalendarDates(input: InputStream): List<GtfsCalendarDate> = readCsv(input) { m ->
        val id = m["service_id"] ?: return@readCsv null
        val date = m["date"] ?: return@readCsv null
        val ex = m["exception_type"]?.toIntOrNull() ?: return@readCsv null
        GtfsCalendarDate(id, date, ex)
    }

    private fun <T> readCsvBatched(input: InputStream, batchSize: Int, map: (Map<String, String>) -> T?, onBatch: (List<T>) -> Unit) {
        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
            val headerLine = reader.readLine() ?: return
            val headers = parseCsvLine(headerLine.removePrefix("\uFEFF")).map { it.trim() }
            var batch = ArrayList<T>(batchSize)
            var line: String? = reader.readLine()
            while (line != null) {
                if (line.isNotEmpty()) {
                    val cols = parseCsvLine(line)
                    val row = HashMap<String, String>(headers.size)
                    for (i in headers.indices) row[headers[i]] = cols.getOrElse(i) { "" }
                    map(row)?.let { batch.add(it) }
                    if (batch.size >= batchSize) { onBatch(batch); batch = ArrayList(batchSize) }
                }
                line = reader.readLine()
            }
            if (batch.isNotEmpty()) onBatch(batch)
        }
    }

    private fun <T> readCsv(input: InputStream, map: (Map<String, String>) -> T?): List<T> {
        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
            val headerLine = reader.readLine() ?: return emptyList()
            val headers = parseCsvLine(headerLine.removePrefix("\uFEFF")).map { it.trim() }
            val out = ArrayList<T>(1024)
            var line: String? = reader.readLine()
            while (line != null) {
                if (line.isNotEmpty()) {
                    val cols = parseCsvLine(line)
                    val row = HashMap<String, String>(headers.size)
                    for (i in headers.indices) row[headers[i]] = cols.getOrElse(i) { "" }
                    map(row)?.let { out.add(it) }
                }
                line = reader.readLine()
            }
            return out
        }
    }

    private fun parseCsvLine(line: String): List<String> {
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
