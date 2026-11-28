package com.dda.livetransit.core.transit.gtfs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GtfsRealtimeParserTest {
    @Test
    fun emptyPayloadReturnsNoVehicles() {
        val parser = GtfsRealtimeParser()
        val feed = parser.parseVehiclePositions(ByteArray(0), "test")
        assertTrue(feed.vehicles.isEmpty())
    }

    @Test
    fun malformedPayloadDoesNotCrash() {
        val parser = GtfsRealtimeParser()
        val feed = parser.parseVehiclePositions(byteArrayOf(0x00, 0x01, 0x02, 0xFF.toByte()), "test")
        assertTrue(feed.vehicles.size >= 0)
    }
}
