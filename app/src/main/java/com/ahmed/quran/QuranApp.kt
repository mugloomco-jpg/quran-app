package com.ahmed.quran

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.ahmed.quran.data.alarm.AdhanNotifier
import com.ahmed.quran.data.audio.QuranPlaybackService
import com.ahmed.quran.di.ServiceLocator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class QuranApp : Application() {

    lateinit var serviceLocator: ServiceLocator
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * A live connection to the playback service. Connecting is what creates the media
     * session, and the session is what gives the recitation a media notification, the
     * lock-screen controls, and a foreground service that survives the app going to
     * the background. Kept for the life of the process on purpose.
     */
    private var mediaController: MediaController? = null

    override fun onCreate() {
        super.onCreate()
        serviceLocator = ServiceLocator(this)
        AdhanNotifier.ensureChannel(this)
        connectPlaybackService()

        appScope.launch {
            serviceLocator.seeder.seedIfNeeded()
            serviceLocator.alarmScheduler.scheduleNext()
        }
    }

    private fun connectPlaybackService() {
        val token = SessionToken(this, ComponentName(this, QuranPlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        future.addListener(
            { mediaController = runCatching { future.get() }.getOrNull() },
            ContextCompat.getMainExecutor(this)
        )
    }
}
