package com.dda.livetransit.core.transit.model

data class TransitVehicle(
    val id: String,
    val operator: String,
    val lineNumber: String?,
    val tripId: String?,
    val latitude: Double?,
    val longitude: Double?,
    val bearing: Float?,
    val speedKmh: Float?,
    val destination: String?,
    val previousStop: String?,
    val nextStop: String?,
    val expectedArrivalEpochSeconds: Long?,
    val delaySeconds: Int?,
    val lastUpdateEpochSeconds: Long?,
    val source: String,
    val positionType: PositionType,
    val dataQuality: String? = null,
    val routeId: String? = null,
    val directionId: Int? = null,
)
