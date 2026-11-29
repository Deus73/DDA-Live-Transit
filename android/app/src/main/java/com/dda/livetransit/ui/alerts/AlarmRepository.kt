package com.dda.livetransit.ui.alerts

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private val Context.alarmDataStore by preferencesDataStore("dda_alarms")

data class AlarmSettings(val enabled: Boolean = false, val vehicleId: String? = null, val line: String? = null)

@Singleton
class AlarmRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val enabledKey = booleanPreferencesKey("enabled")
    private val vehicleKey = stringPreferencesKey("vehicle_id")
    private val lineKey = stringPreferencesKey("line")

    val settings: Flow<AlarmSettings> = context.alarmDataStore.data.map { p ->
        AlarmSettings(
            enabled = p[enabledKey] ?: false,
            vehicleId = p[vehicleKey],
            line = p[lineKey]
        )
    }

    suspend fun setAlarm(vehicleId: String?, line: String?) {
        context.alarmDataStore.edit {
            it[enabledKey] = vehicleId != null
            if (vehicleId != null) it[vehicleKey] = vehicleId else it.remove(vehicleKey)
            if (line != null) it[lineKey] = line else it.remove(lineKey)
        }
        if (vehicleId != null) scheduleWorker() else cancelWorker()
    }

    suspend fun clear() {
        context.alarmDataStore.edit { it.clear() }
        cancelWorker()
    }

    private fun scheduleWorker() {
        val req = PeriodicWorkRequestBuilder<AlarmWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("dda-bus-alarm", ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    private fun cancelWorker() {
        WorkManager.getInstance(context).cancelUniqueWork("dda-bus-alarm")
    }
}
