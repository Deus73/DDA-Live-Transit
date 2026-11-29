package com.dda.livetransit.core.transit.repository

import com.dda.livetransit.core.transit.gtfs.GtfsStaticParser
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempFile

class GtfsStaticRepositoryRegionTest {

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
    fun loadRegionSubsetKeepsDeLijnWestAndEastFlanders() = runTest {
        val f = zip(mapOf(
            "routes.txt" to "route_id,route_short_name,route_type\nR1,1,3\nR2,2,0\n",
            "trips.txt" to "route_id,trip_id,shape_id\nR1,T1,S1\nR2,T2,S2\n",
            "stops.txt" to "stop_id,stop_name,stop_lat,stop_lon\nSG1,Gent,51.054,3.72\nSA1,Antwerpen,51.22,4.40\n",
            "stop_times.txt" to "trip_id,stop_id,stop_sequence\nT1,SG1,1\nT2,SA1,1\n",
            "shapes.txt" to "shape_id,shape_pt_lat,shape_pt_lon,shape_pt_sequence\nS1,51.05,3.72,1\nS1,51.06,3.73,2\nS2,51.22,4.40,1\nS2,51.23,4.41,2\n",
            "calendar.txt" to "service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date\nSVC,1,1,1,1,1,0,0,20260101,20261231\n",
        ))
        val repo = GtfsStaticRepository(OkHttpClient(), dao = null, parser = GtfsStaticParser())
        val data = repo.loadRegionSubset("DeLijn", f)
        assertEquals(1, data.routes.size)
        assertEquals("1", data.routes[0].shortName)
        assertEquals(1, data.stops.size)
        assertEquals("SG1", data.stops[0].stopId)
    }

    @Test
    fun loadRegionSubsetKeepsZeelandStopsAndRoutes() = runTest {
        val f = zip(mapOf(
            "routes.txt" to "route_id,route_short_name,route_type\nR1,20,3\nR2,999,3\n",
            "trips.txt" to "route_id,trip_id,shape_id\nR1,T1,S1\nR2,T2,S2\n",
            "stops.txt" to "stop_id,stop_name,stop_lat,stop_lon\nSZ1,Goes,51.504,3.889\nSA1,Amsterdam,52.37,4.89\n",
            "stop_times.txt" to "trip_id,stop_id,stop_sequence\nT1,SZ1,1\nT2,SA1,1\n",
            "shapes.txt" to "shape_id,shape_pt_lat,shape_pt_lon,shape_pt_sequence\nS1,51.50,3.88,1\nS1,51.51,3.89,2\nS2,52.37,4.89,1\nS2,52.38,4.90,2\n",
            "calendar.txt" to "service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date\nSVC,1,1,1,1,1,0,0,20260101,20261231\n",
        ))
        val repo = GtfsStaticRepository(OkHttpClient(), dao = null, parser = GtfsStaticParser())
        val data = repo.loadRegionSubset("OVapi-NL", f)
        assertEquals(1, data.routes.size)
        assertEquals("20", data.routes[0].shortName)
        assertEquals(1, data.stops.size)
        assertEquals("SZ1", data.stops[0].stopId)
        assertTrue(data.trips.any { it.tripId == "T1" })
        assertTrue(data.shapes.all { it.shapeId == "S1" })
    }
}
