package com.ahmed.quran.presentation.mushaf

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged

/**
 * The reader's pinch, on the box that holds the page.
 *
 * The gesture is read on the **Initial** pass and consumed there for as long as two fingers
 * are down. That is the whole fix: the page sits inside a horizontal pager, and a pager is a
 * scroller that takes any drag it sees before a parent's Main-pass handler gets a look at it.
 * Read on the Main pass, the pinch was never delivered - the pager turned the two-finger drag
 * into a page turn and the zoom was left at 1. Consuming on the Initial pass keeps the fingers
 * away from the pager for the length of the gesture, so the page cannot move under them.
 *
 * The running zoom is kept in a local and seeded from the current value when the second finger
 * lands: a lambda captured by `pointerInput(Unit)` never restarts, so reading the composed
 * `zoom` inside the gesture would have multiplied every event against the zoom the page had
 * when the gesture handler was first installed.
 */
@Composable
internal fun MushafZoomBox(
    zoom: Float,
    onZoom: (Float) -> Unit,
    onTwoFingers: () -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val currentZoom by rememberUpdatedState(zoom)
    val tapHandler by rememberUpdatedState(onTap)
    val twoFingerHandler by rememberUpdatedState(onTwoFingers)
    val zoomHandler by rememberUpdatedState(onZoom)
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var pinched = false
                    var moved = false
                    var running = 0f
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } > 1) {
                            if (!pinched) {
                                pinched = true
                                running = currentZoom
                                twoFingerHandler()
                            }
                            val change = event.calculateZoom()
                            if (change != 1f && change > 0f) {
                                running = (running * change).coerceIn(1f, 3f)
                                zoomHandler(running)
                            }
                            // Taken on the Initial pass, so the pager under this box never
                            // sees the drag and cannot turn the page instead of zooming.
                            event.changes.forEach { it.consume() }
                        } else if (event.changes.any { it.positionChanged() }) {
                            moved = true
                        }
                    } while (event.changes.any { it.pressed })
                    if (!pinched && !moved) tapHandler()
                }
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                }
        ) {
            content()
        }
    }
}
