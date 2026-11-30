package com.dda.livetransit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dda.livetransit.ui.settings.GtfsSyncWorker

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        GtfsSyncWorker.schedule(context)
        // Alarm worker is WorkManager-persisted; reschedule happens if alarm is active via repository on next use.
    }
}
