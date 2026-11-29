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

    @Transaction
    suspend fun replaceSource(source:String, routes:List<RouteEntity>, stops:List<StopEntity>, trips:List<TripEntity>, shapes:List<ShapePointEntity>, stopTimes:List<StopTimeEntity>) {
        clearStopTimes(source); clearShapes(source); clearTrips(source); clearStops(source); clearRoutes(source)
        insertRoutes(routes); insertStops(stops); insertTrips(trips); insertShapes(shapes); insertStopTimes(stopTimes)
    }
}
