// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

/**
 * Tap, long-press and drag handling for a start tile, in a single gesture detector.
 *
 * One detector (instead of `clickable` plus a drag detector) is what lets a long press flow
 * straight into a drag without the release also counting as a tap:
 * - a tap calls [onTap];
 * - on an unselected tile, a long press starts a drag, whether or not the finger moves afterwards;
 * - on the selected tile ([isSelected]), moving past touch slop starts a drag right away.
 *
 * The first touch is consumed, so gesture detectors of the surrounding screen (such as
 * long-press on empty space) ignore touches that start on a tile; scrolling still works because
 * scroll containers also track consumed touches.
 *
 * Press interactions are emitted to [interactionSource] for ripples and press scaling. The
 * detector is installed once, so the callbacks must read current state themselves (e.g. via
 * `rememberUpdatedState`). Attach it outside any scaling `graphicsLayer` so drag deltas are in
 * unscaled pixels.
 *
 * @param onDragStart called with the touch position inside the tile and whether a long press
 *   started the drag.
 * @param onDrag called with each movement in pixels (x grows to the right, also in RTL).
 * @param onDragEnd called when the finger lifts or the gesture is cancelled.
 */
internal fun Modifier.tileGestures(
    interactionSource: MutableInteractionSource,
    isSelected: () -> Boolean,
    onTap: () -> Unit,
    onDragStart: (grab: Offset, byLongPress: Boolean) -> Unit,
    onDrag: (delta: Offset) -> Unit,
    onDragEnd: () -> Unit,
): Modifier = pointerInput(interactionSource) {
    awaitEachGesture {
        val down = awaitFirstDown().also { it.consume() }
        val press = PressInteraction.Press(down.position)
        interactionSource.tryEmit(press)
        var pressEnded = false

        /** Finishes the press exactly once, with a release (tap) or a cancel (anything else). */
        fun endPress(interaction: PressInteraction) {
            if (pressEnded) return
            pressEnded = true
            interactionSource.tryEmit(interaction)
        }

        try {
            val byLongPress = !isSelected()
            val start = if (byLongPress) {
                awaitLongPress(down)
            } else {
                awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
            }
            if (start == null) {
                // Either a tap, or the gesture went to someone else (e.g. the grid scrolled).
                val up = currentEvent.changes.firstOrNull { it.id == down.id }
                if (up != null && up.changedToUp() && !up.isConsumed) {
                    up.consume()
                    endPress(PressInteraction.Release(press))
                    onTap()
                }
                return@awaitEachGesture
            }
            endPress(PressInteraction.Cancel(press))
            onDragStart(down.position, byLongPress)
            onDrag(start.position - down.position)
            try {
                val lifted = drag(start.id) { change ->
                    onDrag(change.positionChange())
                    change.consume()
                }
                if (lifted) currentEvent.changes.forEach { if (it.changedToUp()) it.consume() }
            } finally {
                onDragEnd()
            }
        } finally {
            endPress(PressInteraction.Cancel(press))
        }
    }
}

/**
 * Waits until [down] has been held for the long-press timeout without moving past touch slop.
 *
 * Unlike Compose's `awaitLongPressOrCancellation`, an early release is returned in the main pass
 * and left unconsumed, so the caller can claim it as a tap before parents (such as the grid's
 * tap-to-exit handler) see it.
 *
 * @param pass the pointer pass to watch the pointer in.
 * @return the latest change when the long press fires, or null if the pointer was lifted, moved
 *   too far, or taken by another gesture first.
 */
internal suspend fun AwaitPointerEventScope.awaitLongPress(
    down: PointerInputChange,
    pass: PointerEventPass = PointerEventPass.Main,
): PointerInputChange? {
    var latest: PointerInputChange? = down
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (latest != null) {
            latest = awaitPointerEvent(pass).changes.firstOrNull { it.id == down.id }?.takeUnless {
                it.changedToUp() || it.isConsumed ||
                    (it.position - down.position).getDistance() > viewConfiguration.touchSlop
            }
        }
    }
    return latest
}
