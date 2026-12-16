package com.ahmed.quran.data.audio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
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

    private val appContext: Context = context.applicationContext

    /**
     * A live connection to the playback service, made the first time something is
     * played. Connecting is what creates the media session, and the session is what
     * gives the recitation a media notification, the lock-screen controls and a
     * foreground service that keeps playing when the app is in the background. It is
     * made here rather than at startup so a screen that never plays anything never
     * touches the service.
     */
    private var mediaController: MediaController? = null

    /** Whether the app has already asked for the service to run in the foreground. */
    private var foregroundRequested = false

    /**
     * Creates the playback service and connects a controller to it.
     *
     * Two things here were silent before, and both matter for the fault where a locked screen
     * stops the recitation:
     *
     * 1. Nothing in the app ever started the service. A MediaController only *binds*, and a
     *    bound service is not a foreground one, so the app depended entirely on media3 promoting
     *    the service on its own. The service is now started explicitly, which makes its existence
     *    the app's doing rather than a side effect of the bind.
     * 2. The controller connection was wrapped in `runCatching` and its result thrown away, so a
     *    failed connection - the app playing with no session, no notification and no foreground
     *    service - left no trace anywhere. It is logged now, and the controller is kept and used
     *    for play, pause and seek, so the app's commands travel the same path as the
     *    notification's.
     */
    private fun ensurePlaybackService() {
        runCatching {
            ContextCompat.startService(
                appContext,
                Intent(appContext, QuranPlaybackService::class.java)
            )
        }.onFailure { Log.w(TAG, "could not start the playback service", it) }
        if (mediaController != null) return
        runCatching {
            val token = SessionToken(appContext, ComponentName(appContext, QuranPlaybackService::class.java))
            val future = MediaController.Builder(appContext, token).buildAsync()
            future.addListener(
                {
                    val controller = runCatching { future.get() }.getOrNull()
                    if (controller == null) {
                        Log.e(TAG, "the playback service connected no controller: no session, no notification, no foreground")
                    } else {
                        Log.i(TAG, "connected to the playback service")
                    }
                    mediaController = controller
                },
                ContextCompat.getMainExecutor(appContext)
            )
        }.onFailure { Log.e(TAG, "could not build a controller for the playback service", it) }
    }

    /**
     * Asks for the service to run in the foreground once playback actually starts.
     *
     * media3 does this itself on the first player event that shows it playing, but it catches a
     * refusal from the system (Android 12 and later refuse a foreground start from the
     * background) and hands it to the service's listener. Asking here as well means a device
     * where that promotion is refused still gets a second, explicit attempt, and a failure is
     * logged rather than invisible. It is only asked for once playback is playing, because a
     * foreground start that the service does not follow with startForeground within five seconds
     * is itself a crash.
     */
    private fun requestForegroundIfPlaying() {
        if (foregroundRequested) return
        if (!exoPlayer.playWhenReady || !exoPlayer.isPlaying) return
        foregroundRequested = true
        runCatching {
            ContextCompat.startForegroundService(
                appContext,
                Intent(appContext, QuranPlaybackService::class.java)
            )
        }.onFailure { Log.w(TAG, "the system refused a foreground start for the playback service", it) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        setHandleAudioBecomingNoisy(true)
        // Keeps the CPU awake while a local file plays, so the recitation carries on
        // with the screen off instead of stalling once the device dozes.
        setWakeMode(C.WAKE_MODE_LOCAL)
        // Take audio focus so an incoming call pauses the recitation and the app
        // does not talk over other audio.
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build(),
            true
        )
    }

    /** Surah currently loaded, and the hook that carries playback into the next one. */
    private var currentSurah: Int = 0

    /** The mushaf page of each queue item, so next and previous can move by page. */
    private var pageOfAyah: List<Int> = emptyList()

    /**
     * Called when a surah's audio runs out. Whatever it does, it must either start
     * the next surah that has bundled audio or leave playback stopped - never a
     * queue item that cannot play.
     */
    var onSurahFinished: (suspend (Int) -> Unit)? = null

    /** Surah-level skip, driven by the notification's next and previous buttons. */
    var onNextSurah: (suspend () -> Unit)? = null
    var onPreviousSurah: (suspend () -> Unit)? = null

    val surahInPlay: Int get() = currentSurah

    fun skipToNextSurah() {
        scope.launch { onNextSurah?.invoke() }
    }

    fun skipToPreviousSurah() {
        // Inside a surah, "previous" restarts it; at its very start it steps back.
        if (exoPlayer.currentPosition > RESTART_THRESHOLD_MS) {
            exoPlayer.seekTo(0L)
        } else {
            scope.launch { onPreviousSurah?.invoke() }
        }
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
                if (isPlaying) {
                    requestForegroundIfPlaying()
                    startTicker()
                } else {
                    stopTicker()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                publish()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                publish()
                if (playbackState == Player.STATE_ENDED) {
                    val finished = currentSurah
                    if (finished != 0) {
                        scope.launch { onSurahFinished?.invoke(finished) }
                    }
                }
            }
        })
    }

    /** Builds a playlist for the surah (one item per ayah, or one item per surah). */
    fun play(
        reciter: Reciter,
        surahNumber: Int,
        surahName: String,
        files: List<String>,
        startAyah: Int = 1,
        pageOfAyah: List<Int> = emptyList()
    ) {
        if (files.isEmpty()) return
        ensurePlaybackService()
        this.pageOfAyah = pageOfAyah
        this.reciter = reciter
        this.surahName = surahName
        this.currentSurah = surahNumber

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

    /** The controller when it is connected, so a command goes through the session. */
    private fun connectedController(): MediaController? =
        mediaController?.takeIf { it.isConnected }

    fun togglePlayPause() {
        val controller = connectedController()
        if (controller != null) {
            if (controller.isPlaying) controller.pause() else controller.play()
        } else {
            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
        }
        publish()
    }

    fun pause() {
        connectedController()?.pause() ?: exoPlayer.pause()
        publish()
    }

    fun seekTo(index: Int) {
        if (index in 0 until exoPlayer.mediaItemCount) {
            connectedController()?.seekToDefaultPosition(index) ?: exoPlayer.seekTo(index, 0L)
            publish()
        }
    }

    /** First queue index of the page the listener is on now. */
    private fun firstIndexOfCurrentPage(): Int {
        val current = exoPlayer.currentMediaItemIndex
        val page = pageOfAyah.getOrNull(current) ?: return current
        var i = current
        while (i > 0 && pageOfAyah[i - 1] == page) i--
        return i
    }

    /** The next queue item that belongs to a later page, or -1 when the queue is done. */
    private fun nextPageIndex(): Int {
        val current = exoPlayer.currentMediaItemIndex
        val page = pageOfAyah.getOrNull(current) ?: return -1
        for (i in current + 1 until pageOfAyah.size) {
            if (pageOfAyah[i] != page) return i
        }
        return -1
    }

    /** The first item of the page before this one, or -1 at the start of the queue. */
    private fun previousPageIndex(): Int {
        val start = firstIndexOfCurrentPage()
        if (start <= 0) return -1
        val previousPage = pageOfAyah[start - 1]
        return pageOfAyah.indexOf(previousPage)
    }

    /**
     * Page-level skip for the notification and the lock screen: a listener means the
     * next page of the mushaf, not the next ayah. Past the last page of the queue it
     * falls through to the next surah that is downloaded.
     */
    fun skipToNextPage() {
        val index = nextPageIndex()
        if (index >= 0) {
            exoPlayer.seekTo(index, 0L)
            publish()
        } else {
            scope.launch { onNextSurah?.invoke() }
        }
    }

    fun skipToPreviousPage() {
        if (exoPlayer.currentPosition > RESTART_THRESHOLD_MS) {
            exoPlayer.seekTo(0L)
            publish()
            return
        }
        val index = previousPageIndex()
        if (index >= 0) {
            exoPlayer.seekTo(index, 0L)
            publish()
        } else {
            scope.launch { onPreviousSurah?.invoke() }
        }
    }

    /** Whether there is anywhere for next to go: another page, or a downloaded surah. */
    fun hasNextPage(): Boolean = nextPageIndex() >= 0 || exoPlayer.hasNextMediaItem()

    fun hasPreviousPage(): Boolean =
        previousPageIndex() >= 0 || exoPlayer.currentMediaItemIndex > 0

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

    /** Ends the recitation cleanly: no queue item left behind, no notification. */
    fun stopAndClear() {
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        currentSurah = 0
        foregroundRequested = false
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

    private companion object {
        const val RESTART_THRESHOLD_MS = 3_000L
        const val TAG = "QuranPlayer"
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
