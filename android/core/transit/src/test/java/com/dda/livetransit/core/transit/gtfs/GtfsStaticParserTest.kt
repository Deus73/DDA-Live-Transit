package com.dda.livetransit.core.transit.gtfs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempFile

class GtfsStaticParserTest {

    private fun zip(entries: Map<String, String>): File {
        val f = createTempFile(suffix = ".zip").toFile()
        ZipOutputStream(f.outputStream()).use { zos ->
            entries.forEach { (name, content) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray())
                zos.closeEntry()
            }
        }
        return f
    }

    @Test
    fun parseRoutesOnlyReadsRoutes() {
        val f = zip(mapOf("routes.txt" to "route_id,agency_id,route_short_name,route_long_name,route_type\nR1,A,42,Brugge-Breskens,3\nR2,A,20,Goes,3\n"))
        val parser = GtfsStaticParser()
        val routes = parser.parseRoutesOnly(f)
        assertEquals(2, routes.size)
        assertEquals("42", routes.first { it.routeId == "R1" }.shortName)
    }

    @Test
    fun parseFiltersByWantedRouteIds() {
        val f = zip(mapOf(
            "routes.txt" to "route_id,route_short_name,route_type\nR1,42,3\nR2,20,3\n",
            "trips.txt" to "route_id,trip_id,shape_id\nR1,T1,S1\nR2,T2,S2\n",
            "stops.txt" to "stop_id,stop_name,stop_lat,stop_lon\nST1,Stop1,51.3,3.2\nST2,Stop2,51.5,3.8\n",
            "stop_times.txt" to "trip_id,stop_id,stop_sequence\nT1,ST1,1\nT2,ST2,1\n",
            "shapes.txt" to "shape_id,shape_pt_lat,shape_pt_lon,shape_pt_sequence\nS1,51.3,3.2,1\nS1,51.31,3.21,2\nS2,51.5,3.8,1\nS2,51.51,3.81,2\n",
            "calendar.txt" to "service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date\nSVC,1,1,1,1,1,0,0,20260101,20261231\n",
        ))
        val parser = GtfsStaticParser()
        val data = parser.parse(f, wantedRouteIds = setOf("R1"))
        assertEquals(1, data.routes.size)
        assertEquals("42", data.routes[0].shortName)
        assertEquals(1, data.trips.size)
        assertEquals(1, data.stops.size)
        assertEquals(2, data.shapes.size)
        assertTrue(data.stopTimes.all { it.tripId == "T1" })
    }
}
