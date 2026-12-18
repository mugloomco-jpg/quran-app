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
        Thread.sleep(1500)
        device.executeShellCommand("am start -n com.ahmed.quran/.MainActivity")
        device.waitForIdle()
        Thread.sleep(9000)
        log("started")
    }

    private fun log(line: String) {
        android.util.Log.i("ZoomDeviceTest", line)
        out.appendText(line + "\n")
    }

    @Test
    fun aTwoFingerPinchZoomsThePage() {
        // into the reader
        var found = device.wait(Until.findObject(By.textContains("مصحف")), 30_000)
        if (found == null) {
            log("reader entry not found; trying the full label")
            found = device.wait(Until.findObject(By.textContains("المصحف")), 10_000)
        }
        assertTrue("the reader entry point was not on screen", found != null)
        val mushaf = found!!
        val b = mushaf.visibleBounds
        log("reader entry at $b")
        device.click(b.centerX(), b.centerY())
        device.waitForIdle()
        Thread.sleep(3_000)
        // The reader is open when the home screen's own label is gone: the page and its
        // number are drawn on a canvas, and the reader's bar hides itself while reading, so
        // neither is a reliable text marker. This asserts only that we left the home screen,
        // and the proof of the gesture is the app's own zoom log and the two screenshots.
        val stillHome = device.wait(Until.findObject(By.textContains("مصحف")), 2_000)
        log("home label after the tap: " + (stillHome?.text ?: "gone"))
        assertTrue("the reader did not open: the home screen is still up", stillHome == null)
        device.executeShellCommand("logcat -c")

        // A pinch on the page itself. The page is drawn on a canvas, so its text is not in
        // the accessibility tree and there is no node to pinch on: the gesture is injected
        // as one MotionEvent stream with two pointers, which is what a finger pair is.
        val before = device.takeScreenshot(File(
            InstrumentationRegistry.getInstrumentation().targetContext.filesDir,
            "zoom-before.png"
        ))
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        val t0 = android.os.SystemClock.uptimeMillis()
        fun ev(action: Int, p0: android.graphics.PointF, p1: android.graphics.PointF, index: Int): Boolean {
            val props = arrayOf(
                android.view.MotionEvent.PointerProperties().apply { id = 0; toolType = android.view.MotionEvent.TOOL_TYPE_FINGER },
                android.view.MotionEvent.PointerProperties().apply { id = 1; toolType = android.view.MotionEvent.TOOL_TYPE_FINGER }
            )
            val coords = arrayOf(
                android.view.MotionEvent.PointerCoords().apply { x = p0.x; y = p0.y; pressure = 1f; size = 1f },
                android.view.MotionEvent.PointerCoords().apply { x = p1.x; y = p1.y; pressure = 1f; size = 1f }
            )
            val pointerCount = if (action == android.view.MotionEvent.ACTION_DOWN ||
                action == android.view.MotionEvent.ACTION_UP) 1 else 2
            val m = android.view.MotionEvent.obtain(
                t0, android.os.SystemClock.uptimeMillis(), action, pointerCount,
                props, coords, 0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0
            )
            if (action == android.view.MotionEvent.ACTION_POINTER_DOWN ||
                action == android.view.MotionEvent.ACTION_POINTER_UP) {
                m.action = action or (index shl android.view.MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            }
            val ok = ui.injectInputEvent(m, true)
            m.recycle()
            return ok
        }
        // Named apart from the reader entry's bounds above: both were called b, and the
        // shadowing was a compile error, so the gesture never ran on the device at all.
        var finger0 = android.graphics.PointF(600f, 1300f)
        var finger1 = android.graphics.PointF(640f, 1300f)
        log("pinch at $finger0 and $finger1, injected=" +
            ev(android.view.MotionEvent.ACTION_DOWN, finger0, finger1, 0))
        ev(android.view.MotionEvent.ACTION_POINTER_DOWN, finger0, finger1, 1)
        for (step in 1..12) {
            finger0 = android.graphics.PointF(600f - step * 12f, 1300f)
            finger1 = android.graphics.PointF(640f + step * 12f, 1300f)
            ev(android.view.MotionEvent.ACTION_MOVE, finger0, finger1, 1)
            Thread.sleep(16)
        }
        ev(android.view.MotionEvent.ACTION_POINTER_UP, finger0, finger1, 1)
        ev(android.view.MotionEvent.ACTION_UP, finger0, finger1, 0)
        device.waitForIdle()
        Thread.sleep(2000)
        val after = device.takeScreenshot(File(
            InstrumentationRegistry.getInstrumentation().targetContext.filesDir,
            "zoom-after.png"
        ))
        log("screenshots: " + before + " " + after)
        log("logcat: " + device.executeShellCommand("logcat -d -s MushafZoom | tail -20"))

        val zoomText = device.wait(Until.findObject(By.textContains("%")), 5_000)
        val zoomLog = device.executeShellCommand("logcat -d -s MushafZoom").trim()
        log("zoom text after the pinch: ${zoomText?.text}")
        log("mushaf zoom log: $zoomLog")
        // Either proof will do: the app logs every zoom change it accepts, and it draws the
        // percentage once the zoom passes 1.01.
        assertTrue(
            "no zoom after a two-finger pinch: no percentage on screen and no MushafZoom log",
            zoomText != null || zoomLog.contains("zoom=")
        )
    }
}
