package com.ahmed.quran.data.audio

import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.ahmed.quran.QuranApp

/**
 * Hosts the media session, which is what gives the recitation a media
 * notification and keeps it playing in the background.
 */
class QuranPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = (application as QuranApp).serviceLocator.player.exoPlayer
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
