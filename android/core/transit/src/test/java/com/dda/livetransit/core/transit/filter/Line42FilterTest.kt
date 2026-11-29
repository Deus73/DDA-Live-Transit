package com.dda.livetransit.core.transit.filter

import com.dda.livetransit.core.transit.model.PositionType
import com.dda.livetransit.core.transit.model.TransitVehicle
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Line42FilterTest {
    private fun vehicle(line: String?, lat: Double?, lon: Double?, operator: String = "OVapi-NL", routeId: String? = null) =
        TransitVehicle(
            id = "t:1", operator = operator, lineNumber = line, tripId = null,
            latitude = lat, longitude = lon, bearing = null, speedKmh = null,
            destination = null, previousStop = null, nextStop = null,
            expectedArrivalEpochSeconds = null, delaySeconds = null,
            lastUpdateEpochSeconds = null, source = operator,
            positionType = PositionType.LIVE_GPS, routeId = routeId
        )

    @Test fun acceptsLine42InCorridor() { assertTrue(Line42Filter.isLine42(vehicle("42", 51.31, 3.22))) }
    @Test fun rejectsOtherLineInCorridor() { assertFalse(Line42Filter.isLine42(vehicle("41", 51.31, 3.22))) }
    @Test fun rejectsLine42FarAway() { assertFalse(Line42Filter.isLine42(vehicle("42", 52.37, 4.89, operator = "Unknown"))) }
    @Test fun acceptsAllowedOperatorEvenIfCoordsMissing() { assertTrue(Line42Filter.isLine42(vehicle("42", null, null, operator = "OVapi-NL"))) }
    @Test fun acceptsN42Variant() { assertTrue(Line42Filter.isLine42(vehicle("N42", 51.31, 3.22))) }
    @Test fun rejectsNon42Route() { assertFalse(Line42Filter.isLine42(vehicle("142", 51.31, 3.22))) }
}
