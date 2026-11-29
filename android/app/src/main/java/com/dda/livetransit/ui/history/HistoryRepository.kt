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

    suspend fun append(points: List<HistoryPoint>) = withContext(Dispatchers.IO) {
        if (points.isEmpty()) return@withContext
        file.appendText(points.joinToString("\n") { p ->
            JSONObject().put("ts", p.ts).put("id", p.vehicleId).put("line", p.line ?: "").put("lat", p.lat).put("lon", p.lon).put("src", p.source).toString()
        } + "\n")
        trimToMaxLines(5000)
    }

    suspend fun recent(limit: Int = 200): List<HistoryPoint> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        file.readLines().takeLast(limit).mapNotNull { line ->
            try { val o = JSONObject(line); HistoryPoint(o.optLong("ts"), o.optString("id"), o.optString("line"), o.optDouble("lat"), o.optDouble("lon"), o.optString("src")) } catch (_: Exception) { null }
        }.reversed()
    }

    private fun trimToMaxLines(max: Int) {
        if (!file.exists()) return
        val lines = file.readLines()
        if (lines.size > max) file.writeText(lines.takeLast(max).joinToString("\n") + "\n")
    }
}
