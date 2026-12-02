package com.dda.livetransit.ui.stops

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class Departure(val line: String, val destination: String, val expectedTime: String?, val plannedTime: String?, val delaySeconds: Int?, val cancelled: Boolean, val stopCode: String)

@Singleton
class DeparturesRepository @Inject constructor(private val client: OkHttpClient) {
    suspend fun fetchOvapiDepartures(stopCode: String, backendBaseUrl: String): List<Departure> = withContext(Dispatchers.IO) {
        val clean = stopCode.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val base = backendBaseUrl.trim().trimEnd('/')
        if (base.isBlank()) return@withContext emptyList()
        val urls = listOf(
            "$base/api/v1/ovapi/tpc/$clean/departures",
            "$base/api/v1/ovapi/stopareacode/$clean/departures"
        )
        for (url in urls) {
            try {
                val req = Request.Builder().url(url).header("User-Agent", "DDA-Live-Transit/1.0").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string() ?: return@use
                    val root = JSONObject(body)
                    val key = root.keys().asSequence().firstOrNull() ?: return@use
                    val stopObj = root.optJSONObject(key) ?: return@use
                    val passes = stopObj.optJSONObject("Passes") ?: return@withContext emptyList()
                    val out = mutableListOf<Departure>()
                    val keys = passes.keys()
                    while (keys.hasNext()) {
                        val p = passes.optJSONObject(keys.next()) ?: continue
                        val expected = p.optString("ExpectedDepartureTime", null) ?: p.optString("ExpectedArrivalTime", null)
                        val planned = p.optString("TargetDepartureTime", null) ?: p.optString("TargetArrivalTime", null)
                        val delay = if (expected != null && planned != null) {
                            runCatching { (parseIso(expected) - parseIso(planned)) / 1000 }.getOrNull()?.toInt()
                        } else null
                        out += Departure(
                            line = p.optString("LinePublicNumber", p.optString("LinePlanningNumber", "?")),
                            destination = p.optString("DestinationName50", p.optString("DestinationName", "?")),
                            expectedTime = expected,
                            plannedTime = planned,
                            delaySeconds = delay,
                            cancelled = p.optString("TripStopStatus", "") == "CANCEL" || p.optBoolean("Cancel", false),
                            stopCode = clean
                        )
                    }
                    return@withContext out.sortedBy { it.expectedTime ?: it.plannedTime ?: "" }.take(30)
                }
            } catch (_: Exception) { }
        }
        emptyList()
    }

    private fun parseIso(s: String): Long = try {
        java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli()
    } catch (_: Exception) {
        try { java.time.LocalDateTime.parse(s).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() } catch (_: Exception) { 0L }
    }
}
