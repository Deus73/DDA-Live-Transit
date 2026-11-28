package com.dda.livetransit.core.transit.gtfs

import org.junit.Assert.assertTrue
import org.junit.Test

class GtfsRealtimeAlertsTest {
    @Test
    fun emptyAlertsPayloadReturnsEmpty() {
        val parser = GtfsRealtimeParser()
        val alerts = parser.parseAlerts(ByteArray(0), "test")
        assertTrue(alerts.isEmpty())
    }
}
