package com.dda.livetransit.core.transit.repository

import com.dda.livetransit.core.transit.api.GtfsRtApi
import com.dda.livetransit.core.transit.gtfs.GtfsRealtimeParser
import com.dda.livetransit.core.transit.model.TransitVehicle
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.io.path.createTempDirectory

class TransitRepositoryCacheTest {
    @Test
    fun fallsBackToCacheOnFailure() = runTest {
        val api = mockk<GtfsRtApi>()
        val parser = mockk<GtfsRealtimeParser>()
        val dir = createTempDirectory().toFile()
        val repo = TransitRepository(api, parser, dir)
        val bytes = byteArrayOf(1,2,3)
        val vehicle = TransitVehicle(id="v1", operator="OVapi-NL", lineNumber="42", tripId=null, latitude=51.3, longitude=3.22, bearing=null, speedKmh=null, destination=null, previousStop=null, nextStop=null, expectedArrivalEpochSeconds=null, delaySeconds=null, lastUpdateEpochSeconds=null, source="OVapi-NL", positionType=com.dda.livetransit.core.transit.model.PositionType.LIVE_GPS, routeId=null)
        coEvery { api.getFeed(any()) } returns bytes.toResponseBody() andThenThrows RuntimeException("down")
        every { parser.parseVehiclePositions(bytes, "OVapi-NL") } returns GtfsRealtimeParser.Feed(vehicles = listOf(vehicle))

        val first = repo.fetchVehicles("http://x/veh", "OVapi-NL")
        assertTrue(first.second.ok)
        assertEquals(1, first.first.size)

        val second = repo.fetchVehicles("http://x/veh", "OVapi-NL")
        assertTrue(second.second.ok)
        assertEquals(1, second.first.size)
        assertTrue(second.second.lastError?.contains("Cache") == true)
    }
}
