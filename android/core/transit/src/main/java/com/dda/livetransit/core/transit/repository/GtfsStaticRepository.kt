package com.dda.livetransit.core.transit.repository

import com.dda.livetransit.core.transit.gtfs.GtfsStaticData
import com.dda.livetransit.core.transit.gtfs.GtfsStaticParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File

class GtfsStaticRepository(
    private val client: OkHttpClient,
    private val parser: GtfsStaticParser = GtfsStaticParser(),
) {
    suspend fun downloadIfNeeded(url: String, cacheFile: File): File? = withContext(Dispatchers.IO) {
        try {
            if (cacheFile.exists() && cacheFile.length() > 0) return@withContext cacheFile
            cacheFile.parentFile?.mkdirs()
            val req = Request.Builder().url(url).header("User-Agent", "DDA-Live-Transit/1.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Timber.w("GTFS static download failed: ${resp.code}")
                    return@withContext null
                }
                val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
                resp.body?.byteStream()?.use { input -> tmp.outputStream().use { out -> input.copyTo(out) } }
                if (tmp.exists()) tmp.renameTo(cacheFile)
            }
            if (cacheFile.exists()) cacheFile else null
        } catch (e: Exception) {
            Timber.e(e, "GTFS static download error")
            null
        }
    }

    suspend fun loadLine42Subset(zipFile: File): GtfsStaticData = withContext(Dispatchers.IO) {
        try {
            val routes = parser.parse(zipFile).routes
            val line42RouteIds = routes.filter { r ->
                val sn = r.shortName?.trim()
                sn == "42" || sn == "N42"
            }.map { it.routeId }.toSet()
            if (line42RouteIds.isEmpty()) {
                Timber.w("No line 42 routes found in GTFS static")
                return@withContext GtfsStaticData(routes = routes.filter { it.shortName == "42" })
            }
            parser.parse(zipFile, line42RouteIds)
        } catch (e: Exception) {
            Timber.e(e, "GTFS static parse error")
            GtfsStaticData()
        }
    }
}
