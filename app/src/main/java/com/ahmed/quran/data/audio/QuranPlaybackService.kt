package com.ahmed.quran.data.audio

import androidx.media3.common.ForwardingPlayer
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

    override fun onCreate() {
        super.onCreate()
        val quranPlayer = (application as QuranApp).serviceLocator.player
        val forwarding = object : ForwardingPlayer(quranPlayer.exoPlayer) {

            private fun hasNextSurah(): Boolean =
                AudioCatalog.BUNDLED_SURAHS.any { it > quranPlayer.surahInPlay }

            override fun seekToNext() = quranPlayer.skipToNextSurah()

            override fun seekToPrevious() = quranPlayer.skipToPreviousSurah()

            override fun seekToNextMediaItem() = quranPlayer.skipToNextSurah()

            override fun seekToPreviousMediaItem() = quranPlayer.skipToPreviousSurah()

            override fun hasNextMediaItem(): Boolean = hasNextSurah()

            override fun isCommandAvailable(command: Int): Boolean = when (command) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> hasNextSurah()
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                else -> super.isCommandAvailable(command)
            }

            override fun getAvailableCommands(): Player.Commands {
                val builder = Player.Commands.Builder().addAll(super.getAvailableCommands())
                if (!hasNextSurah()) {
                    builder.remove(Player.COMMAND_SEEK_TO_NEXT)
                    builder.remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                }
                return builder.build()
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
