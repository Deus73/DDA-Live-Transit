package com.dda.livetransit.core.transit.gtfs

data class GtfsRoute(val routeId: String, val agencyId: String?, val shortName: String?, val longName: String?, val type: Int?)
data class GtfsStop(val stopId: String, val name: String?, val lat: Double?, val lon: Double?)
data class GtfsTrip(val tripId: String, val routeId: String, val serviceId: String?, val headsign: String?, val directionId: Int?, val shapeId: String?)
data class GtfsShapePoint(val shapeId: String, val lat: Double, val lon: Double, val sequence: Int)
data class GtfsStopTime(val tripId: String, val stopId: String, val arrivalTime: String?, val departureTime: String?, val stopSequence: Int)
data class GtfsCalendar(val serviceId: String, val monday: Boolean, val tuesday: Boolean, val wednesday: Boolean, val thursday: Boolean, val friday: Boolean, val saturday: Boolean, val sunday: Boolean, val startDate: String, val endDate: String)
data class GtfsCalendarDate(val serviceId: String, val date: String, val exceptionType: Int)

data class GtfsStaticData(
    val routes: List<GtfsRoute> = emptyList(),
    val stops: List<GtfsStop> = emptyList(),
    val trips: List<GtfsTrip> = emptyList(),
    val shapes: List<GtfsShapePoint> = emptyList(),
    val stopTimes: List<GtfsStopTime> = emptyList(),
    val calendar: List<GtfsCalendar> = emptyList(),
    val calendarDates: List<GtfsCalendarDate> = emptyList(),
)
