package com.ahmed.quran.presentation.mushaf

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.abs

/**
 * The reader's pinch and pan, on the box that holds the page.
 *
 * The gestures are read on the **Initial** pass and consumed there. That is the whole reason
 * this works: the page sits inside a horizontal pager, and a pager is a scroller that takes any
 * drag it sees before a parent's Main-pass handler gets a look at it. Read on the Main pass, the
 * pinch was never delivered - the pager turned the two-finger drag into a page turn and the zoom
 * stayed at 1 - and a one-finger drag was always a page turn, even when the page was zoomed and
 * the reader wanted to reach its edge.
 *
 * So: two fingers zoom and are consumed for the length of the gesture. One finger, while the
 * page is zoomed, drags the page and is consumed - until the page reaches its own edge, where
 * the drag is deliberately left unconsumed so the pager can take it and turn the page. At a
 * hundred percent nothing is consumed for a drag, so a swipe turns the page exactly as before,
 * and the page sits centred because the offset is dropped when the zoom returns to 1.
 */
@Composable
internal fun MushafZoomBox(
    zoom: Float,
    onZoom: (Float) -> Unit,
    onTwoFingers: () -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    onOffsetChange: (Offset) -> Unit = {},
    content: @Composable () -> Unit
) {
    val currentZoom by rememberUpdatedState(zoom)
    val tapHandler by rememberUpdatedState(onTap)
    val twoFingerHandler by rememberUpdatedState(onTwoFingers)
    val zoomHandler by rememberUpdatedState(onZoom)
    val offsetHandler by rememberUpdatedState(onOffsetChange)
    var offset by remember { mutableStateOf(Offset.Zero) }

    // At a hundred percent the page is centred again: a pan offset left over from a zoom
    // would otherwise stay on the page after the reader zoomed back out.
    LaunchedEffect(zoom) {
        if (zoom <= 1.001f && offset != Offset.Zero) {
            offset = Offset.Zero
            offsetHandler(offset)
        }
    }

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
                        val pressed = event.changes.count { it.pressed }
                        if (pressed > 1) {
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
                        } else {
                            val change = event.changes.firstOrNull { it.pressed }
                            val delta = change?.positionChange() ?: Offset.Zero
                            if (delta != Offset.Zero) {
                                moved = true
                                if (currentZoom > 1.001f && change != null) {
                                    val maxX = (currentZoom - 1f) * size.width / 2f
                                    val maxY = (currentZoom - 1f) * size.height / 2f
                                    val nextX = (offset.x + delta.x).coerceIn(-maxX, maxX)
                                    val nextY = (offset.y + delta.y).coerceIn(-maxY, maxY)
                                    // A horizontal drag that cannot move the page any further
                                    // is left to the pager: that is the page turn at the edge.
                                    val stuckAtEdge = nextX == offset.x && abs(delta.x) > abs(delta.y)
                                    offset = Offset(nextX, nextY)
                                    offsetHandler(offset)
                                    if (!stuckAtEdge) change.consume()
                                }
                            }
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
                    translationX = offset.x
                    translationY = offset.y
                }
        ) {
            content()
        }
    }
}
