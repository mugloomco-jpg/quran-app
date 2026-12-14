package com.ahmed.quran

import android.app.Application
import com.ahmed.quran.data.alarm.AdhanNotifier
import com.ahmed.quran.di.ServiceLocator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class QuranApp : Application() {

    lateinit var serviceLocator: ServiceLocator
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        serviceLocator = ServiceLocator(this)
        AdhanNotifier.ensureChannel(this)

        appScope.launch {
            serviceLocator.seeder.seedIfNeeded()
            serviceLocator.alarmScheduler.scheduleNext()
        }
    }
}
