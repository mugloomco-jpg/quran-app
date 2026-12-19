package com.ahmed.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.pinch
import com.ahmed.quran.presentation.mushaf.MushafZoomBox
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The pinch, as two real pointers.
 *
 * This injects a genuine two-finger gesture through Compose's own input pipeline - the same
 * pointer events the OS delivers - rather than through UiAutomator, which never managed to put
 * two fingers on the emulator. It asserts the zoom the app would apply actually changes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class MushafZoomTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun twoFingersOnThePageChangeTheZoom() {
        var zoom by mutableStateOf(1f)
        rule.setContent {
            MushafZoomBox(
                zoom = zoom,
                onZoom = { zoom = it },
                onTwoFingers = {},
                onTap = {},
                modifier = Modifier.testTag("page")
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFFF8F0DE)))
            }
        }
        rule.onNodeWithTag("page").performTouchInput {
            pinch(
                start0 = center + Offset(-40f, 0f),
                end0 = center + Offset(-260f, 0f),
                start1 = center + Offset(40f, 0f),
                end1 = center + Offset(260f, 0f)
            )
        }
        rule.waitForIdle()
        assertTrue("zoom after a two-finger pinch was $zoom, not above 1", zoom > 1f)
    }

    @Test
    fun oneFingerThatDoesNotMoveTogglesTheChrome() {
        var zoom by mutableStateOf(1f)
        var taps = 0
        rule.setContent {
            MushafZoomBox(
                zoom = zoom,
                onZoom = { zoom = it },
                onTwoFingers = {},
                onTap = { taps++ },
                modifier = Modifier.testTag("page")
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFFF8F0DE)))
            }
        }
        rule.onNodeWithTag("page").performTouchInput { click() }
        rule.waitForIdle()
        assertTrue("a tap did not reach the chrome toggle", taps == 1)
        assertTrue("a tap changed the zoom", zoom == 1f)
    }
}
