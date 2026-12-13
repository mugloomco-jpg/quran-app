package com.ahmed.quran.data.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.ahmed.quran.domain.repository.PrayerRepository

/**
 * Schedules one exact alarm for the next prayer. Each fired alarm schedules
 * the following one, so the chain keeps itself alive without a periodic job.
 */
class PrayerAlarmScheduler(
    private val context: Context,
    private val prayerRepository: PrayerRepository
) {

    suspend fun scheduleNext() {
        val next = prayerRepository.nextPrayer() ?: return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AdhanReceiver::class.java).apply {
            putExtra(AdhanReceiver.EXTRA_PRAYER, next.prayer.name)
            putExtra(AdhanReceiver.EXTRA_LABEL, next.prayer.labelArabic)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAtMillis = next.at.toInstant().toEpochMilli()
        if (triggerAtMillis <= System.currentTimeMillis()) return

        try {
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()
            if (exactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (error: SecurityException) {
            Log.w(TAG, "Exact alarm not permitted, falling back to inexact", error)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun cancel() {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AdhanReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    companion object {
        private const val TAG = "PrayerAlarmScheduler"
        private const val REQUEST_CODE = 7101
    }
}
