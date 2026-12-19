package com.ahmed.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.swipe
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

    @Test
    fun aDragWhileZoomedMovesThePageAndStopsAtItsEdge() {
        var zoom by mutableStateOf(1.5f)
        var offset = Offset.Zero
        rule.setContent {
            MushafZoomBox(
                zoom = zoom,
                onZoom = { zoom = it },
                onTwoFingers = {},
                onTap = {},
                onOffsetChange = { offset = it },
                modifier = Modifier.testTag("page")
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFFF8F0DE)))
            }
        }
        rule.onNodeWithTag("page").performTouchInput {
            swipe(start = center, end = center + Offset(-120f, -120f), durationMillis = 200)
        }
        rule.waitForIdle()
        assertTrue("a drag at 150% did not move the page: $offset", offset != Offset.Zero)
        val afterFirst = offset
        repeat(6) {
            rule.onNodeWithTag("page").performTouchInput {
                swipe(start = center, end = center + Offset(-600f, -600f), durationMillis = 120)
            }
            rule.waitForIdle()
        }
        val node = rule.onNodeWithTag("page").fetchSemanticsNode().size
        val maxX = (1.5f - 1f) * node.width / 2f
        val maxY = (1.5f - 1f) * node.height / 2f
        assertTrue(
            "the page ran past its edge: $offset against limits $maxX, $maxY",
            offset.x >= -maxX - 1f && offset.y >= -maxY - 1f
        )
        assertTrue("the page did not reach its edge: $afterFirst then $offset", offset.x <= -maxX + 2f)
    }

    @Test
    fun atHundredPercentADragDoesNotMoveThePage() {
        var zoom by mutableStateOf(1f)
        var offset = Offset.Zero
        rule.setContent {
            MushafZoomBox(
                zoom = zoom,
                onZoom = { zoom = it },
                onTwoFingers = {},
                onTap = {},
                onOffsetChange = { offset = it },
                modifier = Modifier.testTag("page")
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFFF8F0DE)))
            }
        }
        rule.onNodeWithTag("page").performTouchInput {
            swipe(start = center, end = center + Offset(-300f, 0f), durationMillis = 200)
        }
        rule.waitForIdle()
        assertTrue("the page moved at a hundred percent: $offset", offset == Offset.Zero)
    }
}
