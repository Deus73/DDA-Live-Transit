package com.dda.livetransit.core.transit.staticdb

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName="static_routes")
data class RouteEntity(@PrimaryKey val routeId: String, val agencyId: String?, val shortName: String?, val longName: String?, val type: Int?, val source: String)

@Entity(tableName="static_stops", indices=[Index("name")])
data class StopEntity(@PrimaryKey val stopId: String, val name: String?, val lat: Double?, val lon: Double?, val source: String)

@Entity(tableName="static_trips", indices=[Index("routeId"), Index("shapeId")])
data class TripEntity(@PrimaryKey val tripId: String, val routeId: String, val serviceId: String?, val headsign: String?, val directionId: Int?, val shapeId: String?, val source: String)

@Entity(tableName="static_shapes", indices=[Index("shapeId")])
data class ShapePointEntity(@PrimaryKey(autoGenerate=true) val id: Long=0, val shapeId: String, val lat: Double, val lon: Double, val sequence: Int, val source: String)

@Entity(tableName="static_stop_times", indices=[Index("tripId"), Index("stopId")])
data class StopTimeEntity(@PrimaryKey(autoGenerate=true) val id: Long=0, val tripId: String, val stopId: String, val arrivalTime: String?, val departureTime: String?, val stopSequence: Int, val source: String)

@Entity(tableName="static_calendar", indices=[Index("serviceId")])
data class CalendarEntity(
    @PrimaryKey(autoGenerate=true) val id: Long=0,
    val serviceId: String,
    val monday: Boolean, val tuesday: Boolean, val wednesday: Boolean, val thursday: Boolean, val friday: Boolean, val saturday: Boolean, val sunday: Boolean,
    val startDate: String, val endDate: String,
    val source: String,
)

@Entity(tableName="static_calendar_dates", indices=[Index("serviceId"), Index("date")])
data class CalendarDateEntity(
    @PrimaryKey(autoGenerate=true) val id: Long=0,
    val serviceId: String,
    val date: String,
    val exceptionType: Int,
    val source: String,
)
