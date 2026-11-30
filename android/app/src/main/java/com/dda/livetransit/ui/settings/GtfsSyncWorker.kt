package com.dda.livetransit.ui.settings

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dda.livetransit.BuildConfig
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

    override suspend fun doWork(): Result {
        return try {
            val ovapiFile = File(applicationContext.filesDir, "gtfs/gtfs-nl.zip")
            val ovapiHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/ovapi-zeeland.gtfs.zip"
            var ovapi = staticRepo.syncSource("OVapi-NL", ovapiHosted, ovapiFile)
            if (ovapi.routes.isEmpty()) staticRepo.syncSource("OVapi-NL", BuildConfig.OVAPI_GTFS_STATIC_URL, ovapiFile)

            val delijnFile = File(applicationContext.filesDir, "gtfs/delijn-static.zip")
            val delijnHosted = "https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/delijn-wov-oov.gtfs.zip"
            var delijn = staticRepo.syncSource("DeLijn", delijnHosted, delijnFile)
            if (delijn.routes.isEmpty() && BuildConfig.DELIJN_STATIC_GTFS_URL.isNotBlank()) {
                staticRepo.syncSource("DeLijn", BuildConfig.DELIJN_STATIC_GTFS_URL, delijnFile)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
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
