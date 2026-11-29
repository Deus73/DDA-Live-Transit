package com.dda.livetransit.ui.alerts

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.repository.TransitRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class AlarmWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val transitRepository: TransitRepository,
    private val alarmRepository: AlarmRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val alarm = alarmRepository.settings.first()
        if (!alarm.enabled || alarm.vehicleId.isNullOrBlank()) return Result.success()
        val (vehicles, status) = transitRepository.fetchVehicles(BuildConfig.OVAPI_VEHICLE_POSITIONS_URL, "OVapi-NL")
        val hit = vehicles.firstOrNull { it.id == alarm.vehicleId } ?: vehicles.firstOrNull { alarm.line != null && it.lineNumber == alarm.line }
        if (hit != null) {
            NotificationHelper.notify(applicationContext, 9001, "Busalarm", "Lijn ${hit.lineNumber ?: "?"} gezien (${hit.operator})")
            alarmRepository.clear()
        }
        return if (status.ok || status.lastError?.contains("429") == true) Result.success() else Result.retry()
    }
}
