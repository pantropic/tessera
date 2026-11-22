// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

/**
 * Long press and the drag that continues it, for a tile whose content swallows touches (a widget).
 *
 * Why not the View: a long press turns on edit mode in the middle of the gesture, and the widget's
 * host view then stops being a reliable receiver of the finger's later events, so the tile could
 * only be dragged after lifting and touching again. This detector watches the finger in the
 * [PointerEventPass.Initial] pass, before the widget sees anything, and never depends on who
 * handles the touch:
 * - it does not consume anything until the long press fires, so taps, scrolls and the widget's
 *   own gestures work as usual (the host view still relays vertical scrolls and page swipes);
 * - when the long press fires it calls [onDragStart], then consumes every later event of the finger
 *   (the widget gets a cancel, the grid and pager see consumed events) and reports the movement
 *   through [onDrag] until the finger lifts or is cancelled, then calls [onDragEnd].
 *
 * Like `tileGestures`, attach it outside any scaling `graphicsLayer` so deltas are unscaled pixels.
 *
 * @param enabled whether a long press may start a drag; read when a finger goes down, so turning
 *   edit mode on during the gesture does not end it (in edit mode `tileGestures` takes over).
 * @param onDragStart called with the touch position inside the tile when the long press fires.
 * @param onDrag called with each movement in pixels.
 * @param onDragEnd called when the finger lifts or the gesture is cancelled.
 */
internal fun Modifier.widgetLongPressDrag(
    enabled: () -> Boolean,
    onDragStart: (grab: Offset) -> Unit,
    onDrag: (delta: Offset) -> Unit,
    onDragEnd: () -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!enabled()) return@awaitEachGesture
        val start = awaitLongPress(down, PointerEventPass.Initial) ?: return@awaitEachGesture
        onDragStart(down.position)
        onDrag(start.position - down.position)
        start.consume()
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                    .firstOrNull { it.id == start.id } ?: break
                if (change.changedToUp()) {
                    change.consume()
                    break
                }
                onDrag(change.positionChange())
                change.consume()
            }
        } finally {
            onDragEnd()
        }
    }
}
