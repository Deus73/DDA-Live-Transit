package com.dda.livetransit.core.transit.filter

import com.dda.livetransit.core.transit.model.TransitVehicle

/**
 * Filters vehicles/static routes to the supported service area:
 * - Zeeland (NL): bus services
 * - West-Vlaanderen and Oost-Vlaanderen (BE): all De Lijn services
 *
 * Geographic bounds are generous province-level boxes; they are used as a guardrail,
 * not as a precise administrative border.
 */
object RegionTransitFilter {
    private data class Box(val minLat: Double, val maxLat: Double, val minLon: Double, val maxLon: Double) {
        fun contains(lat: Double, lon: Double): Boolean = lat in minLat..maxLat && lon in minLon..maxLon
    }

    private val ZEELAND = Box(51.20, 51.85, 3.30, 4.30)
    private val WEST_VLAANDEREN = Box(50.70, 51.40, 2.50, 3.60)
    private val OOST_VLAANDEREN = Box(50.72, 51.40, 3.30, 4.35)

    private val BE_BOXES = listOf(WEST_VLAANDEREN, OOST_VLAANDEREN)
    private val ALL_BOXES = listOf(ZEELAND, WEST_VLAANDEREN, OOST_VLAANDEREN)

    fun inServiceArea(lat: Double?, lon: Double?): Boolean {
        if (lat == null || lon == null) return false
        return ALL_BOXES.any { it.contains(lat, lon) }
    }

    fun inZeeland(lat: Double, lon: Double): Boolean = ZEELAND.contains(lat, lon)
    fun inWestOrEastFlanders(lat: Double, lon: Double): Boolean = BE_BOXES.any { it.contains(lat, lon) }

    fun isSupportedVehicle(vehicle: TransitVehicle): Boolean {
        val lat = vehicle.latitude
        val lon = vehicle.longitude
        val op = vehicle.operator.lowercase()
        val isBe = op.contains("delijn") || op.contains("de lijn")
        val isNl = op.contains("ovapi") || op.contains("connexxion") || op.contains("ebs") || op.contains("keolis")
        return when {
            lat != null && lon != null && isBe -> inWestOrEastFlanders(lat, lon)
            lat != null && lon != null && isNl -> inZeeland(lat, lon)
            lat != null && lon != null -> inServiceArea(lat, lon)
            isBe || isNl -> true // no coords yet; keep and let UI mark as estimated/stale
            else -> false
        }
    }

    fun filter(vehicles: List<TransitVehicle>): List<TransitVehicle> = vehicles.filter(::isSupportedVehicle)
}
