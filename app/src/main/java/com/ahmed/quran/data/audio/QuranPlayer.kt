package com.ahmed.quran.data.audio

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.ahmed.quran.domain.model.AudioGranularity
import com.ahmed.quran.domain.model.PlaybackSnapshot
import com.ahmed.quran.domain.model.Reciter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * One ExoPlayer instance shared by the UI and the media session service.
 * The instance lives for the whole process, which is what keeps a recitation
 * playing while the user moves around the app.
 */
class QuranPlayer(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        setHandleAudioBecomingNoisy(true)
    }

    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state.asStateFlow()

    private var ticker: Job? = null
    private var reciter: Reciter? = null
    private var surahName: String = ""

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                publish()
                if (isPlaying) startTicker() else stopTicker()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                publish()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                publish()
            }
        })
    }

    /** Builds a playlist for the surah (one item per ayah, or one item per surah). */
    fun play(
        reciter: Reciter,
        surahNumber: Int,
        surahName: String,
        files: List<String>,
        startAyah: Int = 1
    ) {
        if (files.isEmpty()) return
        this.reciter = reciter
        this.surahName = surahName

        val items = files.mapIndexed { index, uri ->
            val ayahNumber = index + 1
            val title = if (reciter.granularity == AudioGranularity.PER_AYAH) {
                "$surahName · آية $ayahNumber"
            } else {
                surahName
            }
            MediaItem.Builder()
                .setUri(uri)
                .setMediaId("$surahNumber:$ayahNumber")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setArtist(reciter.nameArabic)
                        .setAlbumTitle("القرآن الكريم")
                        .build()
                )
                .build()
        }

        val startIndex = (startAyah - 1).coerceIn(0, items.lastIndex)
        exoPlayer.setMediaItems(items, startIndex, 0L)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        publish()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
        publish()
    }

    fun pause() {
        exoPlayer.pause()
        publish()
    }

    fun seekTo(index: Int) {
        if (index in 0 until exoPlayer.mediaItemCount) {
            exoPlayer.seekTo(index, 0L)
            publish()
        }
    }

    /** Repeats the current ayah (or the single surah item). */
    fun setRepeatAyah(enabled: Boolean) {
        exoPlayer.repeatMode = if (enabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        publish()
    }

    /** Repeats the whole surah from the first ayah. */
    fun setRepeatSurah(enabled: Boolean) {
        exoPlayer.repeatMode = if (enabled) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        publish()
    }

    fun stop() {
        exoPlayer.stop()
        publish()
    }

    fun release() {
        stopTicker()
        exoPlayer.release()
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (true) {
                publish()
                delay(500L)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
        publish()
    }

    private fun publish() {
        val currentReciter = reciter
        val itemIndex = exoPlayer.currentMediaItemIndex
        val ayah = if (currentReciter?.granularity == AudioGranularity.PER_AYAH) itemIndex + 1 else null
        _state.value = PlaybackSnapshot(
            reciterId = currentReciter?.id,
            surahNumber = exoPlayer.currentMediaItem?.mediaId
                ?.substringBefore(':')?.toIntOrNull(),
            ayahNumber = ayah,
            surahName = surahName,
            isPlaying = exoPlayer.isPlaying,
            positionMs = if (exoPlayer.currentPosition > 0) exoPlayer.currentPosition else 0L,
            durationMs = if (exoPlayer.duration > 0) exoPlayer.duration else 0L,
            repeatAyah = exoPlayer.repeatMode == Player.REPEAT_MODE_ONE
        )
    }
}
