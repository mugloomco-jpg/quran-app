package com.ahmed.quran.data.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ahmed.quran.QuranApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AdhanReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "الصلاة"
        AdhanNotifier.show(context, label)

        val pendingResult = goAsync()
        val app = context.applicationContext as? QuranApp ?: run {
            pendingResult.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                app.serviceLocator.alarmScheduler.scheduleNext()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_PRAYER = "extra_prayer"
        const val EXTRA_LABEL = "extra_label"
    }
}
