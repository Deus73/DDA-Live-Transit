package com.dda.livetransit.core.transit.filter

import com.dda.livetransit.core.transit.model.PositionType
import com.dda.livetransit.core.transit.model.TransitVehicle
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionTransitFilterTest {
    private fun vehicle(line: String, lat: Double?, lon: Double?, operator: String = "OVapi-NL") = TransitVehicle(
        id = "v1", operator = operator, lineNumber = line, tripId = null, latitude = lat, longitude = lon,
        bearing = null, speedKmh = null, destination = null, previousStop = null, nextStop = null,
        expectedArrivalEpochSeconds = null, delaySeconds = null, lastUpdateEpochSeconds = null,
        source = operator, positionType = PositionType.LIVE_GPS, routeId = null
    )

    @Test fun acceptsZeelandBus() { assertTrue(RegionTransitFilter.isSupportedVehicle(vehicle("20", 51.50, 3.89, operator = "OVapi-NL"))) }
    @Test fun acceptsWestFlanders() { assertTrue(RegionTransitFilter.isSupportedVehicle(vehicle("1", 51.21, 3.22, operator = "DeLijn"))) }
    @Test fun acceptsEastFlanders() { assertTrue(RegionTransitFilter.isSupportedVehicle(vehicle("5", 51.05, 3.73, operator = "DeLijn"))) }
    @Test fun rejectsAntwerp() { assertFalse(RegionTransitFilter.isSupportedVehicle(vehicle("1", 51.22, 4.40, operator = "DeLijn"))) }
    @Test fun rejectsAmsterdam() { assertFalse(RegionTransitFilter.isSupportedVehicle(vehicle("1", 52.37, 4.89, operator = "OVapi-NL"))) }
    @Test fun acceptsUnknownCoordsFromKnownOperator() { assertTrue(RegionTransitFilter.isSupportedVehicle(vehicle("1", null, null, operator = "DeLijn"))) }
}
