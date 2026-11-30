package com.dda.livetransit.core.transit.staticdb

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface StaticDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertRoutes(items: List<RouteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertStops(items: List<StopEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTrips(items: List<TripEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertShapes(items: List<ShapePointEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertStopTimes(items: List<StopTimeEntity>)

    @Query("DELETE FROM static_routes WHERE source=:source") suspend fun clearRoutes(source:String)
    @Query("DELETE FROM static_stops WHERE source=:source") suspend fun clearStops(source:String)
    @Query("DELETE FROM static_trips WHERE source=:source") suspend fun clearTrips(source:String)
    @Query("DELETE FROM static_shapes WHERE source=:source") suspend fun clearShapes(source:String)
    @Query("DELETE FROM static_stop_times WHERE source=:source") suspend fun clearStopTimes(source:String)

    @Query("SELECT * FROM static_routes WHERE shortName=:shortName") suspend fun routesByShortName(shortName:String): List<RouteEntity>
    @Query("SELECT * FROM static_routes") suspend fun allRoutes(): List<RouteEntity>
    @Query("SELECT * FROM static_stops") suspend fun allStops(): List<StopEntity>
    @Query("SELECT * FROM static_stops ORDER BY name LIMIT :limit") suspend fun allStopsLimited(limit: Int): List<StopEntity>
    @Query("SELECT * FROM static_stops WHERE name LIKE '%' || :q || '%' LIMIT 50") suspend fun searchStops(q:String): List<StopEntity>
    @Query("SELECT * FROM static_stops WHERE stopId IN (SELECT stopId FROM static_stop_times WHERE tripId IN (SELECT tripId FROM static_trips WHERE routeId IN (:routeIds)))") suspend fun stopsForRoutes(routeIds: List<String>): List<StopEntity>
    @Query("SELECT * FROM static_shapes WHERE shapeId IN (SELECT shapeId FROM static_trips WHERE routeId IN (:routeIds)) ORDER BY shapeId, sequence") suspend fun shapesForRoutes(routeIds: List<String>): List<ShapePointEntity>

    @Query("""
        SELECT st.departureTime AS departureTime, st.stopId AS stopId, s.name AS stopName, s.lat AS stopLat, s.lon AS stopLon,
               t.headsign AS headsign, t.tripId AS tripId, r.shortName AS routeShortName, r.longName AS routeLongName
        FROM static_stop_times st
        JOIN static_trips t ON st.tripId = t.tripId
        JOIN static_stops s ON st.stopId = s.stopId
        JOIN static_routes r ON t.routeId = r.routeId
        WHERE t.routeId IN (:routeIds) AND st.stopSequence = 1 AND st.departureTime >= :afterTime
        ORDER BY st.departureTime
        LIMIT :limit
    """)
    suspend fun nextDeparturesForRoutes(routeIds: List<String>, afterTime: String, limit: Int = 5): List<NextDepartureRow>

    @Transaction
    suspend fun replaceSource(source:String, routes:List<RouteEntity>, stops:List<StopEntity>, trips:List<TripEntity>, shapes:List<ShapePointEntity>, stopTimes:List<StopTimeEntity>) {
        clearStopTimes(source); clearShapes(source); clearTrips(source); clearStops(source); clearRoutes(source)
        insertRoutes(routes); insertStops(stops); insertTrips(trips); insertShapes(shapes); insertStopTimes(stopTimes)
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
    val routeShortName: String?,
    val routeLongName: String?,
)
