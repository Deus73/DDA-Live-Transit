package com.dda.livetransit.ui.alerts

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.repository.TransitRepository
import com.dda.livetransit.ui.settings.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class AlarmWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val transitRepository: TransitRepository,
    private val alarmRepository: AlarmRepository,
    private val settingsRepository: SettingsRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val alarm = alarmRepository.settings.first()
        if (!alarm.enabled || alarm.vehicleId.isNullOrBlank()) return Result.success()
        val settings = settingsRepository.settings.first()
        val backend = settings.backendBaseUrl.trim().trimEnd('/').ifBlank { BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') }
        val backendResult = if (backend.isNotBlank()) runCatching { transitRepository.fetchVehiclesFromBackend(backend) }.getOrNull() else null
        val (vehicles, ok) = if (backendResult != null && (backendResult.first.isNotEmpty() || backendResult.second.any { it.ok })) {
            backendResult.first to true
        } else {
            val ovapi = transitRepository.fetchVehicles(BuildConfig.OVAPI_VEHICLE_POSITIONS_URL, "OVapi-NL")
            val delijn = if (backend.isNotBlank()) transitRepository.fetchVehicles("$backend/api/v1/feeds/delijn/vehicle-positions", "DeLijn") else null
            val all = ovapi.first + (delijn?.first ?: emptyList())
            all to (ovapi.second.ok || delijn?.second?.ok == true)
        }
        val hit = vehicles.firstOrNull { it.id == alarm.vehicleId } ?: vehicles.firstOrNull { alarm.line != null && it.lineNumber == alarm.line }
        if (hit != null) {
            NotificationHelper.notify(applicationContext, 9001, "Busalarm", "Lijn ${hit.lineNumber ?: "?"} gezien (${hit.operator})")
            alarmRepository.clear()
        }
        return if (ok) Result.success() else Result.retry()
    }
}
