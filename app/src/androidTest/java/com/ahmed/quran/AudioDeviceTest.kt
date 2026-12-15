package com.ahmed.quran

import android.app.NotificationManager
import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.ahmed.quran.data.audio.QuranPlayer
import com.ahmed.quran.domain.model.Reciter
import com.ahmed.quran.domain.usecase.DownloadSurahUseCase
import com.ahmed.quran.domain.usecase.GetPlayableFilesUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileInputStream

/**
 * Runs the recitation on a real device or emulator, because a compile and a headless
 * render say nothing about whether audio keeps playing with the screen off, whether the
 * notification appears, or whether playback rolls into the next page.
 */
@RunWith(AndroidJUnit4::class)
class AudioDeviceTest {

    private lateinit var app: QuranApp
    private lateinit var player: QuranPlayer
    private lateinit var reciter: Reciter
    private lateinit var device: UiDevice

    private fun locator() = app.serviceLocator

    private fun log(message: String) {
        Log.i("AudioDeviceTest", message)
        val file = File(app.filesDir, "audio-test.txt")
        runCatching { file.appendText(message + "\n") }
    }

    /**
     * A control: a bare ExoPlayer on one local file, nothing of ours in the way. If this
     * does not advance either, the emulator has no working audio clock and no conclusion
     * about the app can be drawn from it.
     */
    private fun controlPlayback(file: File): String {
        val context: Context = app
        var player2: ExoPlayer? = null
        val before: Long
        val after: Long
        onMain {
            val p = ExoPlayer.Builder(context).build()
            p.setMediaItem(androidx.media3.common.MediaItem.fromUri(android.net.Uri.fromFile(file)))
            p.prepare()
            p.play()
            player2 = p
        }
        Thread.sleep(1_000)
        before = onMain { player2?.currentPosition ?: -1L }
        Thread.sleep(3_000)
        after = onMain { player2?.currentPosition ?: -1L }
        val playing = onMain { player2?.isPlaying == true }
        onMain { player2?.release() }
        return "CONTROL: $before -> $after playing=$playing"
    }

    /** ExoPlayer may only be touched on its application thread, which is the main one. */
    private fun <T> onMain(block: () -> T): T {
        var result: T? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync { result = block() }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        locator().seeder.seedIfNeeded()
        // Built on the main thread, which is the thread the player expects to be
        // created and touched on; building it here on the instrumentation thread is
        // what the first run tripped over.
        player = onMain { locator().player }
        reciter = locator().audioRepository.reciter("minshawi")
            ?: locator().audioRepository.defaultReciter()
        val download = DownloadSurahUseCase(locator().audioRepository)
        download(reciter, 1)
        download(reciter, 2)
        awaitDownload(1)
        awaitDownload(2)
    }

    /** The repository starts the download in the background, so wait for the files. */
    private fun awaitDownload(surah: Int) {
        val started = System.currentTimeMillis()
        var lastLogged = 0
        while (System.currentTimeMillis() - started < 300_000) {
            val files = filesOf(surah)
            if (files.isNotEmpty()) {
                log("DOWNLOAD surah $surah ready after ${(System.currentTimeMillis() - started) / 1000}s: ${files.size} files")
                return
            }
            val elapsed = ((System.currentTimeMillis() - started) / 1000).toInt()
            if (elapsed >= lastLogged + 15) {
                lastLogged = elapsed
                log("DOWNLOAD surah $surah still running at ${elapsed}s")
            }
            Thread.sleep(2_000)
        }
        throw AssertionError("surah $surah did not download within five minutes")
    }

