package com.ahmed.quran

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The one claim a unit test cannot make: that two fingers on the page zoom it on a real
 * device. UiObject.pinchOut injects a genuine two-pointer gesture; the proof is the app's
 * own zoom percentage appearing in its controls, which it only draws once the zoom is past
 * 1.01 or a pinch has been seen.
 */
@RunWith(AndroidJUnit4::class)
class ZoomDeviceTest {

    private lateinit var device: UiDevice
    private val out = File(
        InstrumentationRegistry.getInstrumentation().targetContext.filesDir,
        "zoom-test.txt"
    )

    @Before
    fun setUp() {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        // Started the way the shot script starts it: a cold start of the activity, then
        // time for the home screen to settle before anything is tapped.
        device.executeShellCommand("am force-stop com.ahmed.quran")
        Thread.sleep(1500)
        device.executeShellCommand("am start -n com.ahmed.quran/.MainActivity")
        device.waitForIdle()
        Thread.sleep(9000)
        log("started")
    }

    private fun log(line: String) {
        out.appendText(line + "\n")
    }

    @Test
    fun aTwoFingerPinchZoomsThePage() {
        // into the reader
        var mushaf = device.wait(Until.findObject(By.text("المصحف")), 30_000)
        if (mushaf == null) {
            log("reader entry not found; screen dumped")
            mushaf = device.wait(Until.findObject(By.textContains("المصحف")), 10_000)
        }
        assertTrue("the reader entry point was not on screen", mushaf != null)
        mushaf!!.click()
        device.waitForIdle()
        Thread.sleep(4000)
        log("in the reader: ${device.findObjects(By.textContains("صفحة")).size} page titles")

        // a pinch on the page itself: the surah name in the header band is inside it
        val target = device.findObject(By.textContains("سُورَة"))
            ?: device.findObject(By.textContains("الجزء"))
            ?: device.findObject(By.pkg("com.ahmed.quran"))
        assertTrue("nothing inside the page to pinch on", target != null)
        log("pinching on ${target!!.visibleBounds}")
        val before = device.takeScreenshot(File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "zoom-before.png"))
        target.pinchOpen(1.0f, 300)
        device.waitForIdle()
        Thread.sleep(2500)
        val after = device.takeScreenshot(File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "zoom-after.png"))

        val zoomText = device.wait(Until.findObject(By.textContains("%")), 5_000)
        log("zoom text after the pinch: ${zoomText?.text}")
        log("screenshots: $before $after")
        assertTrue(
            "no zoom percentage on screen after a two-finger pinch",
            zoomText != null
        )
    }
}
