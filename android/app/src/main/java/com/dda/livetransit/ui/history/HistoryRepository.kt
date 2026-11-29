package com.dda.livetransit.ui.history

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class HistoryPoint(val ts: Long, val vehicleId: String, val line: String?, val lat: Double, val lon: Double, val source: String)

@Singleton
class HistoryRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val file: File get() = File(context.filesDir, "history/positions.jsonl").also { it.parentFile?.mkdirs() }

    suspend fun append(points: List<HistoryPoint>, retentionHours: Int = 6) = withContext(Dispatchers.IO) {
        if (points.isEmpty()) return@withContext
        file.appendText(points.joinToString("\n") { p ->
            JSONObject().put("ts", p.ts).put("id", p.vehicleId).put("line", p.line ?: "").put("lat", p.lat).put("lon", p.lon).put("src", p.source).toString()
        } + "\n")
        trim(retentionHours)
    }

    suspend fun recent(limit: Int = 200, retentionHours: Int = 24): List<HistoryPoint> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        val cutoff = System.currentTimeMillis() / 1000 - (retentionHours.coerceIn(1, 24) * 3600L)
        file.readLines().takeLast(8000).mapNotNull { line ->
            try { val o = JSONObject(line); HistoryPoint(o.optLong("ts"), o.optString("id"), o.optString("line"), o.optDouble("lat"), o.optDouble("lon"), o.optString("src")) } catch (_: Exception) { null }
        }.filter { it.ts >= cutoff }.takeLast(limit).reversed()
    }

    private fun trim(retentionHours: Int) {
        if (!file.exists()) return
        val cutoff = System.currentTimeMillis() / 1000 - (retentionHours.coerceIn(1, 24) * 3600L)
        val lines = file.readLines()
        val kept = lines.filter { line ->
            try { JSONObject(line).optLong("ts") >= cutoff } catch (_: Exception) { false }
        }.takeLast(8000)
        if (kept.size != lines.size) file.writeText(kept.joinToString("\n") + if (kept.isEmpty()) "" else "\n")
    }
}
