package com.dda.livetransit.ui.settings

import android.content.Context
import android.os.Environment
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dda.livetransit.core.transit.repository.GtfsStaticRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.util.concurrent.TimeUnit

@HiltWorker
class GtfsSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val staticRepo: GtfsStaticRepository,
) : CoroutineWorker(appContext, params) {

    private fun resolveGtfsDir(): File {
        val candidates = listOf(
            File(Environment.getExternalStorageDirectory(), "DDA-Live-Transit/gtfs"),
            applicationContext.getExternalFilesDir("gtfs"),
            File(applicationContext.filesDir, "gtfs"),
        ).filterNotNull()
        for (dir in candidates) {
            try {
                if (dir.exists() || dir.mkdirs()) {
                    val probe = File(dir, ".probe")
                    if (probe.createNewFile() || probe.exists()) { probe.delete(); return dir }
                }
            } catch (_: Exception) {}
        }
        return File(applicationContext.filesDir, "gtfs").apply { mkdirs() }
    }

    override suspend fun doWork(): Result {
        var anySuccess = false
        val gtfsDir = resolveGtfsDir()
        try {
            val ovapiFile = File(gtfsDir, "gtfs-nl.zip")
            val ovapiHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/ovapi-zeeland.gtfs.zip"
            val ovapi = staticRepo.syncSource("OVapi-NL", ovapiHosted, ovapiFile)
            if (ovapi.routes.isNotEmpty()) anySuccess = true
        } catch (_: Exception) { }
        try {
            val delijnFile = File(gtfsDir, "delijn-static.zip")
            val delijnHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/delijn-wov-oov.gtfs.zip"
            val delijn = staticRepo.syncSource("DeLijn", delijnHosted, delijnFile)
            if (delijn.routes.isNotEmpty()) anySuccess = true
        } catch (_: Exception) { }
        try {
            val nmbsFile = File(gtfsDir, "nmbs-static.zip")
            val nmbsHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/nmbs-sncb.gtfs.zip"
            val nmbs = staticRepo.syncSource("NMBS-SNCB", nmbsHosted, nmbsFile)
            if (nmbs.routes.isNotEmpty()) anySuccess = true
        } catch (_: Exception) { }
        return if (anySuccess) Result.success() else Result.retry()
    }

    companion object {
        private const val UNIQUE_NAME = "gtfs-static-sync"
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<GtfsSyncWorker>(24, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