    private fun shell(command: String) {
        val pfd: ParcelFileDescriptor =
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
        pfd.close()
    }

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return true
            Thread.sleep(200)
        }
        return condition()
    }

    private fun pagesOf(surah: Int): List<Int> = runBlocking {
        locator().quranRepository.ayahsOfSurah(surah).map { it.page }
    }

    private fun filesOf(surah: Int): List<String> = runBlocking {
        GetPlayableFilesUseCase(locator().audioRepository)(reciter, surah)
    }

    private fun isPlaying(): Boolean = onMain { player.exoPlayer.isPlaying }

    private fun position(): Long = onMain { player.exoPlayer.currentPosition }

    /**
     * Monotonic progress: the queue is one item per ayah, so the position inside an
     * item resets each time the recitation moves to the next ayah. Item index plus
     * position is the measure that keeps rising.
     */
    private fun progress(): Long = onMain {
        player.exoPlayer.currentMediaItemIndex.toLong() * 1_000_000L + player.exoPlayer.currentPosition
    }

    private fun index(): Int = onMain { player.exoPlayer.currentMediaItemIndex }

    private fun mediaId(): String? = onMain { player.exoPlayer.currentMediaItem?.mediaId }

    private fun duration(): Long = onMain { player.exoPlayer.duration }

    private fun seekTo(index: Int, positionMs: Long) = onMain {
        player.exoPlayer.seekTo(index, positionMs)
        player.exoPlayer.play()
    }

    private fun playbackState(): Int = onMain { player.exoPlayer.playbackState }

    private fun itemCount(): Int = onMain { player.exoPlayer.mediaItemCount }

    private fun play(reciter: Reciter, surah: Int, name: String, files: List<String>, pages: List<Int>) =
        onMain { player.play(reciter, surah, name, files, 1, pages) }

    @Test
    fun recitationRollsAcrossPagesAndSurahsAndSurvivesTheScreenGoingOff() {
        val files1 = filesOf(1)
        val files2 = filesOf(2)
        assertTrue("Al-Fatiha should be downloaded", files1.isNotEmpty())
        assertTrue("Al-Baqarah should be downloaded", files2.isNotEmpty())

        val pages1 = pagesOf(1)
        play(reciter, 1, "الفاتحة", files1, pages1)
        assertTrue("playback should start", waitUntil(20_000) { isPlaying() })

        // The media notification and its controls.
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(
            "a media notification should appear in the shade",
            waitUntil(15_000) {
                manager.activeNotifications.any {
                    it.packageName == app.packageName && (it.notification.actions?.size ?: 0) >= 2
                }
            }
        )
        val media = manager.activeNotifications.first { it.packageName == app.packageName }
        log("NOTIFICATION actions: " + media.notification.actions?.map { it.title?.toString() })

        // Control first: a bare player on the same file, to tell an emulator with no
        // audio clock apart from a fault in the app.
        val firstFile = java.io.File(android.net.Uri.parse(files1.first()).path!!)
        val control = controlPlayback(firstFile)
        log(control)
        val controlDelta = Regex("CONTROL: (\\d+) -> (\\d+)").find(control)?.let {
            it.groupValues[2].toLong() - it.groupValues[1].toLong()
        } ?: 0L
        assertTrue(
            "the emulator's own audio clock does not advance ($control), so nothing can be " +
                "concluded about the app from this device",
            controlDelta > 1_500
        )

        // Screen on first, so a stalled audio clock is told apart from a sleeping device.
        val onBefore = progress()
        Thread.sleep(8_000)
        val onAfter = progress()
        log(
            "SCREEN ON: progress $onBefore -> $onAfter, playing=${isPlaying()}, " +
                "state=${playbackState()}, buffered=${onMain { player.exoPlayer.bufferedPosition }}, " +
                "duration=${duration()}, volume=${onMain { player.exoPlayer.volume }}"
        )
        assertTrue("playback should advance with the screen on", onAfter > onBefore + 2_000)

        // Screen off, without doze: does the recitation keep moving?
        device.sleep()
        Thread.sleep(2_000)
        val offBefore = progress()
        Thread.sleep(10_000)
        val offAfter = progress()
        log("SCREEN OFF (no doze): progress $offBefore -> $offAfter, playing=${isPlaying()}")
        assertTrue(
            "playback should advance with the screen off",
            offAfter > offBefore + 3_000
        )

        // Then force the device into doze and measure again.
        shell("dumpsys deviceidle force-idle")
        Thread.sleep(2_000)
        val dozeBefore = progress()
        Thread.sleep(12_000)
        val dozeAfter = progress()
        val stillPlaying = isPlaying()
        shell("dumpsys deviceidle unforce")
        device.wakeUp()
        log("DOZE: progress $dozeBefore -> $dozeAfter, playing=$stillPlaying, delta=${dozeAfter - dozeBefore}")
        assertTrue(
            "playback should advance while the device is in doze",
            dozeAfter > dozeBefore + 3_000
        )

        // Page boundary: finish the last ayah of a page and land on the next page.
        val pages = pagesOf(2)
        play(reciter, 2, "البقرة", files2, pages)
        val boundary = pages.indexOfFirst { it != pages.first() }
        assertTrue("Al-Baqarah should span more than one page", boundary > 0)
        seekTo(boundary - 1, 0L)
        waitUntil(10_000) { duration() > 2_000 }
        seekTo(boundary - 1, (duration() - 1_500).coerceAtLeast(0))
        val crossed = waitUntil(25_000) { index() == boundary }
        log("PAGE BOUNDARY: index ${index()} page ${pages.getOrNull(index())} expected $boundary")
        assertTrue("playback should roll from one page into the next", crossed)
        assertEquals(pages[boundary], pages[boundary - 1] + 1)

        // Surah boundary: the end of Al-Fatiha rolls into Al-Baqarah.
        play(reciter, 1, "الفاتحة", files1, pages1)
        waitUntil(20_000) { isPlaying() }
        seekTo(files1.lastIndex, 0L)
        waitUntil(10_000) { duration() > 2_000 }
        seekTo(files1.lastIndex, (duration() - 1_500).coerceAtLeast(0))
        val rolled = waitUntil(30_000) { mediaId()?.startsWith("2:") == true }
        log("SURAH BOUNDARY: now ${mediaId()}")
        assertTrue("the end of Al-Fatiha should roll into Al-Baqarah", rolled)

        // Nothing else downloaded: the recitation stops cleanly instead of hanging.
        play(reciter, 2, "البقرة", files2, pages)
        seekTo(files2.lastIndex, 0L)
        waitUntil(10_000) { duration() > 2_000 }
        seekTo(files2.lastIndex, (duration() - 1_500).coerceAtLeast(0))
        val stopped = waitUntil(40_000) {
            playbackState() == Player.STATE_IDLE || itemCount() == 0
        }
        log("LAST SURAH: state ${playbackState()} items ${itemCount()} surah ${player.surahInPlay}")
        assertTrue("the player should stop cleanly when nothing follows", stopped)
        assertFalse("nothing should be left playing", isPlaying())
    }
}
