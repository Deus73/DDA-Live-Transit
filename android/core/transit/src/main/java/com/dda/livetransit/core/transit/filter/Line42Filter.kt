package com.dda.livetransit.core.transit.filter

import com.dda.livetransit.core.transit.model.TransitVehicle

/**
 * Filters vehicles for line 42 Brugge-Breskens corridor.
 * Uses line number match plus geographic bounding box to avoid false positives
 * from other regions/operators that also use line number 42.
 */
object Line42Filter {
    // Broad corridor bounding box: Brugge/Breskens area
    private const val MIN_LAT = 51.15
    private const val MAX_LAT = 51.40
    private const val MIN_LON = 3.10
    private const val MAX_LON = 3.65

    private val allowedOperators = setOf("ovapi-nl", "delijn", "connexxion", "de lijn")

    fun isLine42(vehicle: TransitVehicle): Boolean {
        val line = vehicle.lineNumber?.trim()?.lowercase()
        val route = vehicle.routeId?.lowercase().orEmpty()
        val lineMatch = line == "42" || line == "n42" || route.endsWith(":42") || route.endsWith(":n42") || route.contains("line:42") || route.contains("route:42")
        if (!lineMatch) return false
        val lat = vehicle.latitude
        val lon = vehicle.longitude
        val inCorridor = lat != null && lon != null && lat in MIN_LAT..MAX_LAT && lon in MIN_LON..MAX_LON
        val op = vehicle.operator.lowercase()
        val operatorOk = allowedOperators.any { op.contains(it) }
        return inCorridor || operatorOk
    }

    fun filter(vehicles: List<TransitVehicle>): List<TransitVehicle> = vehicles.filter(::isLine42)
}
