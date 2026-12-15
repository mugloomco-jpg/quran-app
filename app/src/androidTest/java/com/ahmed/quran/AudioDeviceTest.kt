package com.ahmed.quran

import android.app.NotificationManager
import android.content.Context
import android.os.ParcelFileDescriptor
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

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        locator().seeder.seedIfNeeded()
        player = locator().player
        reciter = locator().audioRepository.reciter("minshawi")
            ?: locator().audioRepository.defaultReciter()
        val download = DownloadSurahUseCase(locator().audioRepository)
        download(reciter, 1)
        download(reciter, 2)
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

    @Test
    fun recitationRollsAcrossPagesAndSurahsAndSurvivesTheScreenGoingOff() {
        val files1 = filesOf(1)
        val files2 = filesOf(2)
        assertTrue("Al-Fatiha should be downloaded", files1.isNotEmpty())
        assertTrue("Al-Baqarah should be downloaded", files2.isNotEmpty())

        val pages1 = pagesOf(1)
        player.play(reciter, 1, "الفاتحة", files1, 1, pages1)
        assertTrue("playback should start", waitUntil(20_000) { player.exoPlayer.isPlaying })

        // The media notification and its controls.
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(
            "a media notification should appear in the shade",
            waitUntil(15_000) {
                manager.activeNotifications.any { it.packageName == app.packageName && it.notification.actions?.size ?: 0 >= 2 }
            }
        )
        val media = manager.activeNotifications.first { it.packageName == app.packageName }
        val actions = media.notification.actions?.map { it.title?.toString() ?: "" }.orEmpty()
        println("NOTIFICATION actions: $actions")

        // Screen off, then doze, then check the recitation is still moving.
        device.sleep()
        shell("dumpsys deviceidle force-idle")
        val before = player.exoPlayer.currentPosition
        Thread.sleep(10_000)
        val after = player.exoPlayer.currentPosition
        shell("dumpsys deviceidle unforce")
        device.wakeUp()
        println("SCREEN OFF: position $before -> $after")
        assertTrue("playback should advance with the screen off", after > before + 3_000)

        // Page boundary: finish the last ayah of a page and land on the next page.
        player.play(reciter, 2, "البقرة", files2, 1, pages2())
        val pages = pages2()
        val boundary = pages.indexOfFirst { it != pages.first() }
        assertTrue("Al-Baqarah should span more than one page", boundary > 0)
        val exo = player.exoPlayer
        exo.seekTo(boundary - 1, 0L)
        waitUntil(10_000) { exo.duration > 2_000 }
        exo.seekTo(boundary - 1, (exo.duration - 1_500).coerceAtLeast(0))
        exo.play()
        val crossed = waitUntil(25_000) { exo.currentMediaItemIndex == boundary }
        println("PAGE BOUNDARY: index ${exo.currentMediaItemIndex} page ${pages.getOrNull(exo.currentMediaItemIndex)} expected $boundary")
        assertTrue("playback should roll from one page into the next", crossed)
        assertEquals(pages[boundary], pages[boundary - 1] + 1)

        // Surah boundary: the end of Al-Fatiha rolls into Al-Baqarah.
        player.play(reciter, 1, "الفاتحة", files1, 1, pages1)
        waitUntil(20_000) { player.exoPlayer.isPlaying }
        val exo1 = player.exoPlayer
        exo1.seekTo(files1.lastIndex, 0L)
        waitUntil(10_000) { exo1.duration > 2_000 }
        exo1.seekTo(files1.lastIndex, (exo1.duration - 1_500).coerceAtLeast(0))
        exo1.play()
        val rolled = waitUntil(30_000) {
            player.exoPlayer.currentMediaItem?.mediaId?.startsWith("2:") == true
        }
        println("SURAH BOUNDARY: now ${player.exoPlayer.currentMediaItem?.mediaId}")
        assertTrue("the end of Al-Fatiha should roll into Al-Baqarah", rolled)

        // Nothing else downloaded: the recitation stops cleanly instead of hanging.
        player.play(reciter, 2, "البقرة", files2, 1, pages2())
        val exo2 = player.exoPlayer
        exo2.seekTo(files2.lastIndex, 0L)
        waitUntil(10_000) { exo2.duration > 2_000 }
        exo2.seekTo(files2.lastIndex, (exo2.duration - 1_500).coerceAtLeast(0))
        exo2.play()
        val stopped = waitUntil(40_000) {
            player.exoPlayer.playbackState == Player.STATE_IDLE ||
                player.exoPlayer.mediaItemCount == 0
        }
        println("LAST SURAH: state ${player.exoPlayer.playbackState} items ${player.exoPlayer.mediaItemCount} surah ${player.surahInPlay}")
        assertTrue("the player should stop cleanly when nothing follows", stopped)
        assertFalse("nothing should be left playing", player.exoPlayer.isPlaying)
    }

    private fun pages2(): List<Int> = pagesOf(2)
}
