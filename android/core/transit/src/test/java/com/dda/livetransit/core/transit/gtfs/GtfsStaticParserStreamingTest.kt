package com.dda.livetransit.core.transit.gtfs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GtfsStaticParserStreamingTest {
    @Test fun streamsStopTimesInBatches() {
        val tmp = File.createTempFile("gtfs", ".zip")
        ZipOutputStream(tmp.outputStream()).use { z ->
            fun add(name: String, content: String) { z.putNextEntry(ZipEntry(name)); z.write(content.toByteArray()); z.closeEntry() }
            add("routes.txt", "route_id,route_short_name\nR1,1\n")
            add("stops.txt", "stop_id,stop_name,stop_lat,stop_lon\nS1,Stop 1,51.0,3.0\nS2,Stop 2,51.1,3.1\n")
            add("trips.txt", "trip_id,route_id,service_id\nT1,R1,SV1\n")
            add("stop_times.txt", "trip_id,stop_id,stop_sequence,departure_time\nT1,S1,1,08:00:00\nT1,S2,2,08:10:00\n")
            add("calendar.txt", "service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date\nSV1,1,1,1,1,1,0,0,20260101,20261231\n")
        }
        val batches = mutableListOf<List<GtfsStopTime>>()
        val data = GtfsStaticParser().parse(tmp, setOf("R1"), null, onStopTimesBatch = { batch -> batches.add(batch) })
        assertTrue(data.stopTimes.isEmpty())
        assertEquals(1, batches.size)
        assertEquals(2, batches[0].size)
        assertEquals(1, data.routes.size)
        assertTrue(data.calendar.isNotEmpty())
        tmp.delete()
    }
}
