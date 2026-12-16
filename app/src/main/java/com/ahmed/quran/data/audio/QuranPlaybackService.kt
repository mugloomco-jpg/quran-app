package com.ahmed.quran.data.audio

import android.util.Log
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.ahmed.quran.QuranApp

/**
 * Hosts the media session, which is what gives the recitation a media
 * notification and keeps it playing in the background and on the lock screen.
 *
 * The notification's next and previous buttons move between surahs, not between
 * ayat: that is what a listener means by next. When there is no next surah the
 * command is removed rather than left as a button that does nothing.
 */
class QuranPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        // The one place the system says it refused to put this service in the foreground, which
        // Android 12 and later do when the app is in the background. Without this the refusal is
        // silent: the recitation keeps playing with no foreground service and stops when the
        // screen locks.
        setListener(object : MediaSessionService.Listener {
            override fun onForegroundServiceStartNotAllowedException() {
                Log.e(
                    "QuranPlaybackService",
                    "the system refused a foreground start: playback is running with no foreground service"
                )
            }
        })
        val quranPlayer = (application as QuranApp).serviceLocator.player
        val forwarding = object : ForwardingPlayer(quranPlayer.exoPlayer) {

            // Next and previous mean the next and previous page of the mushaf, which is
            // what a listener reading a page means. Past the last page they hand over to
            // the next downloaded surah, and the command disappears when there is none.
            override fun seekToNext() = quranPlayer.skipToNextPage()

            override fun seekToPrevious() = quranPlayer.skipToPreviousPage()

            override fun seekToNextMediaItem() = quranPlayer.skipToNextPage()

            override fun seekToPreviousMediaItem() = quranPlayer.skipToPreviousPage()

            override fun hasNextMediaItem(): Boolean = quranPlayer.hasNextPage()

            override fun hasPreviousMediaItem(): Boolean = quranPlayer.hasPreviousPage()

            override fun isCommandAvailable(command: Int): Boolean = when (command) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> quranPlayer.hasNextPage()
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> quranPlayer.hasPreviousPage()
                else -> super.isCommandAvailable(command)
            }
        }
        mediaSession = MediaSession.Builder(this, forwarding).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
