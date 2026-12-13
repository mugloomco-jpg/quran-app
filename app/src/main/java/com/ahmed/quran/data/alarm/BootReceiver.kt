package com.ahmed.quran.data.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ahmed.quran.QuranApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Alarms do not survive a reboot, so the next one is scheduled again here. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? QuranApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                app.serviceLocator.alarmScheduler.scheduleNext()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
