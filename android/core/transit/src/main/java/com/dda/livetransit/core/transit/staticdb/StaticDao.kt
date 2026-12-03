package com.dda.livetransit.core.transit.staticdb

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface StaticDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertRoutes(items: List<RouteEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertStops(items: List<StopEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertTrips(items: List<TripEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertShapes(items: List<ShapePointEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertStopTimes(items: List<StopTimeEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertCalendar(items: List<CalendarEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertCalendarDates(items: List<CalendarDateEntity>)

    @Query("DELETE FROM static_routes WHERE source=:source") suspend fun clearRoutes(source:String)
    @Query("DELETE FROM static_stops WHERE source=:source") suspend fun clearStops(source:String)
    @Query("DELETE FROM static_trips WHERE source=:source") suspend fun clearTrips(source:String)
    @Query("DELETE FROM static_shapes WHERE source=:source") suspend fun clearShapes(source:String)
    @Query("DELETE FROM static_stop_times WHERE source=:source") suspend fun clearStopTimes(source:String)
    @Query("DELETE FROM static_calendar WHERE source=:source") suspend fun clearCalendar(source:String)
    @Query("DELETE FROM static_calendar_dates WHERE source=:source") suspend fun clearCalendarDates(source:String)

    @Query("SELECT * FROM static_routes WHERE shortName=:shortName") suspend fun routesByShortName(shortName:String): List<RouteEntity>
    @Query("SELECT * FROM static_routes") suspend fun allRoutes(): List<RouteEntity>
    @Query("SELECT * FROM static_stops") suspend fun allStops(): List<StopEntity>
    @Query("SELECT * FROM static_stops ORDER BY name LIMIT :limit") suspend fun allStopsLimited(limit: Int): List<StopEntity>
    @Query("SELECT * FROM static_stops WHERE name LIKE '%' || :q || '%' LIMIT 50") suspend fun searchStops(q:String): List<StopEntity>
    @Query("SELECT * FROM static_stops WHERE stopId IN (SELECT stopId FROM static_stop_times WHERE tripId IN (SELECT tripId FROM static_trips WHERE routeId IN (:routeIds)))") suspend fun stopsForRoutes(routeIds: List<String>): List<StopEntity>
    @Query("SELECT * FROM static_shapes WHERE shapeId IN (SELECT shapeId FROM static_trips WHERE routeId IN (:routeIds)) ORDER BY shapeId, sequence") suspend fun shapesForRoutes(routeIds: List<String>): List<ShapePointEntity>
    @Query("SELECT DISTINCT t.routeId FROM static_stop_times st JOIN static_trips t ON st.tripId = t.tripId WHERE st.stopId = :stopId") suspend fun routeIdsForStop(stopId: String): List<String>
    @Query("SELECT DISTINCT routeId FROM static_trips WHERE headsign LIKE '%' || :q || '%' LIMIT 30") suspend fun routeIdsByHeadsign(q: String): List<String>

    @Query("""
        SELECT st.departureTime AS departureTime, st.stopId AS stopId, s.name AS stopName, s.lat AS stopLat, s.lon AS stopLon,
               t.headsign AS headsign, t.tripId AS tripId, t.serviceId AS serviceId, r.shortName AS routeShortName, r.longName AS routeLongName
        FROM static_stop_times st
        JOIN static_trips t ON st.tripId = t.tripId
        JOIN static_stops s ON st.stopId = s.stopId
        JOIN static_routes r ON t.routeId = r.routeId
        WHERE t.routeId IN (:routeIds) AND st.stopSequence = 1 AND st.departureTime >= :afterTime
        ORDER BY st.departureTime
        LIMIT :limit
    """)
    suspend fun nextDeparturesForRoutes(routeIds: List<String>, afterTime: String, limit: Int = 20): List<NextDepartureRow>

    @Query("SELECT * FROM static_calendar WHERE serviceId IN (:serviceIds)")
    suspend fun calendarForServices(serviceIds: List<String>): List<CalendarEntity>

    @Query("SELECT * FROM static_calendar_dates WHERE serviceId IN (:serviceIds) AND date = :date")
    suspend fun calendarDatesForServices(serviceIds: List<String>, date: String): List<CalendarDateEntity>

    @Query("""
        SELECT DISTINCT st.departureTime AS departureTime, t.headsign AS headsign, t.serviceId AS serviceId, r.shortName AS routeShortName, r.longName AS routeLongName
        FROM static_stop_times st
        JOIN static_trips t ON st.tripId = t.tripId
        JOIN static_routes r ON t.routeId = r.routeId
        WHERE st.stopId = :stopId AND st.departureTime >= :afterTime
        ORDER BY st.departureTime
        LIMIT :limit
    """)
    suspend fun departuresForStop(stopId: String, afterTime: String, limit: Int = 30): List<StopDepartureRow>

    @Transaction
    suspend fun replaceSource(source:String, routes:List<RouteEntity>, stops:List<StopEntity>, trips:List<TripEntity>, shapes:List<ShapePointEntity>, stopTimes:List<StopTimeEntity>, calendar:List<CalendarEntity> = emptyList(), calendarDates:List<CalendarDateEntity> = emptyList()) {
        clearCalendarDates(source); clearCalendar(source); clearStopTimes(source); clearShapes(source); clearTrips(source); clearStops(source); clearRoutes(source)
        insertRoutes(routes); insertStops(stops); insertTrips(trips); insertShapes(shapes); insertStopTimes(stopTimes)
        if (calendar.isNotEmpty()) insertCalendar(calendar)
        if (calendarDates.isNotEmpty()) insertCalendarDates(calendarDates)
    }

    @Transaction
    suspend fun clearAndInsertMeta(source:String, routes:List<RouteEntity>, stops:List<StopEntity>, trips:List<TripEntity>, shapes:List<ShapePointEntity>, calendar:List<CalendarEntity> = emptyList(), calendarDates:List<CalendarDateEntity> = emptyList(), clearStopTimesToo: Boolean = true) {
        clearCalendarDates(source); clearCalendar(source)
        if (clearStopTimesToo) clearStopTimes(source)
        clearShapes(source); clearTrips(source); clearStops(source); clearRoutes(source)
        if (routes.isNotEmpty()) insertRoutes(routes)
        if (stops.isNotEmpty()) insertStops(stops)
        if (trips.isNotEmpty()) insertTrips(trips)
        if (shapes.isNotEmpty()) insertShapes(shapes)
        if (calendar.isNotEmpty()) insertCalendar(calendar)
        if (calendarDates.isNotEmpty()) insertCalendarDates(calendarDates)
    }
}

data class NextDepartureRow(
    val departureTime: String?,
    val stopId: String,
    val stopName: String?,
    val stopLat: Double?,
    val stopLon: Double?,
    val headsign: String?,
    val tripId: String,
    val serviceId: String?,
    val routeShortName: String?,
    val routeLongName: String?,
)

data class StopDepartureRow(
    val departureTime: String?,
    val headsign: String?,
    val serviceId: String?,
    val routeShortName: String?,
    val routeLongName: String?,
)
