package com.dda.livetransit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.dda.livetransit.ui.alerts.AlarmWorker
import com.dda.livetransit.ui.settings.GtfsSyncWorker
import java.util.concurrent.TimeUnit

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        GtfsSyncWorker.schedule(context)
        val alarmReq = PeriodicWorkRequestBuilder<AlarmWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("dda-bus-alarm", ExistingPeriodicWorkPolicy.KEEP, alarmReq)
    }
}
